package com.yingjian.feiyi.feature.craft;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.yingjian.feiyi.R;

import java.util.ArrayList;

public final class PaperCutView extends View {
    private final PaperCutDocument paper = new PaperCutDocument();
    private final PaperCutRenderer renderer = new PaperCutRenderer();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trace = new Path();
    private final Path scrap = new Path();
    private final RectF scrapBounds = new RectF();
    private final RectF board = new RectF();
    private final float[] stroke = new float[PaperCutDocument.MAX_COORDINATES - 16];
    private final DashPathEffect cutMarks = new DashPathEffect(new float[] { .020f, .018f }, 0f);
    private final DashPathEffect guideMarks = new DashPathEffect(new float[] { .026f, .017f }, 0f);
    private int size;
    private int pointer = -1;
    private float progress;
    private float scrapProgress = 1f;
    private boolean unfolded;
    private boolean sample;
    private boolean lesson;
    private int lessonFolds;
    private float foldOrigin;
    private ValueAnimator animation;
    private ValueAnimator dropAnimation;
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

    void showSample(PaperCutPattern pattern) {
        sample = true;
        pattern.cutSample(paper);
        progress = 1f;
        unfolded = true;
        invalidate();
    }

    void startLesson() {
        lesson = true;
        progress = 1f;
        invalidate();
    }

    boolean isLesson() {
        return lesson;
    }

    boolean isUnfolded() {
        return unfolded;
    }

    int lessonFolds() {
        return lessonFolds;
    }

    boolean isLessonFolding() {
        return lesson && lessonFolds < 2;
    }

    boolean canUndo() {
        return paper.hasCuts() && !isAnimating();
    }

    boolean hasCuts() {
        return paper.hasCuts();
    }

    boolean canToggleFold() {
        if (isAnimating()) return false;
        if (lesson) return isLessonFolding() || paper.cutCount() == PaperCutLesson.GUIDES.length;
        return unfolded || paper.hasCuts();
    }

    @StringRes int instruction() {
        if (isLessonFolding()) {
            return lessonFolds == 0 ? R.string.paper_lesson_fold_down : R.string.paper_lesson_fold_right;
        }
        if (lesson) {
            PaperCutLesson.Guide guide = currentGuide();
            return guide == null ? R.string.paper_lesson_reveal : guide.message;
        }
        return unfolded ? R.string.paper_open_hint : R.string.paper_folded_hint;
    }

    @StringRes int foldLabel() {
        if (isLessonFolding()) return lessonFolds == 0 ? R.string.paper_fold_down : R.string.paper_fold_right;
        return unfolded ? R.string.paper_refold : R.string.paper_unfold;
    }

    boolean canSave() {
        return unfolded && canUndo() && !paper.opened().isEmpty();
    }

    Path exportPath() {
        return new Path(paper.opened());
    }

    ArrayList<float[]> snapshot() {
        return paper.snapshot();
    }

    void restore(ArrayList<float[]> saved, boolean open, boolean lessonActive, int folds) {
        paper.restore(saved);
        lesson = lessonActive;
        lessonFolds = folds;
        unfolded = open;
        progress = lesson ? foldedTarget() : open ? 1f : 0f;
        invalidate();
    }

    void undo() {
        if (!canUndo()) return;
        clearScrap();
        paper.undo();
        invalidate();
        onChanged.run();
    }

    void toggleFold() {
        if (!canToggleFold()) return;
        if (isLessonFolding()) {
            advanceLessonFold();
            return;
        }
        cancelStroke();
        clearScrap();
        lesson = false;
        unfolded = !unfolded;
        animateTo(unfolded ? 1f : 0f, 840);
    }

    private boolean isAnimating() {
        return animation != null;
    }

    private float foldedTarget() {
        return 1f - .5f * lessonFolds;
    }

    private void advanceLessonFold() {
        pointer = -1;
        lessonFolds++;
        animateTo(foldedTarget(), 420);
    }

    private void animateTo(float target, int milliseconds) {
        animation = ValueAnimator.ofFloat(progress, target);
        animation.setDuration(milliseconds);
        animation.setInterpolator(new LinearInterpolator());
        animation.addUpdateListener(step -> {
            progress = (float) step.getAnimatedValue();
            invalidate();
        });
        animation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator ended) {
                animation = null;
                progress = target;
                invalidate();
                onChanged.run();
            }
        });
        animation.start();
        onChanged.run();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animation != null) animation.cancel();
        clearScrap();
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
        if (!sample) renderer.bench(canvas, getWidth(), getHeight());
        float side = sheetSide(progress);
        if (side <= 0f) return;
        canvas.save();
        canvas.translate(hingeX(side, progress), hingeY(side, progress));
        canvas.scale(side, side);
        renderer.sheet(canvas, paper.folded(), paper.opened(), progress, !sample, lesson && lessonFolds == 0);
        if (scrapProgress < 1f) {
            renderer.scrap(canvas, scrap, scrapBounds.centerX(), scrapBounds.centerY(), scrapProgress);
        }
        if (isLessonFolding() && !isAnimating() && pointer < 0) drawFoldGuide(canvas);
        if (progress == 0f) {
            drawCutGuide(canvas);
            drawTrace(canvas);
        }
        canvas.restore();
    }

    private void clearScrap() {
        if (dropAnimation != null) dropAnimation.cancel();
        scrapProgress = 1f;
    }

    private void dropScrap() {
        clearScrap();
        scrap.computeBounds(scrapBounds, true);
        scrapProgress = 0f;
        dropAnimation = ValueAnimator.ofFloat(0f, 1f);
        dropAnimation.setDuration(410);
        dropAnimation.addUpdateListener(step -> {
            scrapProgress = (float) step.getAnimatedValue();
            invalidate();
        });
        dropAnimation.start();
    }

    private void drawTrace(Canvas canvas) {
        if (size < 4) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(.010f);
        paint.setColor(0xfff4d6a5);
        paint.setPathEffect(cutMarks);
        canvas.drawPath(trace, paint);
        paint.setPathEffect(null);
    }

    @Nullable private PaperCutLesson.Guide currentGuide() {
        int index = paper.cutCount();
        return lesson && !isLessonFolding() && index < PaperCutLesson.GUIDES.length
                ? PaperCutLesson.GUIDES[index] : null;
    }

    private void drawCutGuide(Canvas canvas) {
        PaperCutLesson.Guide guide = currentGuide();
        if (guide == null || isAnimating()) return;
        paint.setColor(0xffffd19a);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.008f);
        paint.setPathEffect(guideMarks);
        canvas.drawPath(guide.path, paint);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(guide.startX(), guide.startY(), .021f, paint);
    }

    private void drawFoldGuide(Canvas canvas) {
        boolean down = lessonFolds == 0;
        canvas.save();
        if (!down) {
            canvas.translate(0f, .5f);
            canvas.rotate(-90f);
        }
        paint.setColor(0xcaffdbaa);
        paint.setStrokeWidth(.012f);
        paint.setPathEffect(guideMarks);
        float half = down ? .95f : .46f;
        canvas.drawLine(-half, 0f, half, 0f, paint);
        paint.setPathEffect(null);
        canvas.drawLine(0f, -.56f, 0f, .34f, paint);
        canvas.drawLine(0f, .34f, -.16f, .13f, paint);
        canvas.drawLine(0f, .34f, .16f, .13f, paint);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (sample || isAnimating() || board.isEmpty()) return false;
        if (isLessonFolding()) return handleFoldGesture(event);
        if (unfolded || progress != 0f || (lesson && currentGuide() == null)) return false;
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
                    PaperCutLesson.Guide guide = currentGuide();
                    float[] cut = closedCut(dp(14) / side, dp(24) / side);
                    if (cut != null && (guide == null || guide.follows(stroke, size)) && paper.cut(cut, scrap)) {
                        dropScrap();
                        onChanged.run();
                    } else onInvalidCut.run();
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

    private boolean handleFoldGesture(MotionEvent event) {
        boolean vertical = lessonFolds == 0;
        float target = foldedTarget();
        float side = sheetSide(target);
        float x = (event.getX() - hingeX(side, target)) / side;
        float y = (event.getY() - hingeY(side, target)) / side;
        float along = vertical ? y : x;
        float across = vertical ? x : y;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                if (along < -1.08f || along > .08f
                        || across < (vertical ? -1.08f : -.08f) || across > 1.08f) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                pointer = event.getPointerId(0);
                foldOrigin = along;
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (pointer < 0) return true;
                float travel = Math.min(.42f, Math.max(0f, (along - foldOrigin) * .6f));
                progress = target - travel;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP -> {
                if (pointer < 0) return true;
                pointer = -1;
                if (along >= -.04f && along - foldOrigin >= .30f) advanceLessonFold();
                else animateTo(target, 200);
                return true;
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pointer >= 0) {
                    pointer = -1;
                    animateTo(target, 200);
                }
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
        return 4f - y;
    }

    private static void placeOnEdge(float[] points, int at, float perimeter) {
        float t = perimeter % 4f;
        points[at] = t < 1f ? t : t < 2f ? 1f : t < 3f ? 3f - t : 0f;
        points[at + 1] = t < 1f ? 0f : t < 2f ? t - 1f : t < 3f ? 1f : 4f - t;
    }

    private float dp(float amount) {
        return amount * getResources().getDisplayMetrics().density;
    }

    private float sheetSide(float pose) {
        return board.width() * (.76f - .52f * Math.min(pose, .5f));
    }

    private float hingeX(float side, float pose) {
        return board.centerX() - side * .5f * Math.max(0f, 1f - 2f * pose);
    }

    private float hingeY(float side, float pose) {
        return board.centerY() - side * .5f * Math.min(1f, 2f * (1f - pose));
    }

}
