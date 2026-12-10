package com.yingjian.feiyi.feature.craft;

import android.graphics.Path;

import androidx.annotation.StringRes;

import com.yingjian.feiyi.R;

import java.util.Arrays;

final class PaperCutLesson {
    static final Guide[] GUIDES = {
            new Guide(R.string.paper_lesson_corner,
                    1f, .42f, .90f, .47f, .78f, .55f, .66f, .66f, .55f, .78f, .47f, .90f, .42f, 1f),
            new Guide(R.string.paper_lesson_petal,
                    .29f, .34f, .35f, .27f, .45f, .23f, .54f, .24f, .57f, .31f,
                    .54f, .39f, .46f, .45f, .36f, .43f, .29f, .34f),
            new Guide(R.string.paper_lesson_leaf,
                    0f, .48f, .11f, .50f, .18f, .56f, .20f, .64f, .16f, .71f, .09f, .74f, 0f, .74f)
    };

    static void drawSample(PaperCutDocument paper) {
        float[] corner = GUIDES[0].points;
        float[] removed = Arrays.copyOf(corner, corner.length + 2);
        removed[corner.length] = 1f;
        removed[corner.length + 1] = 1f;
        paper.cut(removed, null);
        paper.cut(GUIDES[1].points, null);
        paper.cut(GUIDES[2].points, null);
    }

    static final class Guide {
        @StringRes final int message;
        final Path path = new Path();
        private final float[] points;

        Guide(@StringRes int message, float... points) {
            this.message = message;
            this.points = points;
            path.moveTo(points[0], points[1]);
            for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        }

        float startX() { return points[0]; }

        float startY() { return points[1]; }

        boolean follows(float[] stroke, int count) {
            int last = points.length - 2;
            float endX = stroke[count - 2];
            float endY = stroke[count - 1];
            if (!near(stroke[0], stroke[1], 0, .13f) || !near(endX, endY, last, .13f)) return false;
            // Require both bends so a straight shortcut cannot finish a guided cut.
            for (int target = 2; target < last; target += 4) {
                boolean reached = false;
                for (int i = 2; i < count - 2; i += 2) {
                    if (near(stroke[i], stroke[i + 1], target, .086f)) {
                        reached = true;
                        break;
                    }
                }
                if (!reached) return false;
            }
            return true;
        }

        private boolean near(float x, float y, int target, float radius) {
            return Math.hypot(x - points[target], y - points[target + 1]) <= radius;
        }
    }
}
