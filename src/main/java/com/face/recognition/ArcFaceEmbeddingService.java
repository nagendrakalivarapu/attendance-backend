package com.face.recognition;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import com.face.detection.FaceDetection;

import lombok.extern.slf4j.Slf4j;

import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.nio.FloatBuffer;
import java.util.Map;

@Component
@Slf4j
public class ArcFaceEmbeddingService {

    private static final int INPUT_SIZE = 112;
    private static final int EMBEDDING_SIZE = 512;
    private static final int LANDMARK_COUNT = 5;

    private static final String INPUT_NAME = "input.1";
    private static final String OUTPUT_NAME = "683";

    private static final double NORMALIZATION_MEAN = 127.5;
    private static final double NORMALIZATION_SCALE = 127.5;

    private static final double MIN_LANDMARK_DENOMINATOR = 1e-8;
    private static final double MIN_EMBEDDING_NORM = 1e-12;

    public static final String MODEL_VERSION =
            "insightface-buffalo_l-w600k_r50";

    /*
     * InsightFace ArcFace 112x112 reference landmarks.
     *
     * Order:
     * 1. Left eye
     * 2. Right eye
     * 3. Nose
     * 4. Left mouth corner
     * 5. Right mouth corner
     */
    private static final double[][] REFERENCE_LANDMARKS = {
            {38.2946, 51.6963},
            {73.5318, 51.5014},
            {56.0252, 71.7366},
            {41.5493, 92.3655},
            {70.7299, 92.2041}
    };

    private final OrtEnvironment environment;
    private final OrtSession recognitionSession;

    public ArcFaceEmbeddingService(
            OrtEnvironment environment,
            @Qualifier("faceRecognitionSession")
            OrtSession recognitionSession
    ) {
        this.environment = environment;
        this.recognitionSession = recognitionSession;
    }

    /**
     * Generates an L2-normalized 512-dimensional ArcFace embedding.
     *
     * @param originalImage original OpenCV BGR image
     * @param detection detected face and five landmarks
     * @return normalized 512-dimensional embedding
     */
    public float[] generateEmbedding(
            Mat originalImage,
            FaceDetection detection
    ) throws OrtException {

        validateInput(originalImage, detection);

        Mat alignedFace = null;

        try {
            alignedFace = alignFace(originalImage, detection);

            float[] inputData = preprocess(alignedFace);

            try (OnnxTensor input = OnnxTensor.createTensor(
                    environment,
                    FloatBuffer.wrap(inputData),
                    new long[]{1, 3, INPUT_SIZE, INPUT_SIZE}
            )) {

                try (OrtSession.Result result =
                             recognitionSession.run(
                                     Map.of(INPUT_NAME, input)
                             )) {

                    float[] embedding = readEmbedding(result);

                    normalizeL2(embedding);

                    return embedding;
                }
            }

        } catch (OrtException ex) {
            log.error("ArcFace ONNX inference failed.", ex);
            throw ex;

        } finally {
            if (alignedFace != null) {
                alignedFace.release();
            }
        }
    }

    /**
     * Validates image and face landmark input.
     */
    private void validateInput(
            Mat image,
            FaceDetection detection
    ) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Input image is empty."
            );
        }

        if (image.channels() != 3 || image.depth() != CvType.CV_8U) {
            throw new IllegalArgumentException(
                    "Input image must be an 8-bit, three-channel BGR image."
            );
        }

        if (detection == null) {
            throw new IllegalArgumentException(
                    "Face detection result is required."
            );
        }

        float[][] landmarks = detection.landmarks();

        if (landmarks == null || landmarks.length != LANDMARK_COUNT) {
            throw new IllegalArgumentException(
                    "Exactly five face landmarks are required."
            );
        }

        for (int i = 0; i < LANDMARK_COUNT; i++) {

            float[] point = landmarks[i];

            if (point == null
                    || point.length != 2
                    || !Float.isFinite(point[0])
                    || !Float.isFinite(point[1])) {

                throw new IllegalArgumentException(
                        "Invalid face landmark at index " + i
                );
            }

            if (point[0] < 0
                    || point[0] >= image.cols()
                    || point[1] < 0
                    || point[1] >= image.rows()) {

                throw new IllegalArgumentException(
                        "Face landmark lies outside the image at index " + i
                );
            }
        }
    }

    /**
     * Estimates a similarity transformation from the five facial
     * landmarks to the InsightFace ArcFace reference template.
     *
     * The resulting affine matrix maps source image coordinates
     * into the 112x112 aligned face coordinate system.
     */
    private Mat alignFace(
            Mat originalImage,
            FaceDetection detection
    ) {

        float[][] source = detection.landmarks();

        double meanX = 0.0;
        double meanY = 0.0;
        double meanU = 0.0;
        double meanV = 0.0;

        for (int i = 0; i < LANDMARK_COUNT; i++) {

            meanX += source[i][0];
            meanY += source[i][1];

            meanU += REFERENCE_LANDMARKS[i][0];
            meanV += REFERENCE_LANDMARKS[i][1];
        }

        meanX /= LANDMARK_COUNT;
        meanY /= LANDMARK_COUNT;
        meanU /= LANDMARK_COUNT;
        meanV /= LANDMARK_COUNT;

        double numeratorA = 0.0;
        double numeratorB = 0.0;
        double denominator = 0.0;

        for (int i = 0; i < LANDMARK_COUNT; i++) {

            double x = source[i][0] - meanX;
            double y = source[i][1] - meanY;

            double u = REFERENCE_LANDMARKS[i][0] - meanU;
            double v = REFERENCE_LANDMARKS[i][1] - meanV;

            numeratorA += x * u + y * v;
            numeratorB += x * v - y * u;

            denominator += x * x + y * y;
        }

        if (!Double.isFinite(denominator)
                || denominator < MIN_LANDMARK_DENOMINATOR) {

            throw new IllegalArgumentException(
                    "Face landmarks are degenerate."
            );
        }

        double a = numeratorA / denominator;
        double b = numeratorB / denominator;

        double tx = meanU - a * meanX + b * meanY;
        double ty = meanV - b * meanX - a * meanY;

        if (!Double.isFinite(a)
                || !Double.isFinite(b)
                || !Double.isFinite(tx)
                || !Double.isFinite(ty)) {

            throw new IllegalArgumentException(
                    "Could not calculate a valid face alignment transform."
            );
        }

        Mat transform = new Mat(2, 3, CvType.CV_64F);
        Mat aligned = new Mat();

        try {
            transform.put(
                    0,
                    0,
                    a, -b, tx,
                    b, a, ty
            );

            Imgproc.warpAffine(
                    originalImage,
                    aligned,
                    transform,
                    new Size(INPUT_SIZE, INPUT_SIZE),
                    Imgproc.INTER_LINEAR,
                    Core.BORDER_CONSTANT,
                    new Scalar(0, 0, 0)
            );

            return aligned;

        } catch (RuntimeException ex) {
            aligned.release();
            throw ex;

        } finally {
            transform.release();
        }
    }

    /**
     * Converts BGR image pixels into RGB NCHW float data.
     *
     * InsightFace ArcFace normalization:
     *
     * (pixel - 127.5) / 127.5
     */
    private float[] preprocess(Mat image) {

        if (image == null || image.empty()
                || image.cols() != INPUT_SIZE
                || image.rows() != INPUT_SIZE
                || image.channels() != 3
                || image.depth() != CvType.CV_8U) {

            throw new IllegalArgumentException(
                    "Expected a 112x112 8-bit BGR face image."
            );
        }

        int planeSize = INPUT_SIZE * INPUT_SIZE;

        byte[] pixels = new byte[planeSize * 3];

        int bytesRead = image.get(0, 0, pixels);

        if (bytesRead != pixels.length) {
            throw new IllegalStateException(
                    "Could not read all aligned face pixels. Expected: "
                            + pixels.length + ", actual: " + bytesRead
            );
        }

        float[] output = new float[planeSize * 3];

        for (int i = 0; i < planeSize; i++) {

            int offset = i * 3;

            float blue = pixels[offset] & 0xFF;
            float green = pixels[offset + 1] & 0xFF;
            float red = pixels[offset + 2] & 0xFF;

            // NCHW: Red channel first.
            output[i] = normalizePixel(red);

            output[planeSize + i] = normalizePixel(green);

            output[2 * planeSize + i] = normalizePixel(blue);
        }

        return output;
    }

    private float normalizePixel(float pixel) {

        return (float) (
                (pixel - NORMALIZATION_MEAN) / NORMALIZATION_SCALE
        );
    }

    /**
     * Reads and validates the ONNX ArcFace output.
     */
    private float[] readEmbedding(
            OrtSession.Result result
    ) throws OrtException {

        if (!result.get(OUTPUT_NAME).isPresent()) {
            throw new IllegalStateException(
                    "ArcFace output not found: " + OUTPUT_NAME
            );
        }

        if (!(result.get(OUTPUT_NAME).get() instanceof OnnxTensor output)) {
            throw new IllegalStateException(
                    "ArcFace output is not an ONNX tensor."
            );
        }

        long[] shape = output.getInfo().getShape();

        if (shape.length != 2
                || shape[0] != 1
                || shape[1] != EMBEDDING_SIZE) {

            throw new IllegalStateException(
                    "Unexpected ArcFace output shape."
            );
        }

        FloatBuffer buffer = output.getFloatBuffer();

        if (buffer.remaining() != EMBEDDING_SIZE) {
            throw new IllegalStateException(
                    "Unexpected ArcFace embedding length."
            );
        }

        float[] embedding = new float[EMBEDDING_SIZE];

        buffer.get(embedding);

        for (int i = 0; i < embedding.length; i++) {

            if (!Float.isFinite(embedding[i])) {
                throw new IllegalStateException(
                        "ArcFace produced a non-finite value at index " + i
                );
            }
        }

        return embedding;
    }

    /**
     * Performs L2 normalization.
     */
    private void normalizeL2(float[] embedding) {

        if (embedding == null || embedding.length != EMBEDDING_SIZE) {
            throw new IllegalArgumentException(
                    "Expected a 512-dimensional embedding."
            );
        }

        double squaredNorm = 0.0;

        for (float value : embedding) {
            squaredNorm += (double) value * value;
        }

        double norm = Math.sqrt(squaredNorm);

        if (!Double.isFinite(norm) || norm < MIN_EMBEDDING_NORM) {
            throw new IllegalStateException(
                    "ArcFace produced an invalid embedding norm."
            );
        }

        for (int i = 0; i < embedding.length; i++) {
            embedding[i] = (float) (embedding[i] / norm);
        }
    }
}
