
package com.smartattendance.face.detection;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import com.face.detection.FaceDetection;
import com.face.detection.ScrfdFaceDetector;
import nu.pattern.OpenCV;

import org.junit.jupiter.api.Test;
import org.opencv.core.Mat;
import org.opencv.imgcodecs.Imgcodecs;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScrfdFaceDetectorTest {

    @Test
    void shouldDetectFaceFromImage() throws Exception {

        OpenCV.loadLocally();

        Path modelPath = Path.of(
                "models/buffalo_l/det_10g.onnx"
        ).toAbsolutePath();

        Path imagePath = Path.of(
                "src/test/resources/face-test.jpg"
        ).toAbsolutePath();

        assertTrue(
                modelPath.toFile().exists(),
                "SCRFD model file is missing"
        );

        assertTrue(
                imagePath.toFile().exists(),
                "Test photograph is missing"
        );

        OrtEnvironment environment =
                OrtEnvironment.getEnvironment();

        try (OrtSession.SessionOptions options =
                     new OrtSession.SessionOptions()) {

            try (OrtSession session =
                         environment.createSession(
                                 modelPath.toString(),
                                 options
                         )) {

                ScrfdFaceDetector detector =
                        new ScrfdFaceDetector(
                                environment,
                                session
                        );

                Mat image = Imgcodecs.imread(
                        imagePath.toString()
                );

                try {
                    assertFalse(
                            image.empty(),
                            "Could not load test photograph"
                    );

                    List<FaceDetection> detections =
                            detector.detect(image);

                    System.out.println(
                            "\n========== SCRFD RESULTS =========="
                    );

                    System.out.println(
                            "Number of faces: " + detections.size()
                    );

                    for (int i = 0; i < detections.size(); i++) {

                        FaceDetection face = detections.get(i);

                        System.out.println(
                                "\nFace " + (i + 1)
                        );

                        System.out.println(
                                "Confidence: " + face.confidence()
                        );

                        System.out.println(
                                "Bounding box: "
                                        + face.x1() + ", "
                                        + face.y1() + ", "
                                        + face.x2() + ", "
                                        + face.y2()
                        );

                        System.out.println("Landmarks:");

                        for (float[] point : face.landmarks()) {
                            System.out.println(
                                    point[0] + ", " + point[1]
                            );
                        }
                    }

                    System.out.println(
                            "===================================="
                    );

                    assertFalse(
                            detections.isEmpty(),
                            "No face detected in the test photograph"
                    );

                } finally {
                    image.release();
                }
            }
        }
    }
}
