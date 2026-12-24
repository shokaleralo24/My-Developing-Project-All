package com.rasvibe;

import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.RgbMatrix;

/**
 * Video-only brightness. Changes the colors of the video frames themselves,
 * so the phone screen and the app UI keep their own brightness.
 *
 * level: -1 (darkest) .. 0 (original video) .. +1 (brightest, about 300%).
 * The matrix is read for every frame, so changes show up instantly while playing.
 */
@UnstableApi
public final class VideoBrightnessEffect implements RgbMatrix {

    private volatile float level = 0f;

    public void setLevel(float value) {
        level = Math.max(-1f, Math.min(1f, value));
    }

    public float getLevel() {
        return level;
    }

    @Override
    public float[] getMatrix(long presentationTimeUs, boolean useHdr) {
        float l = level;
        float scale;
        float offset;
        if (l < 0f) {
            // Darker: scale the colors down, blacks stay black
            scale = 1f + l * 0.85f;
            offset = 0f;
        } else {
            // Brighter: lift the colors and add a small boost in the dark parts
            scale = 1f + l * 1.6f;   // up to about 3x at the top of the bar
            offset = l * 0.10f;
        }
        // 4x4 column-major (android.opengl.Matrix)
        return new float[] {
                scale, 0f, 0f, 0f,
                0f, scale, 0f, 0f,
                0f, 0f, scale, 0f,
                offset, offset, offset, 1f
        };
    }
}
