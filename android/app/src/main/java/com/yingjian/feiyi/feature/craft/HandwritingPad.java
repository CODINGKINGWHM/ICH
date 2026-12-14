package com.yingjian.feiyi.feature.craft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.yingjian.feiyi.R;

import java.util.ArrayList;

final class HandwritingPad extends View {
    private static final float PAD = 256f;
    private static final float INSET = 12f;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Path> strokes = new ArrayList<>();
    private Path writing;
    private Runnable changed = () -> {};

    HandwritingPad(Context context) {
        super(context);
        setContentDescription(context.getString(R.string.type_handwriting));
        pen.setStrokeWidth(8f);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setColor(0xff382519);
    }

    void onChange(Runnable listener) { changed = listener; }
    boolean hasStrokes() { return !strokes.isEmpty(); }

    void undo() {
        if (hasStrokes()) strokes.remove(strokes.size() - 1);
        changed.run();
        invalidate();
    }

    private float scale() { return Math.min(getWidth(), getHeight()) / PAD; }
    private float left() { return (getWidth() - PAD * scale()) / 2f; }
    private float top() { return (getHeight() - PAD * scale()) / 2f; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate(left(), top());
        canvas.scale(scale(), scale());
        canvas.clipRect(0, 0, PAD, PAD);
        canvas.drawColor(0xfffbf1e1);
        Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
        guide.setColor(0xffdecdb7);
        canvas.drawLine(PAD / 2, 0, PAD / 2, PAD, guide);
        canvas.drawLine(0, PAD / 2, PAD, PAD / 2, guide);
        for (Path stroke : strokes) canvas.drawPath(stroke, pen);
        if (writing != null) canvas.drawPath(writing, pen);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (scale() <= 0) return false;
        float x = Math.max(0, Math.min(PAD, (event.getX() - left()) / scale()));
        float y = Math.max(0, Math.min(PAD, (event.getY() - top()) / scale()));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                writing = new Path();
                writing.moveTo(x, y);
                writing.lineTo(x + .01f, y);
            }
            case MotionEvent.ACTION_MOVE -> {
                if (writing != null) writing.lineTo(x, y);
            }
            case MotionEvent.ACTION_UP -> {
                if (writing != null) {
                    writing.lineTo(x, y);
                    strokes.add(writing);
                    writing = null;
                    changed.run();
                    performClick();
                }
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> writing = null;
            default -> { }
        }
        invalidate();
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    Bitmap glyph() {
        Path character = new Path();
        for (Path stroke : strokes) character.addPath(stroke);
        RectF bounds = new RectF();
        character.computeBounds(bounds, true);
        bounds.inset(-pen.getStrokeWidth() / 2, -pen.getStrokeWidth() / 2);
        float extent = Math.max(bounds.width(), bounds.height());
        // Fit the complete mark without amplifying a tiny dot into a full block.
        float factor = (PAD - 2 * INSET) / Math.max(64f, extent);
        Bitmap image = Bitmap.createBitmap((int) PAD, (int) PAD, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.translate(PAD / 2, PAD / 2);
        canvas.scale(factor, factor);
        canvas.translate(-bounds.centerX(), -bounds.centerY());
        canvas.drawPath(character, pen);
        return image;
    }
}
