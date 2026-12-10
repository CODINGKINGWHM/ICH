package com.yingjian.feiyi.feature.craft;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.Nullable;

import com.yingjian.feiyi.R;

import java.util.ArrayList;

public final class PaperCutView extends View {
    static final int PAPER_COLOR = 0xffad3b35;
    private static final int LIGHT_PAPER = 0xffcb5444;
    private static final int DARK_PAPER = 0xff912d29;

    private final PaperCutDocument paper = new PaperCutDocument();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trace = new Path();
    private final RectF board = new RectF();
    private final float[] stroke = new float[PaperCutDocument.MAX_COORDINATES - 16];
    private final Shader foldedPaper = new LinearGradient(0, 0, 1, 1, LIGHT_PAPER, DARK_PAPER, Shader.TileMode.CLAMP);
    private final DashPathEffect crease = new DashPathEffect(new float[] { .036f, .023f }, 0f);
    private int size;
    private int pointer = -1;
    private float progress;
    private boolean unfolded;
    private boolean sample;
    private ValueAnimator animation;
    private Runnable onChanged = () -> {};
    private Runnable onInvalidCut = () -> {};

    public PaperCutView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setContentDescription(getContext().getText(R.string.paper_canvas_description));
    }

    void setListeners(Runnable changed, Runnable invalid) {
        onChanged = changed;
        onInvalidCut = invalid;
    }

    void showSample() {
        sample = true;
        paper.cut(new float[] { 0f, .81f, .31f, .77f, .57f, .63f, .73f, .45f, .83f, .16f,
                .82f, 0f, 1f, 0f, 1f, 1f, 0f, 1f });
        paper.cut(new float[] { .14f, 0f, .25f, .17f, .23f, .32f, .15f, .27f, .08f, .13f, .08f, 0f });
        paper.cut(new float[] { 0f, .37f, .19f, .40f, .31f, .49f, .19f, .53f, 0f, .51f });
        paper.cut(new float[] { .28f, .36f, .49f, .35f, .61f, .18f, .49f, .18f, .35f, .25f });
        paper.cut(new float[] { .38f, .60f, .52f, .56f, .58f, .45f, .50f, .47f });
        progress = 1f;
        unfolded = true;
        invalidate();
    }

    boolean isUnfolded() {
        return unfolded;
    }

    boolean hasCuts() {
        return paper.hasCuts();
    }

    boolean canSave() {
        return unfolded && hasCuts() && !paper.opened().isEmpty();
    }

    Path exportPath() {
        return new Path(paper.opened());
    }

    ArrayList<float[]> snapshot() {
        return paper.snapshot();
    }

    void restore(ArrayList<float[]> saved, boolean open) {
        paper.restore(saved);
        unfolded = open;
        progress = open ? 1f : 0f;
        invalidate();
    }

    void undo() {
        paper.undo();
        invalidate();
        onChanged.run();
    }

    void toggleFold() {
        if (!paper.hasCuts() && !unfolded) return;
        cancelStroke();
        unfolded = !unfolded;
        if (animation != null) animation.cancel();
        animation = ValueAnimator.ofFloat(progress, unfolded ? 1f : 0f);
        animation.setDuration(390);
        animation.setInterpolator(new AccelerateDecelerateInterpolator());
        animation.addUpdateListener(step -> {
            progress = (float) step.getAnimatedValue();
            invalidate();
        });
        animation.start();
        onChanged.run();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animation != null) animation.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float padding = dp(sample ? 16 : 26);
        float outer = Math.max(0, Math.min(getWidth(), getHeight()) - 2 * padding);
        float cx = getWidth() * .5f;
        float cy = getHeight() * .5f;
        board.set(cx - outer * .5f, cy - outer * .5f, cx + outer * .5f, cy + outer * .5f);
        if (!sample) {
            paint.setColor(0x2379593f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            canvas.drawRoundRect(board, dp(8), dp(8), paint);
            paint.setStyle(Paint.Style.FILL);
        }
        float side = outer * (.76f - .26f * progress);
        if (side <= 0f) return;
        float hingeX = cx - side * .5f * (1f - progress);
        float hingeY = cy - side * .5f * (1f - progress);
        canvas.save();
        canvas.translate(hingeX, hingeY);
        canvas.scale(side, side);
        paint.setColor(PAPER_COLOR);
        if (progress >= 1f) {
            canvas.drawPath(paper.opened(), paint);
        } else {
            drawOpeningPanels(canvas);
            paint.setShader(foldedPaper);
            canvas.drawPath(paper.folded(), paint);
            paint.setShader(null);
            if (progress == 0f) drawMarks(canvas);
        }
        canvas.restore();
    }

    private void drawOpeningPanels(Canvas canvas) {
        if (progress <= 0f) return;
        paint.setColor(DARK_PAPER);
        for (int quadrant = 1; quadrant < 4; quadrant++) {
            canvas.save();
            canvas.scale((quadrant & 1) == 0 ? 1f : -progress, (quadrant & 2) == 0 ? 1f : -progress);
            canvas.drawPath(paper.folded(), paint);
            canvas.restore();
        }
    }

    private void drawMarks(Canvas canvas) {
        canvas.save();
        canvas.clipPath(paper.folded());
        paint.setColor(0x99ffdcb3);
        paint.setStrokeWidth(.012f);
        paint.setPathEffect(crease);
        canvas.drawLine(.025f, .026f, .98f, .026f, paint);
        canvas.drawLine(.026f, .025f, .026f, .98f, paint);
        paint.setPathEffect(null);
        canvas.restore();
        if (size < 4) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(.014f);
        paint.setColor(Color.WHITE);
        canvas.drawPath(trace, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (sample || unfolded || progress != 0f || board.isEmpty()) return false;
        float side = board.width() * .76f;
        float left = board.centerX() - side * .5f;
        float top = board.centerY() - side * .5f;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                float x = (event.getX() - left) / side;
                float y = (event.getY() - top) / side;
                float tolerance = dp(18) / side;
                if (x < -tolerance || y < -tolerance || x > 1f + tolerance || y > 1f + tolerance) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                pointer = event.getPointerId(0);
                size = 0;
                trace.reset();
                append(x, y, 0f);
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                int index = event.findPointerIndex(pointer);
                if (index < 0) return true;
                float step = dp(2) / side;
                for (int i = 0; i < event.getHistorySize(); i++) {
                    append((event.getHistoricalX(index, i) - left) / side,
                            (event.getHistoricalY(index, i) - top) / side, step);
                }
                append((event.getX(index) - left) / side, (event.getY(index) - top) / side, step);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP -> {
                if (pointer < 0) return true;
                append((event.getX() - left) / side, (event.getY() - top) / side, 0f);
                if (size >= 6) {
                    float[] cut = closedCut(dp(14) / side, dp(24) / side);
                    if (cut != null && paper.cut(cut)) onChanged.run();
                    else onInvalidCut.run();
                }
                cancelStroke();
                return true;
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                cancelStroke();
                return true;
            }
            default -> { return true; }
        }
    }

    private void cancelStroke() {
        pointer = -1;
        size = 0;
        trace.reset();
        invalidate();
    }

    private void append(float x, float y, float step) {
        x = Math.max(0f, Math.min(1f, x));
        y = Math.max(0f, Math.min(1f, y));
        if (size > 0 && Math.hypot(x - stroke[size - 2], y - stroke[size - 1]) <= step) return;
        if (size >= stroke.length) {
            // Preserve the newest endpoint if a very long gesture fills the buffer.
            size -= 2;
        }
        stroke[size++] = x;
        stroke[size++] = y;
        if (size == 2) trace.moveTo(x, y);
        else trace.lineTo(x, y);
    }

    @Nullable
    private float[] closedCut(float edgeTolerance, float loopTolerance) {
        float firstX = stroke[0];
        float firstY = stroke[1];
        float lastX = stroke[size - 2];
        float lastY = stroke[size - 1];
        float first = edge(firstX, firstY, edgeTolerance);
        float last = edge(lastX, lastY, edgeTolerance);
        if (first < 0f || last < 0f) {
            if (Math.hypot(firstX - lastX, firstY - lastY) > loopTolerance) return null;
            return java.util.Arrays.copyOf(stroke, size);
        }

        // Travel around the shorter perimeter arc so a corner cut drops the smaller piece.
        float[] polygon = java.util.Arrays.copyOf(stroke, size + 12);
        placeOnEdge(polygon, 0, first);
        placeOnEdge(polygon, size - 2, last);
        float clockwise = (first - last + 4f) % 4f;
        int end = size;
        if (clockwise <= 2f) {
            for (int corner = (int) Math.floor(last) + 1; corner < last + clockwise; corner++) {
                placeOnEdge(polygon, end, corner % 4);
                end += 2;
            }
        } else {
            for (int corner = (int) Math.ceil(last) - 1; corner > last - (4f - clockwise); corner--) {
                placeOnEdge(polygon, end, Math.floorMod(corner, 4));
                end += 2;
            }
        }
        return java.util.Arrays.copyOf(polygon, end);
    }

    private static float edge(float x, float y, float tolerance) {
        float distance = Math.min(Math.min(x, y), Math.min(1f - x, 1f - y));
        if (distance > tolerance) return -1f;
        if (distance == y) return x;
        if (distance == 1f - x) return 1f + y;
        if (distance == 1f - y) return 3f - x;
        return x == 0f && y == 0f ? 0f : 4f - y;
    }

    private static void placeOnEdge(float[] points, int at, float perimeter) {
        float t = perimeter % 4f;
        points[at] = t < 1f ? t : t < 2f ? 1f : t < 3f ? 3f - t : 0f;
        points[at + 1] = t < 1f ? 0f : t < 2f ? t - 1f : t < 3f ? 1f : 4f - t;
    }

    private float dp(float amount) {
        return amount * getResources().getDisplayMetrics().density;
    }
}
