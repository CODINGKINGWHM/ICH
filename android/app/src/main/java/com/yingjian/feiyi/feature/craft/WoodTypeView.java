package com.yingjian.feiyi.feature.craft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.Nullable;

import com.yingjian.feiyi.R;

import java.util.Random;
import java.util.List;
import java.util.Collections;

public final class WoodTypeView extends View {
    enum Stage { COMPOSE, INK, COVERED, RESULT }

    interface InkListener {
        void brush(int slot, float amount);
    }

    interface SwapListener {
        void swap(int from, int to);
    }

    static final Typeface TYPEFACE = Typeface.create("serif", Typeface.BOLD);
    static final int CAPACITY = 8;
    private static final int ROWS = 4;
    private static final int WIDTH = 360;
    private static final int HEIGHT = 480;
    private static final int BACKGROUND = 0xffe2d8c9;
    private static final int PAPER_MESH = 16;
    private static final PorterDuffXfermode LIFT_INK = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF tile = new RectF();
    private final RectF glyphBounds = new RectF();
    private final Rect woodSample = new Rect();
    private final RectF sheet = new RectF(43, 47, 317, 433);
    private final RectF tray = new RectF(60, 71, 300, 413);
    private final Path outline = new Path();
    private final Bitmap wood;
    private final Bitmap paper;
    private final Bitmap inkGrain = makeInkGrain();
    private final RectF printBounds = new RectF(0, 0, WIDTH, HEIGHT);
    private final float[] paperPoints = new float[(PAPER_MESH + 1) * (PAPER_MESH + 1) * 2];
    private final int[] paperLight = new int[paperPoints.length / 2];
    private final int[] printReveal = new int[paperLight.length];
    private final float touchSlop;
    private Bitmap printFace;
    private List<WoodGlyph> letters = Collections.emptyList();
    private float[] ink = new float[CAPACITY];
    private int lineSlots;
    private Stage stage = Stage.COMPOSE;
    private float transition = 1f;
    private boolean brushing;
    private float lastX;
    private float lastY;
    private InkListener listener;
    private SwapListener swapListener;
    private int pressedSlot = -1;
    private int targetSlot = -1;
    private int selectedSlot = -1;
    private boolean dragging;
    private float startX;
    private float startY;
    private float dragX;
    private float dragY;

    public WoodTypeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        wood = loadStock(R.drawable.craft_type_wood, .97f, .81f, .63f, -20f, -22f, -23f);
        paper = loadStock(R.drawable.craft_type_paper, .28f, .28f, .29f, 194f, 183f, 164f);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        paint.setTypeface(TYPEFACE);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void setInkListener(InkListener listener) {
        this.listener = listener;
    }

    void setSwapListener(SwapListener listener) {
        swapListener = listener;
    }

    void show(Stage stage, List<WoodGlyph> letters, float[] ink, float transition, int lineSlots) {
        this.stage = stage;
        this.letters = letters;
        this.ink = ink;
        this.transition = transition;
        this.lineSlots = lineSlots;
        if (stage != Stage.INK) brushing = false;
        if (stage != Stage.COMPOSE || selectedSlot >= letters.size()) selectedSlot = -1;
        if (stage != Stage.COMPOSE || pressedSlot >= letters.size()) clearDrag();
        if (stage != Stage.RESULT) printFace = null;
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
            if (stage == Stage.RESULT) {
                int layer = canvas.saveLayerAlpha(tray.left - 12, tray.top - 12, tray.right + 12,
                        tray.bottom + 12, Math.round(255f * (1f - smooth((transition - .4f) / .6f))));
                drawTray(canvas);
                canvas.restoreToCount(layer);
                drawMovingPaper(canvas, true);
            } else {
                drawTray(canvas);
                if (stage == Stage.COVERED) drawMovingPaper(canvas, false);
                if (brushing) drawBrush(canvas);
                if (dragging) drawDraggedTile(canvas);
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
        for (int depth = 10; depth > 2; depth -= 2) {
            paint.setColor(0x1839291e);
            canvas.drawRoundRect(tray.left - depth * .25f, tray.top + 4f, tray.right + depth * .75f,
                    tray.bottom + depth, 6, 6, paint);
        }
        canvas.save();
        outline.rewind();
        outline.addRoundRect(tray, 3, 3, Path.Direction.CW);
        canvas.clipPath(outline);
        paint.setAlpha(255);
        canvas.drawBitmap(wood, null, tray, paint);
        paint.setColor(0x48362316);
        canvas.drawRect(tray, paint);
        canvas.restore();

        paint.setColor(0xff4b3324);
        canvas.drawRect(71, 82, 289, 401, paint);
        paint.setColor(0xff6e5843);
        canvas.drawRect(77, 89, 283, 394, paint);
        paint.setColor(0x46624a34);
        canvas.drawRect(77, 89, 283, 95, paint);
        int slots = lineSlots == 0 ? CAPACITY : lineSlots;
        for (int i = 0; i < slots; i++) {
            placeTile(i);
            if (i < letters.size() && (!dragging || i != pressedSlot)) {
                drawTile(canvas, i, false);
            } else {
                paint.setColor(0x253a2920);
                canvas.drawRoundRect(tile, 2f, 2f, paint);
            }
            boolean prompted = lineSlots != 0 && stage == Stage.COMPOSE && i == letters.size()
                    && !dragging && selectedSlot < 0;
            if (prompted || i == (dragging ? targetSlot : selectedSlot)) drawSlotOutline(canvas);
        }
    }

    private void drawTile(Canvas canvas, int slot, boolean lifted) {
        float depth = lifted ? 8f : 4f;
        paint.setColor(lifted ? 0x693b2a21 : 0x4231241b);
        canvas.drawRoundRect(tile.left + 1f, tile.top + depth, tile.right + depth, tile.bottom + depth + 2f,
                3, 3, paint);
        paint.setColor(0xff66442d);
        canvas.drawRoundRect(tile.left, tile.top + 3, tile.right + 1f, tile.bottom + 4f, 3, 3, paint);
        int seed = letters.get(slot).key().hashCode() & 0x7fffffff;
        int width = wood.getWidth() / 2;
        int left = seed % (wood.getWidth() - width + 1);
        int top = (seed / 13) % (wood.getHeight() - width + 1);
        woodSample.set(left, top, left + width, top + width);
        canvas.save();
        outline.rewind();
        outline.addRoundRect(tile, 3, 3, Path.Direction.CW);
        canvas.clipPath(outline);
        paint.setAlpha(255);
        canvas.drawBitmap(wood, woodSample, tile, paint);
        paint.setColor((19 + seed % 24) << 24 | 0x382317);
        canvas.drawRect(tile, paint);
        paint.setColor(0x5edbb989);
        canvas.drawLine(tile.left, tile.top + 1, tile.right, tile.top + 1, paint);
        canvas.drawLine(tile.left + 1, tile.top, tile.left + 1, tile.bottom, paint);
        paint.setColor(0x8942281a);
        canvas.drawLine(tile.left, tile.bottom - 1, tile.right, tile.bottom - 1, paint);

        canvas.scale(-1f, 1f, tile.centerX(), tile.centerY());
        float x = tile.centerX();
        float textSize = lineSlots == 0 ? 48f : tile.height() * .86f;
        float baseline = tile.centerY() + (lineSlots == 0 ? 14f : textSize * .30f);
        paint.setTextSize(textSize);
        paint.setColor(0xff593b27);
        drawGlyph(canvas, slot, x - 1.55f, baseline + 1.85f);
        paint.setColor(0xffd8b080);
        drawGlyph(canvas, slot, x + .5f, baseline - .6f);
        paint.setColor(blend(0xffc8a576, 0xff201c18, ink[slot]));
        drawGlyph(canvas, slot, x, baseline);
        canvas.restore();
    }

    private void drawGlyph(Canvas canvas, int slot, float x, float baseline) {
        WoodGlyph glyph = letters.get(slot);
        if (glyph.handwriting() == null) {
            canvas.drawText(glyph.label(), x, baseline, paint);
            return;
        }
        float size = paint.getTextSize();
        float top = baseline - size * .80f;
        glyphBounds.set(x - size / 2, top, x + size / 2, top + size);
        paint.setColorFilter(new PorterDuffColorFilter(paint.getColor() | 0xff000000, PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(glyph.handwriting(), null, glyphBounds, paint);
        paint.setColorFilter(null);
    }

    private void drawSlotOutline(Canvas canvas) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f);
        paint.setColor(0xfff1cf97);
        canvas.drawRoundRect(tile.left - 2, tile.top - 2, tile.right + 2, tile.bottom + 2, 4, 4, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawDraggedTile(Canvas canvas) {
        placeTile(pressedSlot);
        tile.offset(dragX - startX, dragY - startY - 5f);
        canvas.save();
        canvas.scale(1.055f, 1.055f, tile.centerX(), tile.centerY());
        drawTile(canvas, pressedSlot, true);
        canvas.restore();
    }

    private void drawBrush(Canvas canvas) {
        canvas.save();
        canvas.translate(lastX, lastY);
        canvas.rotate(-22);
        paint.setColor(0x4333251b);
        canvas.drawOval(-19, -5, 24, 15, paint);
        paint.setColor(0xff45372b);
        canvas.drawOval(-19, -8, 20, 10, paint);
        paint.setColor(0xff8a715d);
        canvas.drawRoundRect(-16, -9, 17, 1, 5, 5, paint);
        paint.setColor(0xff6e4830);
        canvas.drawRoundRect(-4, -39, 5, -3, 4, 4, paint);
        paint.setColor(0xff977156);
        canvas.drawRoundRect(-2, -37, 1, -8, 1, 1, paint);
        canvas.restore();
    }

    private void placeTile(int i) {
        if (lineSlots > 0) {
            float pitch = 290f / lineSlots;
            float top = 98f + i * pitch;
            tile.set(WIDTH / 2f - 37f, top, WIDTH / 2f + 37f, top + pitch - 6f);
            return;
        }
        float left = 88f + i / ROWS * 106f;
        float top = 96f + i % ROWS * 75f;
        tile.set(left, top, left + 78f, top + 62f);
    }

    private void drawPrint(Canvas canvas) {
        paint.setAlpha(255);
        canvas.drawBitmap(paper, null, sheet, paint);
        int layer = canvas.saveLayer(sheet, null);
        for (int i = 0; i < letters.size(); i++) {
            if (ink[i] <= 0f) continue;
            placeTile(i);
            float textSize = lineSlots == 0 ? 53f : tile.height() * 1.03f;
            paint.setTextSize(textSize);
            float x = WIDTH - tile.centerX();
            float baseline = tile.centerY() + (lineSlots == 0 ? 16f : textSize * .30f);
            float density = (float) Math.sqrt(ink[i]);
            paint.setColor(0xff3c3022);
            paint.setAlpha(Math.round(45f * density));
            drawGlyph(canvas, i, x + .6f, baseline + .32f);
            paint.setColor(0xff2b261d);
            paint.setAlpha(Math.round(230 * density));
            drawGlyph(canvas, i, x, baseline);
        }
        paint.setAlpha(255);
        paint.setXfermode(LIFT_INK);
        canvas.drawBitmap(inkGrain, null, printBounds, paint);
        paint.setXfermode(null);
        canvas.restoreToCount(layer);
    }

    private void drawMovingPaper(Canvas canvas, boolean revealing) {
        float wave = (float) Math.sin(Math.PI * transition);
        float slide = revealing ? 0f : 1f - transition;
        for (int row = 0; row <= PAPER_MESH; row++) {
            float y = row / (float) PAPER_MESH;
            for (int col = 0; col <= PAPER_MESH; col++) {
                float x = col / (float) PAPER_MESH;
                int index = row * (PAPER_MESH + 1) + col;
                float corner = (1f - y) * (1f - y) * (.35f + .65f * x);
                float bend = revealing ? wave * corner : slide * corner;
                paperPoints[index * 2] = sheet.left + x * sheet.width() + bend * 33f - slide * 26f;
                paperPoints[index * 2 + 1] = sheet.top + y * sheet.height() - bend * 86f - slide * 58f;
                int light = Math.round(255f - 47f * bend);
                int shading = light << 16 | light << 8 | light;
                paperLight[index] = 0xff000000 | shading;
                if (revealing) {
                    float turn = .70f * y + .15f * (1f - x);
                    int alpha = Math.round(255f * smooth((transition - turn) / .15f));
                    printReveal[index] = alpha << 24 | shading;
                }
            }
        }
        outline.rewind();
        outline.moveTo(paperPoints[0], paperPoints[1]);
        for (int col = 1; col <= PAPER_MESH; col++) addPaperEdge(0, col);
        for (int row = 1; row <= PAPER_MESH; row++) addPaperEdge(row, PAPER_MESH);
        for (int col = PAPER_MESH - 1; col >= 0; col--) addPaperEdge(PAPER_MESH, col);
        for (int row = PAPER_MESH - 1; row > 0; row--) addPaperEdge(row, 0);
        outline.close();
        canvas.save();
        canvas.translate(3f + 6f * wave, 5f + 9f * wave);
        paint.setColor(0x42413123);
        canvas.drawPath(outline, paint);
        canvas.restore();
        paint.setAlpha(255);
        canvas.drawBitmapMesh(paper, PAPER_MESH, PAPER_MESH, paperPoints, 0, paperLight, 0, paint);
        if (revealing) {
            if (printFace == null) printFace = renderPrint();
            canvas.drawBitmapMesh(printFace, PAPER_MESH, PAPER_MESH, paperPoints, 0, printReveal, 0, paint);
        }
    }

    private void addPaperEdge(int row, int col) {
        int index = 2 * (row * (PAPER_MESH + 1) + col);
        outline.lineTo(paperPoints[index], paperPoints[index + 1]);
    }

    private static float smooth(float value) {
        float t = Math.max(0f, Math.min(1f, value));
        return t * t * (3f - 2f * t);
    }

    private float scale() {
        return Math.min(getWidth() / (float) WIDTH, getHeight() / (float) HEIGHT);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float scale = scale();
        if (scale <= 0f) return false;
        float x = (event.getX() - (getWidth() - WIDTH * scale) / 2f) / scale;
        float y = (event.getY() - (getHeight() - HEIGHT * scale) / 2f) / scale;
        int action = event.getActionMasked();
        if (stage == Stage.COMPOSE && swapListener != null) return moveType(action, x, y, scale);
        if (stage != Stage.INK || listener == null) return false;
        switch (action) {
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
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> brushing = false;
            default -> { }
        }
        invalidate();
        return true;
    }

    private boolean moveType(int action, float x, float y, float scale) {
        switch (action) {
            case MotionEvent.ACTION_DOWN -> {
                pressedSlot = occupiedSlot(x, y);
                if (pressedSlot < 0) return false;
                startX = x;
                startY = y;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (pressedSlot < 0) return false;
                if (!dragging && Math.hypot(x - startX, y - startY) * scale > touchSlop) {
                    dragging = true;
                    selectedSlot = -1;
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                }
                dragX = x;
                dragY = y;
                targetSlot = occupiedSlot(x, y);
            }
            case MotionEvent.ACTION_UP -> {
                if (pressedSlot < 0) return false;
                if (dragging) {
                    int destination = occupiedSlot(x, y);
                    if (destination >= 0 && destination != pressedSlot) swap(pressedSlot, destination);
                } else {
                    performClick();
                    if (selectedSlot >= 0 && selectedSlot != pressedSlot) {
                        swap(selectedSlot, pressedSlot);
                    } else {
                        selectedSlot = selectedSlot == pressedSlot ? -1 : pressedSlot;
                    }
                }
                clearDrag();
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> clearDrag();
            default -> { }
        }
        invalidate();
        return true;
    }

    private void swap(int from, int to) {
        selectedSlot = -1;
        swapListener.swap(from, to);
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void clearDrag() {
        pressedSlot = -1;
        targetSlot = -1;
        dragging = false;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void inkAt(float x, float y, float amount) {
        int slot = occupiedSlot(x, y);
        if (slot >= 0) listener.brush(slot, amount);
    }

    private int occupiedSlot(float x, float y) {
        for (int i = 0; i < letters.size(); i++) {
            placeTile(i);
            if (tile.contains(x, y)) return i;
        }
        return -1;
    }

    private static int blend(int from, int to, float fraction) {
        return Color.rgb(Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * fraction),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * fraction),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * fraction));
    }

    private Bitmap loadStock(int resource, float r, float g, float b,
                             float redBias, float greenBias, float blueBias) {
        Bitmap sample = BitmapFactory.decodeResource(getResources(), resource);
        Bitmap stock = Bitmap.createBitmap(sample.getWidth(), sample.getHeight(), Bitmap.Config.ARGB_8888);
        Paint tint = new Paint();
        tint.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{
                .30f * r, .59f * r, .11f * r, 0f, redBias,
                .30f * g, .59f * g, .11f * g, 0f, greenBias,
                .30f * b, .59f * b, .11f * b, 0f, blueBias,
                0f, 0f, 0f, 1f, 0f
        })));
        new Canvas(stock).drawBitmap(sample, 0, 0, tint);
        sample.recycle();
        return stock;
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
