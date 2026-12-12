package com.yingjian.feiyi.feature.craft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

public final class TieDyeView extends View {
    private static final int MESH = 36;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF cloth = new RectF();
    private final RectF basin = new RectF();
    private final RectF gatheredBounds = new RectF(-2.95f, -3.25f, 2.95f, 2.65f);
    private final float[] vertices = new float[(MESH + 1) * (MESH + 1) * 2];
    private final DyeCloth material;
    private final Bitmap naturalCloth;
    private final Path cord = new Path();
    private final Shader water = new LinearGradient(0, -1, 0, 1, 0xff18354d, 0xff345e78,
            Shader.TileMode.CLAMP);

    private List<DyeCloth.Knot> knots = Collections.emptyList();
    private int tied;
    private float gather = 1f;
    private float immersion;
    private Bitmap dyed;
    private boolean dipping;
    private boolean colored;
    private boolean editable;
    private int downKnot = -1;
    private boolean touching;
    private DyeCloth.Knot movingKnot;
    private OnClothGesture listener;

    interface OnClothGesture {
        void finish(int knotIndex, float x, float y);
    }

    public TieDyeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        material = new DyeCloth(getResources());
        naturalCloth = material.render(Collections.emptyList());
        setFocusable(true);
    }

    DyeCloth clothMaterial() {
        return material;
    }

    void setListener(OnClothGesture listener) {
        this.listener = listener;
    }

    void setCloth(List<DyeCloth.Knot> knots, int tied, @Nullable Bitmap dyed,
                  float immersion, float gather, boolean dipping, boolean colored, boolean editable) {
        this.knots = knots;
        this.tied = tied;
        this.dyed = dyed;
        this.immersion = immersion;
        this.gather = gather;
        this.dipping = dipping;
        this.colored = colored;
        this.editable = editable;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xffeae4d8);
        float size = Math.min(getWidth() * .86f, getHeight() * .81f);
        float middleX = getWidth() * .5f;
        float middleY = getHeight() * .48f;
        float dipDepth = dipping ? (float) Math.sin(Math.PI * immersion) : 0f;
        int numberTied = Integer.bitCount(tied);
        if (dipping) drawBasin(canvas, middleX, middleY, size, dipDepth);
        float contraction = numberTied == 0 && colored ? gather : gather * numberTied / Math.max(1, knots.size());
        float half = size * (.5f - .075f * contraction
                - .18f * dipDepth);
        float clothY = middleY + size * .13f * dipDepth - (dipping ? size * .12f : 0f);
        cloth.set(middleX - half, clothY - half, middleX + half, clothY + half);
        drawCloth(canvas);
        if (dipping) {
            paint.setColor(0x34295674);
            paint.setAlpha((int) (95 * dipDepth));
            canvas.drawOval(basin, paint);
        }
    }

    private void drawBasin(Canvas canvas, float cx, float cy, float size, float depth) {
        basin.set(cx - .51f * size, cy - .27f * size, cx + .51f * size, cy + .54f * size);
        paint.setColor(0xff92806a);
        canvas.drawOval(basin, paint);
        basin.inset(size * .034f, size * .043f);
        canvas.save();
        canvas.translate(basin.centerX(), basin.centerY());
        canvas.scale(basin.width() * .5f, basin.height() * .5f);
        paint.setShader(water);
        canvas.drawOval(-1, -1, 1, 1, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.009f);
        for (int i = 0; i < 3; i++) {
            float ring = .36f + .20f * i + .08f * depth;
            paint.setColor(0x397bb1cb);
            canvas.drawOval(-ring, -ring * .85f, ring, ring * .85f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private void drawCloth(Canvas canvas) {
        if (cloth.isEmpty()) return;
        fillMesh();
        for (int spread = 5; spread >= 1; spread--) {
            paint.setColor((7 + (5 - spread) * 2) << 24 | 0x5a4733);
            canvas.drawRoundRect(cloth.left + 1 - spread, cloth.top + 4 - spread,
                    cloth.right + 2 + spread, cloth.bottom + 6 + spread, spread, spread, paint);
        }
        paint.setAlpha(255);
        Bitmap main = colored && dyed != null ? dyed : naturalCloth;
        canvas.drawBitmapMesh(main, MESH, MESH, vertices, 0, null, 0, paint);
        if (dipping && dyed != null) {
            paint.setAlpha((int) (255 * Math.min(1f, immersion * 1.55f)));
            canvas.drawBitmapMesh(dyed, MESH, MESH, vertices, 0, null, 0, paint);
            paint.setAlpha(255);
        }
        for (int i = 0; i < knots.size(); i++) {
            if ((tied & 1 << i) != 0) drawCord(canvas, visibleKnot(i));
        }
    }

    private void fillMesh() {
        int index = 0;
        for (int row = 0; row <= MESH; row++) {
            float y = row / (float) MESH;
            for (int col = 0; col <= MESH; col++) {
                float x = col / (float) MESH;
                float dx = 0;
                float dy = 0;
                for (int i = 0; i < knots.size(); i++) {
                    if ((tied & 1 << i) == 0) continue;
                    DyeCloth.Knot knot = visibleKnot(i);
                    float across = x - knot.x();
                    float down = y - knot.y();
                    float influence = 1f - (across * across + down * down) / .052f;
                    if (influence <= 0) continue;
                    float squeeze = influence * influence * gather * (knot.wide() ? .54f : .40f);
                    dx -= across * squeeze;
                    dy -= down * squeeze;
                }
                vertices[index++] = cloth.left + (x + dx) * cloth.width();
                vertices[index++] = cloth.top + (y + dy) * cloth.height();
            }
        }
    }

    private DyeCloth.Knot visibleKnot(int index) {
        return index == downKnot && movingKnot != null ? movingKnot : knots.get(index);
    }

    private void drawCord(Canvas canvas, DyeCloth.Knot knot) {
        float size = cloth.width() * (knot.wide() ? .039f : .030f);
        canvas.save();
        canvas.clipRect(cloth);
        canvas.translate(cloth.left + knot.x() * cloth.width(), cloth.top + knot.y() * cloth.height());
        canvas.scale(size, size);
        canvas.rotate((knot.x() - knot.y()) * 37f);
        paint.setAlpha(255);
        boolean wet = colored || (dipping && immersion > .45f);
        canvas.drawBitmap(wet ? material.wetGather : material.dryGather, null, gatheredBounds, paint);
        paint.setColor(wet ? 0x6d122a40 : 0x58785c3b);
        canvas.drawOval(-.94f, -.38f, .92f, .45f, paint);
        cord.reset();
        cord.moveTo(-1.11f, .80f);
        cord.cubicTo(-.73f, .79f, -.39f, .02f, -.03f, .15f);
        cord.cubicTo(.43f, .33f, .99f, .28f, .81f, -.18f);
        cord.cubicTo(.61f, -.59f, -.93f, -.69f, -.84f, -.06f);
        cord.cubicTo(-.77f, .40f, -.11f, .32f, .14f, .13f);
        cord.cubicTo(.54f, -.13f, .60f, .62f, 1.25f, .54f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(.24f);
        paint.setColor(0xff67543d);
        canvas.drawPath(cord, paint);
        canvas.translate(-.025f, -.035f);
        paint.setStrokeWidth(.106f);
        paint.setColor(wet ? 0xffbca98a : 0xffd9c5a4);
        canvas.drawPath(cord, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(wet ? 0xffa18b6d : 0xffbca785);
        canvas.drawOval(-.12f, .04f, .24f, .29f, paint);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!editable || listener == null || cloth.isEmpty()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                touching = cloth.contains(event.getX(), event.getY());
                if (!touching) return false;
                float x = (event.getX() - cloth.left) / cloth.width();
                float y = (event.getY() - cloth.top) / cloth.height();
                downKnot = hit(x, y);
                return true;
            }
            case MotionEvent.ACTION_UP -> {
                if (!touching) return false;
                touching = false;
                movingKnot = null;
                invalidate();
                performClick();
                listener.finish(downKnot, (event.getX() - cloth.left) / cloth.width(),
                        (event.getY() - cloth.top) / cloth.height());
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (touching && downKnot >= 0 && !colored) {
                    float x = (event.getX() - cloth.left) / cloth.width();
                    float y = (event.getY() - cloth.top) / cloth.height();
                    movingKnot = new DyeCloth.Knot(
                            Math.max(DyeCloth.KNOT_MARGIN, Math.min(1f - DyeCloth.KNOT_MARGIN, x)),
                            Math.max(DyeCloth.KNOT_MARGIN, Math.min(1f - DyeCloth.KNOT_MARGIN, y)),
                            knots.get(downKnot).wide());
                    invalidate();
                }
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                touching = false;
                movingKnot = null;
                invalidate();
            }
            default -> { }
        }
        return true;
    }

    private int hit(float x, float y) {
        int closest = -1;
        float smallest = .092f * .092f;
        for (int i = 0; i < knots.size(); i++) {
            if ((tied & 1 << i) == 0) continue;
            DyeCloth.Knot knot = knots.get(i);
            float dx = x - knot.x();
            float dy = y - knot.y();
            float distance = dx * dx + dy * dy;
            if (distance < smallest) {
                closest = i;
                smallest = distance;
            }
        }
        return closest;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
