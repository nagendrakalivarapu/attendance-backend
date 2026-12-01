package com.smartattendance.face.recognition;

import com.face.recognition.FaceEmbeddingCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FaceEmbeddingCodecTest {

    private final FaceEmbeddingCodec codec = new FaceEmbeddingCodec();

    @Test
    void shouldEncodeAndDecodeEmbeddingWithoutLosingValues() {

        float[] original = new float[512];

        for (int i = 0; i < original.length; i++) {
            original[i] = (float) Math.sin(i * 0.1);
        }

        byte[] encoded = codec.encode(original);
        float[] decoded = codec.decode(encoded);

        assertEquals(2048, encoded.length);
        assertEquals(512, decoded.length);

        for (int i = 0; i < original.length; i++) {
            assertEquals(original[i], decoded[i], 0.0f);
        }
    }

    @Test
    void shouldRejectIncorrectEmbeddingSize() {

        float[] invalid = new float[256];

        assertThrows(
                IllegalArgumentException.class,
                () -> codec.encode(invalid)
        );
    }

    @Test
    void shouldRejectIncorrectStoredByteSize() {

        byte[] invalid = new byte[100];

        assertThrows(
                IllegalArgumentException.class,
                () -> codec.decode(invalid)
        );
    }
}