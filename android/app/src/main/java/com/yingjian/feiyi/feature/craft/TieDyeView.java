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
    private final int[] shading = new int[(MESH + 1) * (MESH + 1)];
    private final int[] revealColors = new int[shading.length];
    private final float[] point = new float[2];
    private final DyeCloth material;
    private final Bitmap naturalCloth;
    private final Bitmap wetCloth;
    private final Path cord = new Path();
    private final Path edge = new Path();
    private final Shader water = new LinearGradient(0, -1, 0, 1, 0xff18354d, 0xff345e78,
            Shader.TileMode.CLAMP);

    private List<DyeCloth.Knot> knots = Collections.emptyList();
    private int tied;
    private int releasingKnot = -1;
    private float release = 1f;
    private float drape;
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
        wetCloth = material.renderWetCloth();
        setFocusable(true);
    }

    DyeCloth clothMaterial() {
        return material;
    }

    void setListener(OnClothGesture listener) {
        this.listener = listener;
    }

    void setCloth(List<DyeCloth.Knot> knots, int tied, @Nullable Bitmap dyed,
                  float immersion, int releasingKnot, float release,
                  boolean dipping, boolean colored, boolean editable) {
        this.knots = knots;
        this.tied = tied;
        this.dyed = dyed;
        this.immersion = immersion;
        this.releasingKnot = releasingKnot;
        this.release = release;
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
        if (dipping && immersion < 1f) {
            int fade = Math.round(255f * (1f - smooth((immersion - .73f) / .27f)));
            int layer = canvas.saveLayerAlpha(null, fade);
            drawBasin(canvas, middleX, middleY, size, dipDepth);
            canvas.restoreToCount(layer);
        }
        float wetForm = colored ? 1f : dipping ? smooth((immersion - .19f) / .66f) : 0f;
        float contraction = (Integer.bitCount(tied) + knotTension(releasingKnot)) / Math.max(1, knots.size());
        // The remaining ties still hold the cloth together. Lay it flat on the last release.
        float hang = tied != 0 ? .85f + .15f * contraction : knotTension(releasingKnot);
        drape = hang * wetForm;
        contraction = contraction * (1f - wetForm) + hang * wetForm;
        float halfWidth = size * (.5f - .075f * contraction - .154f * drape - .13f * dipDepth);
        float halfHeight = size * (.5f - .075f * contraction - .026f * drape - .17f * dipDepth);
        float clothY = middleY + size * (.13f * dipDepth - .055f * drape
                - (dipping ? .12f * (1f - immersion) : 0f));
        cloth.set(middleX - halfWidth, clothY - halfHeight, middleX + halfWidth, clothY + halfHeight);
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
        traceEdge();
        for (int spread = 5; spread >= 1; spread--) {
            canvas.save();
            canvas.translate(spread * .70f, 2 + spread * .95f);
            paint.setColor((7 + (5 - spread) * 2) << 24 | 0x5a4733);
            canvas.drawPath(edge, paint);
            canvas.restore();
        }
        paint.setAlpha(255);
        boolean fullyOpen = colored && tied == 0 && releasingKnot < 0 && dyed != null;
        Bitmap base = fullyOpen ? dyed : colored ? wetCloth : naturalCloth;
        canvas.drawBitmapMesh(base, MESH, MESH, vertices, 0, shading, 0, paint);
        if (dipping) {
            paint.setAlpha(Math.round(255f * smooth((immersion - .25f) / .49f)));
            canvas.drawBitmapMesh(wetCloth, MESH, MESH, vertices, 0, shading, 0, paint);
            paint.setAlpha(255);
        }
        if (colored && !fullyOpen && dyed != null) {
            canvas.drawBitmapMesh(dyed, MESH, MESH, vertices, 0, revealColors, 0, paint);
        }
        for (int i = 0; i < knots.size(); i++) {
            float strength = knotTension(i);
            if (strength > 0f) drawCord(canvas, visibleKnot(i), strength);
        }
    }

    private void fillMesh() {
        int index = 0;
        for (int row = 0; row <= MESH; row++) {
            float y = row / (float) MESH;
            for (int col = 0; col <= MESH; col++) {
                float x = col / (float) MESH;
                project(x, y);
                int vertex = index / 2;
                vertices[index++] = point[0];
                vertices[index++] = point[1];
                float folds = (float) (.58 * Math.sin(x * 29 + y * 4 + .8 * Math.sin(y * 6))
                        + .42 * Math.cos(x * 53 - y * 6));
                float opening = foldOpening(x, y);
                int light = (int) (255f - drape * (30f + folds * 29f) * (1f - .63f * opening));
                int rgb = light << 16 | light << 8 | light;
                shading[vertex] = 0xff000000 | rgb;
                if (colored) revealColors[vertex] = Math.round(255 * revealAt(x, y)) << 24 | rgb;
            }
        }
    }

    // Use the same warp for the mesh, the cords and hit testing.
    private void project(float x, float y) {
        float dx = 0f;
        float dy = 0f;
        for (int i = 0; i < knots.size(); i++) {
            DyeCloth.Knot knot = visibleKnot(i);
            float across = x - knot.x();
            float down = y - knot.y();
            float distance = across * across + down * down;
            float influence = 1f - distance / .068f;
            if (influence <= 0f) continue;
            float tension = 1f - localRelease(i, distance);
            float squeeze = influence * influence * tension * (knot.wide() ? .54f : .40f);
            float spring = i == releasingKnot
                    ? influence * (1f - tension) * tension * .72f * drape : 0f;
            dx += across * (spring - squeeze);
            dy += down * (spring - squeeze);
        }
        float fromCenter = x - .5f;
        float tapered = fromCenter * (1f - drape * (.34f * (1f - y) + .07f
                * (float) Math.sin(y * 8 + x * 2)));
        float twist = drape * (.068f * (2f * y - 1f) + .033f * (float) Math.sin(y * 7));
        float hem = (float) ((.010 + .011 * y) * Math.sin(x * 15 + y * 3)
                + (.004 + .004 * y) * Math.sin(x * 26 - y * 4));
        float sag = drape * (.17f * (1f - 4f * fromCenter * fromCenter) * (.38f + .62f * y)
                + (1f - y) * fromCenter * .07f + hem);
        point[0] = cloth.left + (.5f + tapered + twist + dx) * cloth.width();
        point[1] = cloth.top + (y + sag + dy) * cloth.height();
    }

    private float knotTension(int index) {
        if (index < 0) return 0f;
        return (tied & 1 << index) != 0 ? 1f : index == releasingKnot ? 1f - release : 0f;
    }

    private float localRelease(int index, float squaredDistance) {
        if (index != releasingKnot) return 1f - knotTension(index);
        float delay = Math.min(.52f, squaredDistance * 8f);
        return smooth((release - delay) / (1f - delay));
    }

    private float foldOpening(float x, float y) {
        if (drape == 0f) return 0f;
        float opened = 0f;
        for (int i = 0; i < knots.size(); i++) {
            if ((tied & 1 << i) != 0) continue;
            DyeCloth.Knot knot = knots.get(i);
            float dx = x - knot.x();
            float dy = y - knot.y();
            float distance = dx * dx + dy * dy;
            opened = Math.max(opened, localRelease(i, distance) * (1f - smooth(distance / .075f)));
        }
        return opened;
    }

    private float revealAt(float x, float y) {
        float revealed = tied == 0 ? release : 0f;
        if (revealed >= 1f) return 1f;
        for (int i = 0; i < knots.size(); i++) {
            if ((tied & 1 << i) != 0) continue;
            DyeCloth.Knot knot = knots.get(i);
            float across = x - knot.x();
            float down = y - knot.y();
            float distance = across * across + down * down;
            float loose = localRelease(i, distance);
            float limit = knot.radius() * (1.1f + 1.16f * loose);
            if (distance >= limit * limit) continue;
            float rim = 1f - smooth(((float) Math.sqrt(distance) / limit - .72f) / .28f);
            revealed = Math.max(revealed, loose * rim);
        }
        return revealed;
    }

    private void traceEdge() {
        edge.rewind();
        edge.moveTo(vertices[0], vertices[1]);
        for (int col = 1; col <= MESH; col++) addEdgePoint(0, col);
        for (int row = 1; row <= MESH; row++) addEdgePoint(row, MESH);
        for (int col = MESH - 1; col >= 0; col--) addEdgePoint(MESH, col);
        for (int row = MESH - 1; row > 0; row--) addEdgePoint(row, 0);
        edge.close();
    }

    private void addEdgePoint(int row, int col) {
        int index = 2 * (row * (MESH + 1) + col);
        edge.lineTo(vertices[index], vertices[index + 1]);
    }

    private static float smooth(float fraction) {
        float t = Math.max(0f, Math.min(1f, fraction));
        return t * t * (3f - 2f * t);
    }

    private DyeCloth.Knot visibleKnot(int index) {
        return index == downKnot && movingKnot != null ? movingKnot : knots.get(index);
    }

    private void drawCord(Canvas canvas, DyeCloth.Knot knot, float strength) {
        float size = cloth.width() * (knot.wide() ? .039f : .030f);
        project(knot.x(), knot.y());
        canvas.save();
        canvas.clipPath(edge);
        canvas.translate(point[0], point[1]);
        canvas.scale(size, size);
        canvas.rotate((knot.x() - knot.y()) * 37f);
        int opacity = Math.round(255f * strength);
        paint.setAlpha(opacity);
        boolean wet = colored || (dipping && immersion > .45f);
        canvas.drawBitmap(wet ? material.wetGather : material.dryGather, null, gatheredBounds, paint);
        int rope = canvas.saveLayerAlpha(-2f, -2f, 2f, 2f, opacity);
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
        canvas.restoreToCount(rope);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!editable || listener == null || cloth.isEmpty()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downKnot = hit(event.getX(), event.getY());
                touching = colored ? downKnot >= 0 : cloth.contains(event.getX(), event.getY());
                if (!touching) return false;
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
        float touchRadius = Math.max(getResources().getDisplayMetrics().density * 22f, cloth.width() * .09f);
        float smallest = touchRadius * touchRadius;
        for (int i = 0; i < knots.size(); i++) {
            if ((tied & 1 << i) == 0) continue;
            DyeCloth.Knot knot = knots.get(i);
            project(knot.x(), knot.y());
            float dx = x - point[0];
            float dy = y - point[1];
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
