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
import org.opencv.core.Scalar;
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
            @Qualifier("faceDetectionSession") OrtSession faceDetectionSession
    ) {
        this.environment = environment;
        this.detectionSession = faceDetectionSession;
    }

    @PostConstruct
    public void initializeOpenCv() {
        nu.pattern.OpenCV.loadLocally();
        log.info("SCRFD face detector initialized.");
    }

    public List<FaceDetection> detect(Mat originalImage)
            throws OrtException {

        if (originalImage == null || originalImage.empty()) {
            throw new IllegalArgumentException("Image is empty.");
        }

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
                    new long[]{1, 3, INPUT_SIZE, INPUT_SIZE}
            );

            Map<String, OnnxTensor> inputs =
                    Map.of("input.1", input);

            try (OrtSession.Result result =
                         detectionSession.run(inputs)) {

                List<FaceDetection> detections =
                        decodeOutputs(result, scale);

                return applyNms(detections);
            }

        } finally {
            if (input != null) {
                input.close();
            }

            resized.release();
            canvas.release();
        }
    }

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

            // BGR to RGB, then normalize.
            output[i] = (red - 127.5f) / 128.0f;
            output[planeSize + i] =
                    (green - 127.5f) / 128.0f;
            output[2 * planeSize + i] =
                    (blue - 127.5f) / 128.0f;
        }

        return output;
    }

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

                float x1 = (
                        centerX - boxes[boxOffset] * stride
                ) / scale;

                float y1 = (
                        centerY - boxes[boxOffset + 1] * stride
                ) / scale;

                float x2 = (
                        centerX + boxes[boxOffset + 2] * stride
                ) / scale;

                float y2 = (
                        centerY + boxes[boxOffset + 3] * stride
                ) / scale;

                if (!Float.isFinite(x1)
                        || !Float.isFinite(y1)
                        || !Float.isFinite(x2)
                        || !Float.isFinite(y2)
                        || x2 <= x1
                        || y2 <= y1) {
                    continue;
                }

                float[][] points = new float[5][2];

                int landmarkOffset = i * 10;

                for (int point = 0; point < 5; point++) {

                    points[point][0] = (
                            centerX
                                    + landmarks[landmarkOffset + point * 2]
                                    * stride
                    ) / scale;

                    points[point][1] = (
                            centerY
                                    + landmarks[landmarkOffset + point * 2 + 1]
                                    * stride
                    ) / scale;
                }

                detections.add(
                        new FaceDetection(
                                score,
                                x1, y1, x2, y2,
                                points
                        )
                );
            }
        }

        return detections;
    }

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

        float[] values = new float[buffer.remaining()];
        buffer.get(values);

        return values;
    }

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

        boolean[] removed = new boolean[detections.size()];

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

    private float calculateIou(
            FaceDetection first,
            FaceDetection second
    ) {

        float left = Math.max(first.x1(), second.x1());
        float top = Math.max(first.y1(), second.y1());

        float right = Math.min(first.x2(), second.x2());
        float bottom = Math.min(first.y2(), second.y2());

        float intersectionWidth =
                Math.max(0, right - left);

        float intersectionHeight =
                Math.max(0, bottom - top);

        float intersection =
                intersectionWidth * intersectionHeight;

        float firstArea =
                first.width() * first.height();

        float secondArea =
                second.width() * second.height();

        float union =
                firstArea + secondArea - intersection;

        if (union <= 0) {
            return 0;
        }

        return intersection / union;
    }
}
