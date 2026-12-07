package com.yingjian.feiyi.feature.viewer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

final class LacquerLayersView extends View {
    private static final int[] COLORS={0xff6b231d,0xffa53d2b,0xffc85840,0xffdf6f52};
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rectangle=new RectF();
    private final Path layer=new Path();
    private final Path groove=new Path();
    private float coating,cut;
    private ValueAnimator animation;

    LacquerLayersView(Context context) {
        super(context);
        setContentDescription("雕漆工艺剖面示意");
    }

    void showStep(int step,boolean animate) {
        if(animation!=null) animation.cancel();
        float nextCoat=step>=1 ? 1f : 0f, nextCut=step==2 ? 1f : 0f;
        if(!animate) {
            coating=nextCoat;
            cut=nextCut;
            invalidate();
            return;
        }
        float fromCoat=coating, fromCut=cut;
        animation=ValueAnimator.ofFloat(0f,1f);
        animation.setInterpolator(new DecelerateInterpolator());
        animation.setDuration(420);
        animation.addUpdateListener(value -> {
            float t=(Float)value.getAnimatedValue();
            coating=fromCoat+(nextCoat-fromCoat)*t;
            cut=fromCut+(nextCut-fromCut)*t;
            invalidate();
        });
        animation.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.scale(getWidth()/320f,getHeight()/80f);
        paint.setColor(0xff251b1b);
        rectangle.set(0,0,320,80);
        canvas.drawRoundRect(rectangle,10,10,paint);

        paint.setColor(0xffa37a54);
        rectangle.set(30,52,290,69);
        canvas.drawRoundRect(rectangle,4,4,paint);
        paint.setColor(0xff725034);
        paint.setStrokeWidth(1);
        for(int i=0;i<5;i++) {
            float y=55f+i*2.4f;
            canvas.drawLine(35,y,285,y,paint);
        }

        if(coating>0f) {
            float depth=40f*coating;
            float top=52f-depth;
            int clipping=canvas.save();
            groove.reset();
            groove.moveTo(30,top);
            groove.lineTo(112,top);
            groove.lineTo(139,top+depth*.68f*cut);
            groove.lineTo(154,top+depth*.53f*cut);
            groove.lineTo(167,top+depth*.74f*cut);
            groove.lineTo(208,top);
            groove.lineTo(290,top);
            groove.lineTo(290,52);
            groove.lineTo(30,52);
            groove.close();
            canvas.clipPath(groove);
            for(int i=0;i<COLORS.length;i++) {
                float bottom=52f-i*depth/COLORS.length;
                float start=bottom-depth/COLORS.length;
                paint.setColor(COLORS[i]);
                canvas.drawRect(30,start,290,bottom,paint);
                paint.setColor(0x38ffc89b);
                canvas.drawLine(30,start,290,start,paint);
            }
            canvas.restoreToCount(clipping);
            paint.setColor(0xfff39872);
            paint.setStrokeWidth(1.2f);
            paint.setStyle(Paint.Style.STROKE);
            layer.reset();
            layer.moveTo(30,top+.5f);
            layer.lineTo(112,top+.5f);
            layer.lineTo(139,top+depth*.68f*cut+.5f);
            layer.lineTo(154,top+depth*.53f*cut+.5f);
            layer.lineTo(167,top+depth*.74f*cut+.5f);
            layer.lineTo(208,top+.5f);
            layer.lineTo(290,top+.5f);
            canvas.drawPath(layer,paint);
            paint.setStyle(Paint.Style.FILL);
        }
        canvas.restore();
    }
}
