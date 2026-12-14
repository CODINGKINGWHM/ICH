package com.yingjian.feiyi.feature.craft;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.yingjian.feiyi.R;

import java.util.List;
import java.util.Collections;

final class DyeCloth {
    static final int SIZE = 640;
    static final float KNOT_MARGIN = .075f;
    private static final int GATHER_SIZE = 152;
    private final float[] weave = new float[SIZE * SIZE];
    final Bitmap dryGather;
    final Bitmap wetGather;

    record Knot(float x, float y, boolean wide) {
        float radius() {
            return wide ? .155f : .096f;
        }
    }

    DyeCloth(Resources resources) {
        Bitmap sample = BitmapFactory.decodeResource(resources, R.drawable.craft_dye_weave);
        int[] pixels = new int[SIZE * SIZE];
        sample.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
        sample.recycle();
        float sum = 0f;
        for (int i = 0; i < pixels.length; i++) {
            int color = pixels[i];
            float luma = ((color >>> 16 & 255) * .299f + (color >>> 8 & 255) * .587f
                    + (color & 255) * .114f);
            weave[i] = luma;
            sum += luma;
        }
        float mean = sum / weave.length;
        for (int i = 0; i < weave.length; i++) {
            weave[i] = Math.max(-17f, Math.min(12f, (weave[i] - mean) * .77f));
        }
        dryGather = gatheredCloth(false);
        wetGather = gatheredCloth(true);
    }

    Bitmap render(List<Knot> knots) {
        return render(knots, !knots.isEmpty());
    }

    Bitmap renderWetCloth() {
        return render(Collections.emptyList(), true);
    }

    private Bitmap render(List<Knot> knots, boolean wet) {
        int[] pixels = new int[SIZE * SIZE];
        for (int row = 0; row < SIZE; row++) {
            float y = (row + .5f) / SIZE;
            for (int col = 0; col < SIZE; col++) {
                float x = (col + .5f) / SIZE;
                int index = row * SIZE + col;
                float edge = Math.min(Math.min(x, 1 - x), Math.min(y, 1 - y));
                float texture = weave[index];
                float mottling = (float) (.028 * Math.sin(x * 13.5 + y * 7) + .024 * Math.cos(y * 19 - x * 8));
                float stain = wet ? .93f + mottling : 0f;
                for (int i = 0; i < knots.size(); i++) {
                    Knot knot = knots.get(i);
                    float dx = (x - knot.x()) / knot.radius();
                    float dy = (y - knot.y()) / knot.radius();
                    float squared = dx * dx + dy * dy;
                    if (squared > 3.15f) continue;
                    float distance = (float) Math.sqrt(squared);
                    double angle = Math.atan2(dy, dx) + knot.x() * 7.3 + knot.y() * 5.7;
                    float spread = (float) (1f + .092 * Math.cos(angle * 2 - .4)
                            + .054 * Math.sin(angle * 3 + .8));
                    float pleats = (float) (.062 * Math.sin(angle * 6 + distance * 2.1)
                            + .030 * Math.cos(angle * 15 - distance * 2.8));
                    float wetEdge = distance * spread + pleats + texture * .003f;
                    float core = smooth((wetEdge - .20f) / .83f);
                    // Offset the outer resist band and break it where the pinched folds admit more dye.
                    float opening = (float) (.68 + .28 * Math.cos(angle * 3 + distance * 6));
                    float outer = (float) (1.18 + .062 * Math.sin(angle * 5 + 1.2));
                    float rings = band(wetEdge, .72f, .18f) * .27f
                            + band(wetEdge, outer, .17f) * .37f * opening;
                    float resistance = core - rings;
                    stain = Math.min(stain, clamp(resistance));
                }
                float density = clamp(stain - (wet ? texture * .0014f : 0f));
                int alpha = (int) (255 * clamp((edge * SIZE - 1.45f + texture * .055f) / 2.0f));
                pixels[index] = color(density, texture, alpha);
            }
        }
        return Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888);
    }

    private Bitmap gatheredCloth(boolean wet) {
        int[] pixels = new int[GATHER_SIZE * GATHER_SIZE];
        for (int row = 0; row < GATHER_SIZE; row++) {
            float y = (row + .5f) * 2f / GATHER_SIZE - 1f;
            for (int col = 0; col < GATHER_SIZE; col++) {
                float x = (col + .5f) * 2f / GATHER_SIZE - 1f;
                float r = (float) Math.sqrt(x * x + y * y);
                if (r >= 1f) continue;
                double direction = Math.atan2(y, x);
                float texture = weave[(174 + row * 2) * SIZE + 166 + col * 2];
                float rib = (float) (Math.cos(direction * 5 + 2.8 * r)
                        + .5 * Math.sin(direction * 8 - 4.1 * r));
                float ridge = rib * band(r, .47f, .48f) * (wet ? 9f : 19f);
                float shade = (wet ? 32f : 39f) * (-.47f * x - .80f * y) * (1f - r)
                        - (wet ? 18f : 25f) * band(r, .63f, .35f);
                float body = 1f - smooth((r - .62f) / .38f);
                pixels[row * GATHER_SIZE + col] = color(wet ? .87f + .05f * r : 0f,
                        texture + shade + ridge, Math.round(255 * body));
            }
        }
        return Bitmap.createBitmap(pixels, GATHER_SIZE, GATHER_SIZE, Bitmap.Config.ARGB_8888);
    }

    private static int color(float density, float texture, int alpha) {
        int red = channel(240 - 216 * density + texture);
        int green = channel(235 - 182 * density + texture);
        int blue = channel(221 - 133 * density + texture);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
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
