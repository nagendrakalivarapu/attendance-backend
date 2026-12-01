package com.face.config;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class OnnxModelConfig {

    @Bean
    public OrtEnvironment ortEnvironment() {
        return OrtEnvironment.getEnvironment();
    }

    @Bean(destroyMethod = "close")
    public OrtSession faceDetectionSession(
            OrtEnvironment environment,
            @Value("${face.models.detection:models/buffalo_l/det_10g.onnx}")
            String modelPath
    ) throws OrtException {

        return createSession(environment, modelPath);
    }

    @Bean(destroyMethod = "close")
    public OrtSession faceRecognitionSession(
            OrtEnvironment environment,
            @Value("${face.models.recognition:models/buffalo_l/w600k_r50.onnx}")
            String modelPath
    ) throws OrtException {

        return createSession(environment, modelPath);
    }

    private OrtSession createSession(
            OrtEnvironment environment,
            String modelPath
    ) throws OrtException {

        Path path = Path.of(modelPath).toAbsolutePath().normalize();

        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new IllegalStateException(
                    "ONNX model file is missing or unreadable: " + path
            );
        }

        OrtSession.SessionOptions options =
                new OrtSession.SessionOptions();

        try {
            options.setIntraOpNumThreads(2);
            options.setInterOpNumThreads(1);
            options.setOptimizationLevel(
                    OrtSession.SessionOptions.OptLevel.ALL_OPT
            );

            return environment.createSession(
                    path.toString(),
                    options
            );
        } finally {
            options.close();
        }
    }
}
