package com.yingjian.feiyi.feature.craft;

import androidx.annotation.StringRes;

import com.yingjian.feiyi.R;

enum PaperCutPattern {
    FLOWER(R.string.paper_pattern_flower),
    BUTTERFLY(R.string.paper_pattern_butterfly),
    WINDOW(R.string.paper_pattern_window);

    @StringRes final int title;

    PaperCutPattern(@StringRes int title) {
        this.title = title;
    }

    void cutSample(PaperCutDocument paper) {
        switch (this) {
            case FLOWER -> PaperCutLesson.drawSample(paper);
            case BUTTERFLY -> {
                paper.cut(leaf(.12f, .24f, .76f, .58f, .55f, .17f, .55f, .70f), null);
                paper.cut(leaf(.11f, .50f, .49f, .77f, .42f, .53f, .21f, .84f), null);
                paper.cut(leaf(.46f, .10f, .72f, .22f, .73f, .08f, .56f, .27f), null);
                paper.cut(new float[] { 1f, .27f, .89f, .57f, .77f, .72f, .65f, .92f, .35f, 1f, 1f, 1f }, null);
            }
            case WINDOW -> {
                paper.cut(new float[] { .28f, .08f, .47f, .26f, .28f, .45f, .09f, .26f }, null);
                paper.cut(new float[] { .63f, .36f, .81f, .54f, .63f, .72f, .45f, .54f }, null);
                paper.cut(new float[] { .26f, .56f, .39f, .72f, .26f, .88f, .13f, .72f }, null);
                paper.cut(new float[] { 1f, .69f, .69f, 1f, 1f, 1f }, null);
            }
        }
    }

    private static float[] leaf(float ax, float ay, float bx, float by,
                                float cx, float cy, float dx, float dy) {
        int half = 20;
        float[] points = new float[half * 4];
        for (int i = 0; i < half; i++) {
            float t = i / (float) half;
            float mid = 2f * t * (1f - t);
            float start = (1f - t) * (1f - t);
            float end = t * t;
            points[i * 2] = start * ax + mid * cx + end * bx;
            points[i * 2 + 1] = start * ay + mid * cy + end * by;
            int other = (half + i) * 2;
            points[other] = start * bx + mid * dx + end * ax;
            points[other + 1] = start * by + mid * dy + end * ay;
        }
        return points;
    }
}
