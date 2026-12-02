
package com.face.detection;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import jakarta.annotation.PostConstruct;

import lombok.extern.slf4j.Slf4j;

import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Rect;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class ScrfdFaceDetector {

    private static final int INPUT_SIZE = 640;

    private static final float DETECTION_THRESHOLD = 0.50f;
    private static final float NMS_THRESHOLD = 0.40f;

    private static final int[] STRIDES = {8, 16, 32};
    private static final int NUM_ANCHORS = 2;

    private static final String INPUT_NAME = "input.1";

    /*
     * These names are retained from your existing model configuration.
     * They must be confirmed against det_10g.onnx metadata.
     */
    private static final String[] SCORE_OUTPUTS = {
            "448", "471", "494"
    };

    private static final String[] BOX_OUTPUTS = {
            "451", "474", "497"
    };

    private static final String[] LANDMARK_OUTPUTS = {
            "454", "477", "500"
    };

    private final OrtEnvironment environment;
    private final OrtSession detectionSession;

    public ScrfdFaceDetector(
            OrtEnvironment environment,
            @Qualifier("faceDetectionSession")
            OrtSession faceDetectionSession
    ) {
        this.environment = environment;
        this.detectionSession = faceDetectionSession;
    }

    @PostConstruct
    public void initializeOpenCv() {
        nu.pattern.OpenCV.loadLocally();

        try {
            validateModelOutputs();
        } catch (OrtException e) {
            throw new IllegalStateException(
                    "Failed to inspect SCRFD ONNX model metadata.",
                    e
            );
        }

        log.info("SCRFD face detector initialized.");
    }

    /**
     * Validates the configured model input and output names.
     */
    private void validateModelOutputs() throws OrtException{

        Map<String, ?> inputs = detectionSession.getInputInfo();

        if (!inputs.containsKey(INPUT_NAME)) {
            throw new IllegalStateException(
                    "SCRFD model does not contain input: " + INPUT_NAME
                            + ". Available inputs: " + inputs.keySet()
            );
        }

        Map<String, ?> outputs = detectionSession.getOutputInfo();

        for (int i = 0; i < STRIDES.length; i++) {

            validateOutput(outputs, SCORE_OUTPUTS[i]);
            validateOutput(outputs, BOX_OUTPUTS[i]);
            validateOutput(outputs, LANDMARK_OUTPUTS[i]);
        }

        log.info(
                "SCRFD model metadata validated. Input: {}, outputs: {}",
                INPUT_NAME,
                outputs.keySet()
        );
    }

    private void validateOutput(
            Map<String, ?> outputs,
            String outputName
    ) {
        if (!outputs.containsKey(outputName)) {
            throw new IllegalStateException(
                    "Missing SCRFD output: " + outputName
                            + ". Available outputs: " + outputs.keySet()
            );
        }
    }

    /**
     * Detects faces in an OpenCV BGR image.
     *
     * Returned coordinates are relative to the original image.
     */
    public List<FaceDetection> detect(Mat originalImage)
            throws OrtException {

        validateImage(originalImage);

        int originalWidth = originalImage.cols();
        int originalHeight = originalImage.rows();

        float scale = Math.min(
                (float) INPUT_SIZE / originalHeight,
                (float) INPUT_SIZE / originalWidth
        );

        int resizedWidth = Math.min(
                INPUT_SIZE,
                Math.round(originalWidth * scale)
        );

        int resizedHeight = Math.min(
                INPUT_SIZE,
                Math.round(originalHeight * scale)
        );

        Mat resized = new Mat();

        Mat canvas = Mat.zeros(
                INPUT_SIZE,
                INPUT_SIZE,
                CvType.CV_8UC3
        );

        OnnxTensor input = null;

        try {

            Imgproc.resize(
                    originalImage,
                    resized,
                    new Size(resizedWidth, resizedHeight),
                    0,
                    0,
                    Imgproc.INTER_LINEAR
            );

            Mat region = canvas.submat(
                    new Rect(0, 0, resizedWidth, resizedHeight)
            );

            try {
                resized.copyTo(region);
            } finally {
                region.release();
            }

            float[] inputData = preprocess(canvas);

            input = OnnxTensor.createTensor(
                    environment,
                    FloatBuffer.wrap(inputData),
                    new long[]{
                            1,
                            3,
                            INPUT_SIZE,
                            INPUT_SIZE
                    }
            );

            Map<String, OnnxTensor> inputs =
                    Map.of(INPUT_NAME, input);

            try (OrtSession.Result result =
                         detectionSession.run(inputs)) {

                List<FaceDetection> detections =
                        decodeOutputs(result, scale);

                List<FaceDetection> filtered =
                        applyNms(detections);

                return clipDetections(
                        filtered,
                        originalWidth,
                        originalHeight
                );
            }

        } finally {

            if (input != null) {
                input.close();
            }

            resized.release();
            canvas.release();
        }
    }

    /**
     * Validates the incoming image.
     */
    private void validateImage(Mat image) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Image is empty."
            );
        }

        if (image.type() != CvType.CV_8UC3) {
            throw new IllegalArgumentException(
                    "Expected an 8-bit, 3-channel BGR image."
            );
        }
    }

    /**
     * Converts BGR image data to normalized RGB NCHW format.
     */
    private float[] preprocess(Mat image) {

        int width = image.cols();
        int height = image.rows();

        byte[] pixels = new byte[width * height * 3];

        image.get(0, 0, pixels);

        int planeSize = width * height;

        float[] output = new float[planeSize * 3];

        for (int i = 0; i < planeSize; i++) {

            int offset = i * 3;

            float blue = pixels[offset] & 0xFF;
            float green = pixels[offset + 1] & 0xFF;
            float red = pixels[offset + 2] & 0xFF;

            output[i] =
                    (red - 127.5f) / 128.0f;

            output[planeSize + i] =
                    (green - 127.5f) / 128.0f;

            output[2 * planeSize + i] =
                    (blue - 127.5f) / 128.0f;
        }

        return output;
    }

    /**
     * Decodes SCRFD outputs into original-image coordinates.
     */
    private List<FaceDetection> decodeOutputs(
            OrtSession.Result result,
            float scale
    ) throws OrtException {

        List<FaceDetection> detections =
                new ArrayList<>();

        for (int level = 0; level < STRIDES.length; level++) {

            int stride = STRIDES[level];

            float[] scores = readOutput(
                    result,
                    SCORE_OUTPUTS[level]
            );

            float[] boxes = readOutput(
                    result,
                    BOX_OUTPUTS[level]
            );

            float[] landmarks = readOutput(
                    result,
                    LANDMARK_OUTPUTS[level]
            );

            int featureSize = INPUT_SIZE / stride;

            int expectedCount =
                    featureSize * featureSize * NUM_ANCHORS;

            if (scores.length != expectedCount
                    || boxes.length != expectedCount * 4
                    || landmarks.length != expectedCount * 10) {

                throw new IllegalStateException(
                        "Unexpected SCRFD output dimensions at stride "
                                + stride
                                + ". Scores: " + scores.length
                                + ", boxes: " + boxes.length
                                + ", landmarks: " + landmarks.length
                                + ", expected count: " + expectedCount
                );
            }

            for (int i = 0; i < expectedCount; i++) {

                float score = scores[i];

                if (!Float.isFinite(score)
                        || score < DETECTION_THRESHOLD) {
                    continue;
                }

                int spatialIndex = i / NUM_ANCHORS;

                int x = spatialIndex % featureSize;
                int y = spatialIndex / featureSize;

                float centerX = x * stride;
                float centerY = y * stride;

                int boxOffset = i * 4;

                float leftDistance = boxes[boxOffset];
                float topDistance = boxes[boxOffset + 1];
                float rightDistance = boxes[boxOffset + 2];
                float bottomDistance = boxes[boxOffset + 3];

                if (!Float.isFinite(leftDistance)
                        || !Float.isFinite(topDistance)
                        || !Float.isFinite(rightDistance)
                        || !Float.isFinite(bottomDistance)
                        || leftDistance < 0
                        || topDistance < 0
                        || rightDistance < 0
                        || bottomDistance < 0) {
                    continue;
                }

                float x1 = (
                        centerX - leftDistance * stride
                ) / scale;

                float y1 = (
                        centerY - topDistance * stride
                ) / scale;

                float x2 = (
                        centerX + rightDistance * stride
                ) / scale;

                float y2 = (
                        centerY + bottomDistance * stride
                ) / scale;

                if (!isValidBox(x1, y1, x2, y2)) {
                    continue;
                }

                float[][] points = new float[5][2];

                int landmarkOffset = i * 10;

                boolean validLandmarks = true;

                for (int point = 0; point < 5; point++) {

                    float landmarkX =
                            landmarks[landmarkOffset + point * 2];

                    float landmarkY =
                            landmarks[landmarkOffset + point * 2 + 1];

                    if (!Float.isFinite(landmarkX)
                            || !Float.isFinite(landmarkY)) {
                        validLandmarks = false;
                        break;
                    }

                    points[point][0] = (
                            centerX + landmarkX * stride
                    ) / scale;

                    points[point][1] = (
                            centerY + landmarkY * stride
                    ) / scale;
                }

                if (!validLandmarks) {
                    continue;
                }

                detections.add(
                        new FaceDetection(
                                score,
                                x1,
                                y1,
                                x2,
                                y2,
                                points
                        )
                );
            }
        }

        return detections;
    }

    private boolean isValidBox(
            float x1,
            float y1,
            float x2,
            float y2
    ) {

        return Float.isFinite(x1)
                && Float.isFinite(y1)
                && Float.isFinite(x2)
                && Float.isFinite(y2)
                && x2 > x1
                && y2 > y1;
    }

    /**
     * Reads a named float tensor from the ONNX result.
     */
    private float[] readOutput(
            OrtSession.Result result,
            String outputName
    ) throws OrtException {

        OnnxTensor tensor = (OnnxTensor)
                result.get(outputName).orElseThrow(
                        () -> new IllegalStateException(
                                "Missing ONNX output: " + outputName
                        )
                );

        FloatBuffer buffer = tensor.getFloatBuffer();

        FloatBuffer copy = buffer.duplicate();

        float[] values = new float[copy.remaining()];

        copy.get(values);

        return values;
    }

    /**
     * Applies confidence-sorted Non-Maximum Suppression.
     */
    private List<FaceDetection> applyNms(
            List<FaceDetection> detections
    ) {

        detections.sort(
                Comparator.comparingDouble(
                        FaceDetection::confidence
                ).reversed()
        );

        List<FaceDetection> selected =
                new ArrayList<>();

        boolean[] removed =
                new boolean[detections.size()];

        for (int i = 0; i < detections.size(); i++) {

            if (removed[i]) {
                continue;
            }

            FaceDetection current = detections.get(i);

            selected.add(current);

            for (int j = i + 1; j < detections.size(); j++) {

                if (removed[j]) {
                    continue;
                }

                if (calculateIou(
                        current,
                        detections.get(j)
                ) > NMS_THRESHOLD) {

                    removed[j] = true;
                }
            }
        }

        return selected;
    }

    /**
     * InsightFace-style IoU calculation.
     */
    private float calculateIou(
            FaceDetection first,
            FaceDetection second
    ) {

        float left = Math.max(
                first.x1(),
                second.x1()
        );

        float top = Math.max(
                first.y1(),
                second.y1()
        );

        float right = Math.min(
                first.x2(),
                second.x2()
        );

        float bottom = Math.min(
                first.y2(),
                second.y2()
        );

        float intersectionWidth =
                Math.max(0f, right - left + 1f);

        float intersectionHeight =
                Math.max(0f, bottom - top + 1f);

        float intersection =
                intersectionWidth * intersectionHeight;

        float firstArea =
                (first.width() + 1f)
                        * (first.height() + 1f);

        float secondArea =
                (second.width() + 1f)
                        * (second.height() + 1f);

        float union =
                firstArea + secondArea - intersection;

        if (union <= 0f) {
            return 0f;
        }

        return intersection / union;
    }

    /**
     * Clips boxes and landmarks to the original image boundaries.
     */
    private List<FaceDetection> clipDetections(
            List<FaceDetection> detections,
            int imageWidth,
            int imageHeight
    ) {

        List<FaceDetection> clipped =
                new ArrayList<>();

        for (FaceDetection detection : detections) {

            float x1 = clamp(
                    detection.x1(),
                    0f,
                    imageWidth
            );

            float y1 = clamp(
                    detection.y1(),
                    0f,
                    imageHeight
            );

            float x2 = clamp(
                    detection.x2(),
                    0f,
                    imageWidth
            );

            float y2 = clamp(
                    detection.y2(),
                    0f,
                    imageHeight
            );

            if (x2 <= x1 || y2 <= y1) {
                continue;
            }

            float[][] originalLandmarks =
                    detection.landmarks();

            if (originalLandmarks == null
                    || originalLandmarks.length != 5) {
                continue;
            }

            float[][] landmarks = new float[5][2];

            boolean validLandmarks = true;

            for (int i = 0; i < 5; i++) {

                if (originalLandmarks[i] == null
                        || originalLandmarks[i].length < 2
                        || !Float.isFinite(originalLandmarks[i][0])
                        || !Float.isFinite(originalLandmarks[i][1])) {

                    validLandmarks = false;
                    break;
                }

                landmarks[i][0] = clamp(
                        originalLandmarks[i][0],
                        0f,
                        imageWidth
                );

                landmarks[i][1] = clamp(
                        originalLandmarks[i][1],
                        0f,
                        imageHeight
                );
            }

            if (!validLandmarks) {
                continue;
            }

            clipped.add(
                    new FaceDetection(
                            detection.confidence(),
                            x1,
                            y1,
                            x2,
                            y2,
                            landmarks
                    )
            );
        }

        return clipped;
    }

    private float clamp(
            float value,
            float minimum,
            float maximum
    ) {
        return Math.max(
                minimum,
                Math.min(value, maximum)
        );
    }
}
