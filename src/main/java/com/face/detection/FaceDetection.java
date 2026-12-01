package com.face.detection;

public record FaceDetection(
        float confidence,
        float x1,
        float y1,
        float x2,
        float y2,
        float[][] landmarks
) {
    public float width() {
        return x2 - x1;
    }

    public float height() {
        return y2 - y1;
    }
}
