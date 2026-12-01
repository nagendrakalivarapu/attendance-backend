
package com.smartattendance.face.recognition;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import com.face.config.OnnxModelConfig;
import com.face.detection.FaceDetection;
import com.face.detection.ScrfdFaceDetector;
import com.face.recognition.ArcFaceEmbeddingService;
import org.junit.jupiter.api.Test;
import org.opencv.core.Mat;
import org.opencv.imgcodecs.Imgcodecs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ArcFaceEmbeddingServiceTest {

    @Test
    void shouldGenerateNormalizedEmbeddingsForAdditionalImages()
            throws Exception {

        nu.pattern.OpenCV.loadLocally();

        OnnxModelConfig config = new OnnxModelConfig();
        OrtEnvironment environment = config.ortEnvironment();

        try (
                OrtSession detectorSession =
                        config.faceDetectionSession(
                                environment,
                                "models/buffalo_l/det_10g.onnx"
                        );

                OrtSession recognitionSession =
                        config.faceRecognitionSession(
                                environment,
                                "models/buffalo_l/w600k_r50.onnx"
                        )
        ) {

            ScrfdFaceDetector detector =
                    new ScrfdFaceDetector(environment, detectorSession);

            ArcFaceEmbeddingService embeddingService =
                    new ArcFaceEmbeddingService(
                            environment,
                            recognitionSession
                    );

            String[] imagePaths = {
                    "src/test/resources/face-test-2.jpeg",
                    "src/test/resources/face-test-3.jpeg"
            };

            for (int i = 0; i < imagePaths.length; i++) {

                String imagePath = imagePaths[i];

                System.out.println("\nTesting: " + imagePath);

                Mat image = Imgcodecs.imread(imagePath);

                assertFalse(
                        image.empty(),
                        "Test image could not be loaded: " + imagePath
                );

                try {
                    var detections = detector.detect(image);

                    assertEquals(
                            1,
                            detections.size(),
                            "Expected exactly one face in " + imagePath
                    );

                    FaceDetection face = detections.get(0);

                    float[] embedding =
                            embeddingService.generateEmbedding(image, face);

                    assertNotNull(embedding);

                    assertEquals(512, embedding.length);

                    double norm = 0;

                    for (float value : embedding) {
                        assertTrue(Float.isFinite(value));
                        norm += (double) value * value;
                    }

                    norm = Math.sqrt(norm);

                    assertEquals(
                            1.0,
                            norm,
                            0.0001,
                            "Embedding must be L2 normalized."
                    );

                    String outputPath =
                            "target/java-embedding-" + (i + 2) + ".txt";

                    String embeddingText =
                            IntStream.range(0, embedding.length)
                                    .mapToObj(index ->
                                            Float.toString(embedding[index]))
                                    .collect(Collectors.joining(","));

                    Files.writeString(
                            Path.of(outputPath),
                            embeddingText
                    );

                    System.out.println("Face detected successfully.");
                    System.out.println("Embedding dimension: " + embedding.length);
                    System.out.println("Embedding L2 norm: " + norm);
                    System.out.println("Saved: " + outputPath);

                } finally {
                    image.release();
                }
            }

        } finally {
            environment.close();
        }
    }
}
