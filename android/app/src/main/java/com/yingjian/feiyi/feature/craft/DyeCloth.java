package com.yingjian.feiyi.feature.craft;

import android.graphics.Bitmap;

import java.util.List;

final class DyeCloth {
    static final int SIZE = 640;
    static final float KNOT_MARGIN = .075f;

    record Knot(float x, float y, boolean wide) {
        float radius() {
            return wide ? .155f : .096f;
        }
    }

    private DyeCloth() {}

    static Bitmap render(List<Knot> knots) {
        int[] pixels = new int[SIZE * SIZE];
        float[] grainX = new float[SIZE];
        float[] grainY = new float[SIZE];
        for (int i = 0; i < SIZE; i++) {
            grainX[i] = (float) (Math.sin(i * 1.87) * 2.2 + Math.sin(i * .037) * 1.9);
            grainY[i] = (float) (Math.sin(i * 2.21) * 2.4 + Math.cos(i * .051) * 2.3);
        }
        for (int row = 0; row < SIZE; row++) {
            float y = (row + .5f) / SIZE;
            for (int col = 0; col < SIZE; col++) {
                float x = (col + .5f) / SIZE;
                float edge = Math.min(Math.min(x, 1 - x), Math.min(y, 1 - y));
                int hash = (col * 73856093) ^ (row * 19349663);
                hash ^= hash >>> 13;
                float fiber = ((hash & 31) - 15.5f) * .32f;
                float texture = grainX[col] + grainY[row] + fiber;
                float mottling = (float) (.038 * Math.sin(x * 12 + y * 8) + .028 * Math.cos(y * 16 - x * 6));
                float stain = knots.isEmpty() ? 0f : .92f + mottling;
                for (Knot knot : knots) {
                    float dx = (x - knot.x()) / knot.radius();
                    float dy = (y - knot.y()) / knot.radius();
                    float squared = dx * dx + dy * dy;
                    if (squared > 3.15f) continue;
                    float distance = (float) Math.sqrt(squared);
                    double angle = Math.atan2(dy, dx) + knot.x() * 7.3 + knot.y() * 5.7;
                    float spread = (float) (1f + .092 * Math.cos(angle * 2 - .4)
                            + .054 * Math.sin(angle * 3 + .8));
                    float pleats = (float) (.075 * Math.sin(angle * 9 + distance * .44)
                            + .047 * Math.cos(angle * 18 - distance * 2.1)
                            + .026 * Math.sin(angle * 31 + distance * 3.0));
                    float wetEdge = distance * spread + pleats + fiber * .007f;
                    float core = smooth((wetEdge - .31f) / .69f);
                    float rings = band(wetEdge, .66f, .14f) * .26f
                            + band(wetEdge, .99f, .16f) * .49f
                            + band(wetEdge, 1.30f, .13f) * .23f;
                    float thread = (float) (.18 * Math.pow(Math.max(0, Math.cos(angle * 42 + distance * 1.2)), 5));
                    float resistance = core - rings - thread * band(distance, .87f, .75f);
                    stain = Math.min(stain, clamp(resistance));
                }
                float density = clamp(stain + (knots.isEmpty() ? 0f : texture * .0035f));
                int red = Math.round(240 - 216 * density + texture);
                int green = Math.round(235 - 182 * density + texture);
                int blue = Math.round(221 - 133 * density + texture);
                int alpha = (int) (255 * clamp((edge * SIZE - 1.6f - fiber * .25f) / 2.3f));
                pixels[row * SIZE + col] = alpha << 24 | red << 16 | green << 8 | blue;
            }
        }
        return Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888);
    }

    private static float band(float value, float center, float width) {
        return smooth(1f - Math.abs(value - center) / width);
    }

    private static float smooth(float value) {
        float t = clamp(value);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
