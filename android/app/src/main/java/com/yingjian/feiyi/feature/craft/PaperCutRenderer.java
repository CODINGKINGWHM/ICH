package com.yingjian.feiyi.feature.craft;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import java.util.Random;

/** Draws the same cut paths as individual paper layers during a fold. */
final class PaperCutRenderer {
    private static final int GRAIN_SIZE = 384;
    private static final Bitmap GRAIN = makeGrain();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Shader grain = new BitmapShader(GRAIN, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    private final Shader paperLight = new LinearGradient(-.8f, -.85f, .9f, .95f,
            new int[] { 0x32ffcd9d, 0x00ffecce, 0x250e0100 }, null, Shader.TileMode.CLAMP);
    private final Shader benchLight = new LinearGradient(0f, 0f, 1f, 1f,
            new int[] { 0xfff1e7d4, 0xffe7d9be, 0xffdfceb0 }, null, Shader.TileMode.CLAMP);
    private final Matrix transform = new Matrix();
    private final float[] bounds = { 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f };
    private final float[] projected = new float[8];

    PaperCutRenderer() {
        Matrix grainScale = new Matrix();
        grainScale.setScale(2.2f / GRAIN_SIZE, 2.2f / GRAIN_SIZE);
        grainScale.postTranslate(-1.1f, -1.1f);
        grain.setLocalMatrix(grainScale);
    }

    void bench(Canvas canvas, float width, float height) {
        canvas.save();
        canvas.scale(width, height);
        paint.setAlpha(255);
        paint.setShader(benchLight);
        canvas.drawRect(0f, 0f, 1f, 1f, paint);
        paint.setShader(null);
        canvas.restore();
    }

    void sheet(Canvas canvas, Path folded, Path opened, float progress, boolean guides, boolean freshSheet) {
        if (progress >= 1f) {
            shadow(canvas, opened, .014f, .021f);
            if (freshSheet) face(canvas, opened, 0);
            else artwork(canvas, opened);
            return;
        }
        boolean second = progress >= .5f;
        float phase = second ? (progress - .5f) * 2f : progress * 2f;
        float angle = (float) Math.PI * sharpen(phase);
        float lift = (float) Math.sin(angle);
        stack(canvas, folded, progress == 0f ? 4 : 2);
        if (second) {
            canvas.save();
            canvas.scale(-1f, 1f);
            stack(canvas, folded, 2);
            canvas.restore();
            if (phase > 0f) {
                flap(canvas, folded, false, true, angle, lift);
                flap(canvas, folded, true, true, angle, lift);
            }
        } else if (progress > 0f) {
            flap(canvas, folded, false, false, angle, lift);
        } else if (guides) {
            crease(canvas, folded, true, false);
        }
    }

    void artwork(Canvas canvas, Path opened) {
        face(canvas, opened, 0);
        crease(canvas, opened, false, true);
    }

    void scrap(Canvas canvas, Path scrap, float centerX, float centerY, float progress) {
        canvas.save();
        canvas.translate(.11f * progress, .39f * progress * progress);
        canvas.rotate(24f * progress, centerX, centerY);
        canvas.scale(1f - .20f * progress, 1f - .20f * progress, centerX, centerY);
        paint.setAlpha((int) (255 * (1f - progress * progress)));
        paint.setShader(grain);
        canvas.drawPath(scrap, paint);
        paint.setShader(null);
        paint.setAlpha(255);
        canvas.restore();
    }

    private void stack(Canvas canvas, Path path, int layers) {
        shadow(canvas, path, .013f, .023f);
        for (int layer = layers - 1; layer > 0; layer--) {
            canvas.save();
            canvas.translate(.0038f * layer, .0055f * layer);
            paint.setColor(layer % 2 == 0 ? 0xffc75c4b : 0xff752019);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
        face(canvas, path, 0);
    }

    private void flap(Canvas canvas, Path path, boolean left, boolean horizontal, float angle, float lift) {
        float cosine = (float) Math.cos(angle);
        if (Math.abs(cosine) < .005f) return;
        float axis = horizontal ? 0f : .5f;
        for (int i = 0; i < bounds.length; i += 2) {
            float x = left ? -bounds[i] : bounds[i];
            float y = bounds[i + 1];
            float distance = horizontal ? y : x;
            float perspective = 7.5f / (7.5f - distance * lift);
            projected[i] = horizontal ? x * perspective : x * cosine * perspective;
            projected[i + 1] = horizontal ? y * cosine * perspective : axis + (y - axis) * perspective;
        }
        if (!transform.setPolyToPoly(bounds, 0, projected, 0, 4)) return;
        canvas.save();
        canvas.translate(.039f * lift, .060f * lift);
        canvas.concat(transform);
        paint.setColor(0x2b372019);
        canvas.drawPath(path, paint);
        canvas.restore();
        canvas.save();
        canvas.concat(transform);
        face(canvas, path, (int) (38f * lift) + (cosine < 0f ? 8 : 0));
        canvas.restore();
    }

    private void face(Canvas canvas, Path path, int shade) {
        paint.setShader(grain);
        paint.setAlpha(255);
        canvas.drawPath(path, paint);
        paint.setShader(paperLight);
        canvas.drawPath(path, paint);
        paint.setShader(null);
        if (shade > 0) {
            paint.setColor(shade << 24 | 0x2c0d08);
            canvas.drawPath(path, paint);
        }
    }

    private void shadow(Canvas canvas, Path path, float x, float y) {
        for (int i = 4; i > 0; i--) {
            canvas.save();
            canvas.translate(x * i / 3f, y * i / 3f);
            paint.setColor((7 + (4 - i) * 8) << 24 | 0x573521);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    private void crease(Canvas canvas, Path path, boolean folded, boolean bothSides) {
        canvas.save();
        canvas.clipPath(path);
        float start = bothSides ? -1f : 0f;
        float ridge = folded ? .017f : 0f;
        for (int i = -3; i <= 3; i++) {
            float offset = ridge + i * .0035f;
            int opacity = (4 - Math.abs(i)) * (folded ? 13 : 9);
            paint.setColor(opacity << 24 | (i <= 0 ? 0xffd0a5 : 0x53201b));
            paint.setStrokeWidth(.0035f);
            canvas.drawLine(start, offset, 1f, offset, paint);
            canvas.drawLine(offset, start, offset, 1f, paint);
        }
        canvas.restore();
    }

    private static float sharpen(float phase) {
        return phase * phase * (3f - 2f * phase);
    }

    private static Bitmap makeGrain() {
        Random random = new Random(1729);
        int cell = 48;
        int gridSize = GRAIN_SIZE / cell + 1;
        int[] clouds = new int[gridSize * gridSize];
        for (int i = 0; i < clouds.length; i++) clouds[i] = random.nextInt(23) - 11;
        int[] grain = new int[GRAIN_SIZE * GRAIN_SIZE];
        for (int y = 0; y < GRAIN_SIZE; y++) {
            float v = sharpen((y % cell) / (float) cell);
            for (int x = 0; x < GRAIN_SIZE; x++) {
                float u = sharpen((x % cell) / (float) cell);
                int corner = x / cell + y / cell * gridSize;
                float top = clouds[corner] * (1f - u) + clouds[corner + 1] * u;
                float bottom = clouds[corner + gridSize] * (1f - u) + clouds[corner + gridSize + 1] * u;
                int pigment = (int) (top * (1f - v) + bottom * v);
                int fiber = random.nextInt(23) - 11;
                grain[y * GRAIN_SIZE + x] = 0xff000000 | (174 + fiber + pigment) << 16
                        | (38 + fiber / 2 + pigment) << 8 | (32 + fiber / 2 + pigment);
            }
        }
        Bitmap texture = Bitmap.createBitmap(GRAIN_SIZE, GRAIN_SIZE, Bitmap.Config.ARGB_8888);
        texture.setPixels(grain, 0, GRAIN_SIZE, 0, 0, GRAIN_SIZE, GRAIN_SIZE);
        Canvas paper = new Canvas(texture);
        Paint thread = new Paint(Paint.ANTI_ALIAS_FLAG);
        thread.setStrokeWidth(.55f);
        for (int index = 0; index < 1600; index++) {
            float x = random.nextFloat() * GRAIN_SIZE;
            float y = random.nextFloat() * GRAIN_SIZE;
            thread.setColor(random.nextBoolean() ? 0x29ffb77d : 0x2639100a);
            paper.drawLine(x, y, x + 1f + random.nextFloat() * 5f, y + random.nextFloat() * 2f, thread);
        }
        return texture;
    }
}
