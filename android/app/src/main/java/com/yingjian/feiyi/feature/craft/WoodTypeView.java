package com.yingjian.feiyi.feature.craft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Random;

public final class WoodTypeView extends View {
    enum Stage { COMPOSE, INK, COVERED, RESULT }

    interface InkListener {
        void brush(int slot, float amount);
    }

    static final Typeface TYPEFACE = Typeface.create("serif", Typeface.BOLD);
    static final int CAPACITY = 8;
    private static final int ROWS = 4;
    private static final int WIDTH = 360;
    private static final int HEIGHT = 480;
    private static final int BACKGROUND = 0xffe8dfd1;
    private static final PorterDuffXfermode LIFT_INK = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF tile = new RectF();
    private final RectF sheet = new RectF(43, 47, 317, 433);
    private final RectF tray = new RectF(60, 71, 300, 413);
    private final Path curl = new Path();
    private final Bitmap wood = makeWood();
    private final Bitmap paper = makePaper();
    private final Bitmap inkGrain = makeInkGrain();
    private final RectF printBounds = new RectF(0, 0, WIDTH, HEIGHT);
    private String letters = "";
    private float[] ink = new float[CAPACITY];
    private Stage stage = Stage.COMPOSE;
    private float transition = 1f;
    private boolean brushing;
    private float lastX;
    private float lastY;
    private InkListener listener;

    public WoodTypeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        paint.setTypeface(TYPEFACE);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void setInkListener(InkListener listener) {
        this.listener = listener;
    }

    void show(Stage stage, String letters, float[] ink, float transition) {
        this.stage = stage;
        this.letters = letters;
        this.ink = ink;
        this.transition = transition;
        if (stage != Stage.INK) brushing = false;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(BACKGROUND);
        float scale = scale();
        if (scale <= 0f) return;
        canvas.save();
        canvas.translate((getWidth() - WIDTH * scale) / 2f, (getHeight() - HEIGHT * scale) / 2f);
        canvas.scale(scale, scale);
        if (stage == Stage.RESULT && transition == 1f) {
            paint.setColor(0x30422f1f);
            canvas.drawRect(sheet.left + 3, sheet.top + 5, sheet.right + 3, sheet.bottom + 5, paint);
            drawPrint(canvas);
        } else {
            drawTray(canvas);
            if (stage == Stage.COVERED) {
                drawCover(canvas, 1f - transition);
            } else if (stage == Stage.RESULT) {
                int layer = canvas.saveLayerAlpha(null, Math.round(255 * transition));
                drawPrint(canvas);
                canvas.restoreToCount(layer);
                drawCover(canvas, transition);
            } else if (brushing) {
                paint.setColor(0x30342618);
                canvas.drawCircle(lastX, lastY, 21f, paint);
                paint.setColor(0x88796043);
                canvas.drawOval(lastX - 13, lastY - 8, lastX + 13, lastY + 8, paint);
            }
        }
        canvas.restore();
    }

    Bitmap renderPrint() {
        Bitmap image = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.scale(image.getWidth() / sheet.width(), image.getHeight() / sheet.height());
        canvas.translate(-sheet.left, -sheet.top);
        drawPrint(canvas);
        return image;
    }

    private void drawTray(Canvas canvas) {
        paint.setColor(0x4543311f);
        canvas.drawRoundRect(tray.left + 3, tray.top + 6, tray.right + 3, tray.bottom + 6, 5, 5, paint);
        paint.setColor(0xff563927);
        canvas.drawRoundRect(tray, 5f, 5f, paint);
        paint.setAlpha(255);
        canvas.drawBitmap(wood, null, tray, paint);
        paint.setColor(0xff644734);
        canvas.drawRect(74f, 84f, 286f, 399f, paint);
        paint.setColor(0xff785742);
        canvas.drawRect(80f, 90f, 280f, 393f, paint);
        for (int i = 0; i < CAPACITY; i++) {
            placeTile(i);
            if (i >= letters.length()) {
                paint.setColor(0x35614933);
                canvas.drawRoundRect(tile, 2f, 2f, paint);
                continue;
            }
            paint.setColor(0xff4e3220);
            canvas.drawRoundRect(tile.left, tile.top + 4f, tile.right + 2f, tile.bottom + 6f, 3f, 3f, paint);
            paint.setAlpha(255);
            canvas.drawBitmap(wood, null, tile, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(.75f);
            paint.setColor(0xffb78f62);
            canvas.drawRoundRect(tile, 2f, 2f, paint);
            paint.setStyle(Paint.Style.FILL);

            canvas.save();
            canvas.scale(-1f, 1f, tile.centerX(), tile.centerY());
            float x = tile.centerX();
            float baseline = tile.centerY() + 14;
            paint.setTextSize(48f);
            paint.setColor(0xff735036);
            canvas.drawText(letters, i, i + 1, x + 1.35f, baseline + 1.5f, paint);
            paint.setColor(blend(0xffeac595, 0xff29231c, ink[i]));
            canvas.drawText(letters, i, i + 1, x, baseline, paint);
            canvas.restore();
        }
    }

    private void placeTile(int i) {
        float left = 88f + i / ROWS * 106f;
        float top = 96f + i % ROWS * 75f;
        tile.set(left, top, left + 78f, top + 62f);
    }

    private void drawPrint(Canvas canvas) {
        paint.setAlpha(255);
        canvas.drawBitmap(paper, null, sheet, paint);
        int layer = canvas.saveLayer(sheet, null);
        paint.setTextSize(53f);
        for (int i = 0; i < letters.length(); i++) {
            if (ink[i] <= 0f) continue;
            placeTile(i);
            paint.setColor(0xff2b261d);
            paint.setAlpha(Math.round(230 * (float) Math.sqrt(ink[i])));
            canvas.drawText(letters, i, i + 1, WIDTH - tile.centerX(), tile.centerY() + 16f, paint);
        }
        paint.setAlpha(255);
        paint.setXfermode(LIFT_INK);
        canvas.drawBitmap(inkGrain, null, printBounds, paint);
        paint.setXfermode(null);
        canvas.restoreToCount(layer);
    }

    private void drawCover(Canvas canvas, float lift) {
        if (lift >= 1f) return;
        float top = sheet.top + sheet.height() * lift;
        float bow = 25f * (float) Math.sin(Math.PI * lift);
        float width = 19f * lift;
        curl.rewind();
        curl.moveTo(sheet.left + width, top - bow * .6f);
        curl.quadTo(sheet.centerX() - 24, top + bow * 1.8f, sheet.right - width, top - bow);
        curl.lineTo(sheet.right, sheet.bottom);
        curl.lineTo(sheet.left, sheet.bottom);
        curl.close();
        canvas.save();
        canvas.translate(3, 5);
        paint.setColor(0x62473524);
        canvas.drawPath(curl, paint);
        canvas.restore();
        canvas.save();
        canvas.clipPath(curl);
        paint.setAlpha(255);
        canvas.drawBitmap(paper, null, sheet, paint);
        paint.setShader(new LinearGradient(0, top - bow, 0, top + 45,
                new int[]{0x005b4127, 0x4197754d, 0x005b4127}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(sheet, paint);
        paint.setShader(null);
        canvas.restore();
    }

    private float scale() {
        return Math.min(getWidth() / (float) WIDTH, getHeight() / (float) HEIGHT);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (stage != Stage.INK || listener == null || scale() <= 0) return false;
        float scale = scale();
        float x = (event.getX() - (getWidth() - WIDTH * scale) / 2f) / scale;
        float y = (event.getY() - (getHeight() - HEIGHT * scale) / 2f) / scale;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                if (!tray.contains(x, y)) return false;
                brushing = true;
                lastX = x;
                lastY = y;
                inkAt(x, y, .24f);
            }
            case MotionEvent.ACTION_MOVE -> {
                if (!brushing) return false;
                float dx = x - lastX;
                float dy = y - lastY;
                float distance = (float) Math.hypot(dx, dy);
                int steps = Math.max(1, (int) Math.ceil(distance / 9f));
                for (int step = 1; step <= steps; step++) {
                    float fraction = step / (float) steps;
                    inkAt(lastX + dx * fraction, lastY + dy * fraction, distance / steps * .009f);
                }
                lastX = x;
                lastY = y;
            }
            case MotionEvent.ACTION_UP -> {
                if (brushing) performClick();
                brushing = false;
            }
            case MotionEvent.ACTION_CANCEL -> brushing = false;
            default -> { }
        }
        invalidate();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void inkAt(float x, float y, float amount) {
        for (int i = 0; i < letters.length(); i++) {
            placeTile(i);
            if (tile.contains(x, y)) {
                listener.brush(i, amount);
                return;
            }
        }
    }

    private static int blend(int from, int to, float fraction) {
        return Color.rgb(Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * fraction),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * fraction),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * fraction));
    }

    private static Bitmap makeWood() {
        int[] pixels = new int[160 * 184];
        Random random = new Random(61);
        for (int y = 0; y < 184; y++) {
            for (int x = 0; x < 160; x++) {
                double grain = x * 1.07 + Math.sin(y * .031 + x * .04) * 2.4
                        + Math.sin(y * .018) * 2.7;
                int shade = (int) (Math.sin(grain) * 6 + Math.cos(grain * .17) * 11
                        + Math.sin(grain * .83) * 3) + random.nextInt(7) - 3;
                pixels[y * 160 + x] = Color.rgb(165 + shade, 122 + shade, 83 + shade);
            }
        }
        return Bitmap.createBitmap(pixels, 160, 184, Bitmap.Config.ARGB_8888);
    }

    private static Bitmap makePaper() {
        int width = 448;
        int height = 630;
        int[] pixels = new int[width * height];
        Random random = new Random(112);
        for (int i = 0; i < pixels.length; i++) {
            int grain = random.nextInt(8) - 4;
            pixels[i] = Color.rgb(244 + grain, 234 + grain, 215 + grain);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        Canvas canvas = new Canvas(bitmap);
        Paint fibers = new Paint(Paint.ANTI_ALIAS_FLAG);
        fibers.setColor(0x1859442e);
        for (int i = 0; i < 5900; i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            canvas.drawLine(x, y, x + random.nextInt(5) - 1, y + random.nextInt(3) - 1, fibers);
        }
        return bitmap;
    }

    private static Bitmap makeInkGrain() {
        int[] pixels = new int[720 * 960];
        Random random = new Random(149);
        for (int i = 0; i < pixels.length; i++) {
            int alpha = random.nextInt(19);
            pixels[i] = (alpha == 0 ? 105 : alpha) << 24;
        }
        return Bitmap.createBitmap(pixels, 720, 960, Bitmap.Config.ARGB_8888);
    }
}
