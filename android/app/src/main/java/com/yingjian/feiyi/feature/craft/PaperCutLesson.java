package com.yingjian.feiyi.feature.craft;

import android.graphics.Path;
import android.graphics.PathMeasure;

import androidx.annotation.StringRes;

import com.yingjian.feiyi.R;

import java.util.Arrays;

final class PaperCutLesson {
    static final Guide[] GUIDES = {
            new Guide(R.string.paper_lesson_corner,
                    1f, .045f, .97f, .24f, .90f, .43f, .80f, .60f, .66f, .74f,
                    .50f, .86f, .30f, .95f, .045f, 1f),
            new Guide(R.string.paper_lesson_center,
                    .15f, 0f, .14f, .056f, .113f, .102f, .068f, .138f, 0f, .15f),
            new Guide(R.string.paper_lesson_petal,
                    .24f, .24f, .38f, .26f, .54f, .27f, .65f, .33f, .70f, .44f, .67f, .56f,
                    .57f, .66f, .46f, .70f, .34f, .64f, .28f, .53f, .26f, .39f, .24f, .24f)
    };

    static void drawSample(PaperCutDocument paper) {
        paper.cut(GUIDES[0].cornerCut(1f), null);
        paper.cut(GUIDES[1].cornerCut(0f), null);
        paper.cut(GUIDES[2].sampleCut(), null);
    }

    static final class Guide {
        @StringRes final int message;
        final Path path = new Path();
        private final float[] points;

        Guide(@StringRes int message, float... points) {
            this.message = message;
            this.points = points;
            path.moveTo(points[0], points[1]);
            for (int i = 2; i < points.length - 2; i += 2) {
                path.quadTo(points[i], points[i + 1],
                        (points[i] + points[i + 2]) * .5f, (points[i + 1] + points[i + 3]) * .5f);
            }
            path.lineTo(points[points.length - 2], points[points.length - 1]);
        }

        private float[] sampleCut() {
            PathMeasure measure = new PathMeasure(path, false);
            float length = measure.getLength();
            float[] vertices = new float[98];
            float[] position = new float[2];
            for (int i = 0; i <= 48; i++) {
                measure.getPosTan(length * i / 48f, position, null);
                vertices[i * 2] = position[0];
                vertices[i * 2 + 1] = position[1];
            }
            return vertices;
        }

        private float[] cornerCut(float corner) {
            float[] vertices = sampleCut();
            float[] removed = Arrays.copyOf(vertices, vertices.length + 2);
            removed[vertices.length] = corner;
            removed[vertices.length + 1] = corner;
            return removed;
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
