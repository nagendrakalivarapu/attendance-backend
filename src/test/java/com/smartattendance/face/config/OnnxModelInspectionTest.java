package com.smartattendance.face.config;
import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

class OnnxModelInspectionTest {

    @Test
    void inspectFaceModels() throws Exception {

        OrtEnvironment environment =
                OrtEnvironment.getEnvironment();

        inspect(environment, "models/buffalo_l/det_10g.onnx");
        inspect(environment, "models/buffalo_l/w600k_r50.onnx");
    }

    private void inspect(
            OrtEnvironment environment,
            String modelPath
    ) throws Exception {

        System.out.println("\n================================");
        System.out.println("MODEL: " + modelPath);
        System.out.println("================================");

        try (OrtSession session = environment.createSession(
                Path.of(modelPath).toAbsolutePath().toString(),
                new OrtSession.SessionOptions()
        )) {

            System.out.println("\nINPUTS:");

            for (Map.Entry<String, NodeInfo> entry :
                    session.getInputInfo().entrySet()) {

                System.out.println("Name: " + entry.getKey());

                if (entry.getValue().getInfo() instanceof TensorInfo info) {
                    System.out.println(
                            "Shape: " +
                            java.util.Arrays.toString(info.getShape())
                    );
                }
            }

            System.out.println("\nOUTPUTS:");

            for (Map.Entry<String, NodeInfo> entry :
                    session.getOutputInfo().entrySet()) {

                System.out.println("Name: " + entry.getKey());

                if (entry.getValue().getInfo() instanceof TensorInfo info) {
                    System.out.println(
                            "Shape: " +
                            java.util.Arrays.toString(info.getShape())
                    );
                }
            }
        }
    }
}
