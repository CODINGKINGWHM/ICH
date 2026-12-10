package com.yingjian.feiyi.feature.craft;

import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import java.util.ArrayList;

/**
 * Two perpendicular folds put the whole sheet in the quadrant 0..1.
 * The top and left edges of that quadrant meet at the center of the open sheet.
 */
final class PaperCutDocument {
    static final int MAX_CUTS = 80;
    static final int MAX_COORDINATES = 1024;

    private final ArrayList<float[]> cuts = new ArrayList<>();
    private final Path folded = new Path();
    private final Path opened = new Path();

    PaperCutDocument() {
        rebuild();
    }

    Path folded() {
        return folded;
    }

    Path opened() {
        return opened;
    }

    boolean hasCuts() {
        return !cuts.isEmpty();
    }

    int cutCount() {
        return cuts.size();
    }

    boolean isFull() {
        return cuts.size() == MAX_CUTS;
    }

    boolean cut(float[] polygon, @Nullable Path scrap) {
        if (isFull()) return false;
        Path removed = polygon(polygon);
        RectF bounds = new RectF();
        removed.computeBounds(bounds, true);
        if (bounds.width() < .012f || bounds.height() < .012f) return false;
        Path overlap = new Path();
        if (!overlap.op(folded, removed, Path.Op.INTERSECT) || overlap.isEmpty()) return false;
        Path remaining = new Path();
        if (!remaining.op(folded, removed, Path.Op.DIFFERENCE)) return false;
        cuts.add(polygon);
        folded.set(remaining);
        if (scrap != null) scrap.set(overlap);
        reflect();
        return true;
    }

    void undo() {
        if (cuts.isEmpty()) return;
        cuts.remove(cuts.size() - 1);
        rebuild();
    }

    ArrayList<float[]> snapshot() {
        return new ArrayList<>(cuts);
    }

    void restore(ArrayList<float[]> saved) {
        cuts.clear();
        for (float[] polygon : saved) {
            if (cuts.size() == MAX_CUTS) break;
            cuts.add(polygon);
        }
        rebuild();
    }

    private void rebuild() {
        folded.reset();
        folded.addRect(0f, 0f, 1f, 1f, Path.Direction.CW);
        for (float[] cut : cuts) folded.op(polygon(cut), Path.Op.DIFFERENCE);
        reflect();
    }

    private void reflect() {
        opened.set(folded);
        Path copy = new Path();
        Matrix mirror = new Matrix();
        for (int quadrant = 1; quadrant < 4; quadrant++) {
            mirror.setScale((quadrant & 1) == 0 ? 1f : -1f, (quadrant & 2) == 0 ? 1f : -1f);
            folded.transform(mirror, copy);
            opened.op(copy, Path.Op.UNION);
        }
    }

    private static Path polygon(float[] points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close();
        return path;
    }
}
