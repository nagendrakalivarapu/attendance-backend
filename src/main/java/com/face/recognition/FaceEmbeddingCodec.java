package com.face.recognition;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

@Component
public class FaceEmbeddingCodec {

    private static final int EMBEDDING_SIZE = 512;
    private static final int FLOAT_BYTES = Float.BYTES;
    private static final int EXPECTED_BYTE_SIZE =
            EMBEDDING_SIZE * FLOAT_BYTES;

    private static final ByteOrder BYTE_ORDER = ByteOrder.LITTLE_ENDIAN;

    public byte[] encode(float[] embedding) {

        validateEmbedding(embedding);

        ByteBuffer buffer = ByteBuffer
                .allocate(EXPECTED_BYTE_SIZE)
                .order(BYTE_ORDER);

        for (float value : embedding) {
            buffer.putFloat(value);
        }

        return buffer.array();
    }

    public float[] decode(byte[] data) {

        if (data == null || data.length != EXPECTED_BYTE_SIZE) {
            throw new IllegalArgumentException(
                    "Stored face embedding must contain exactly "
                            + EXPECTED_BYTE_SIZE + " bytes."
            );
        }

        ByteBuffer buffer = ByteBuffer
                .wrap(data)
                .order(BYTE_ORDER);

        float[] embedding = new float[EMBEDDING_SIZE];

        for (int i = 0; i < EMBEDDING_SIZE; i++) {
            float value = buffer.getFloat();

            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Stored embedding contains an invalid value."
                );
            }

            embedding[i] = value;
        }

        return embedding;
    }

    private void validateEmbedding(float[] embedding) {

        if (embedding == null || embedding.length != EMBEDDING_SIZE) {
            throw new IllegalArgumentException(
                    "Face embedding must contain exactly 512 values."
            );
        }

        for (float value : embedding) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Face embedding contains an invalid value."
                );
            }
        }
    }
}
