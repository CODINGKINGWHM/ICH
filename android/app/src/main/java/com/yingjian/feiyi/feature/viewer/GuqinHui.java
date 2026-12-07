package com.yingjian.feiyi.feature.viewer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

final class GuqinHui extends View {
    // Ray hits placed on the thirteen inlays in the Met scan, from the head toward the tail.
    private static final float[][] INLAYS={
            {1.00868f,.11839f,-.15156f},
            {.88048f,.07392f,-.16515f},
            {.78878f,.11595f,-.14177f},
            {.65338f,.11449f,-.13552f},
            {.40718f,.11186f,-.12477f},
            {.18424f,.07393f,-.13466f},
            {-.09396f,.07386f,-.12485f},
            {-.39457f,.07369f,-.11785f},
            {-.59177f,.07773f,-.10279f},
            {-.83293f,.07894f,-.09259f},
            {-.97467f,.07745f,-.09075f},
            {-1.07040f,.07889f,-.08387f},
            {-1.19695f,.07925f,-.07735f}
    };
    private static final int PREVIOUS=0x01000411, NEXT=0x01000412;
    private static final int JADE=0xffe7ecc0;
    private final Supplier<float[]> scene;
    private final IntConsumer onSelect;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF label=new RectF();
    private final float density,textSize;
    private int selected=-1, pressed=-1;

    GuqinHui(Context context,Supplier<float[]> scene,IntConsumer onSelect) {
        super(context);
        this.scene=scene;
        this.onSelect=onSelect;
        density=getResources().getDisplayMetrics().density;
        textSize=12*getResources().getDisplayMetrics().scaledDensity;
        setContentDescription("十三枚琴徽。可选择前一个或后一个琴徽。");
        setFocusable(true);
    }

    static float[] project(float[] projection) {
        float[] visible=new float[INLAYS.length*2];
        Arrays.fill(visible,Float.NaN);
        for(int i=0;i<INLAYS.length;i++) {
            float[] p=INLAYS[i];
            float[] point=ScanRenderer.project(projection,p[0],p[1]+.003f,p[2]);
            if(point!=null) {
                visible[2*i]=point[0];
                visible[2*i+1]=point[1];
            }
        }
        return visible;
    }

    void reset() {
        selected=pressed=-1;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float[] points=scene.get();
        if(points==null) return;
        brush.setStyle(Paint.Style.STROKE);
        for(int i=0;i<INLAYS.length;i++) {
            float x=points[i*2]*getWidth(), y=points[i*2+1]*getHeight();
            if(inside(x,y)) {
                brush.setColor(i==selected ? JADE : 0xb9e6ecc7);
                brush.setStrokeWidth(dp(i==selected ? 1.6f : 1f));
                canvas.drawCircle(x,y,dp(i==selected ? 6.4f : 3.15f),brush);
            }
        }
        brush.setStyle(Paint.Style.FILL);
        if(selected<0) return;
        float x=points[selected*2]*getWidth(), y=points[selected*2+1]*getHeight();
        if(inside(x,y)) drawLabel(canvas,x,y,selected+1);
    }

    private void drawLabel(Canvas canvas,float x,float y,int number) {
        String title="第 "+number+" 徽";
        brush.setTextSize(textSize);
        brush.setTextAlign(Paint.Align.LEFT);
        float width=brush.measureText(title)+dp(17);
        float left=x+dp(25);
        if(left+width>getWidth()-dp(10)) left=x-dp(25)-width;
        float edge=left>x ? left : left+width;
        label.set(left,y-dp(13),left+width,y+dp(13));
        brush.setColor(JADE);
        brush.setStrokeWidth(dp(.9f));
        canvas.drawLine(x+(edge>x ? 1 : -1)*dp(6.5f),y,edge,y,brush);
        brush.setColor(0xef18322c);
        canvas.drawRoundRect(label,dp(7),dp(7),brush);
        brush.setColor(JADE);
        brush.setStyle(Paint.Style.STROKE);
        canvas.drawRoundRect(label,dp(7),dp(7),brush);
        brush.setStyle(Paint.Style.FILL);
        canvas.drawText(title,left+dp(8),y-(brush.ascent()+brush.descent())*.5f,brush);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed=hit(event.getX(),event.getY());
                return pressed>=0;
            case MotionEvent.ACTION_UP:
                int chosen=pressed;
                pressed=-1;
                if(chosen>=0 && hit(event.getX(),event.getY())==chosen) {
                    performClick();
                    select(chosen);
                }
                return chosen>=0;
            case MotionEvent.ACTION_CANCEL:
                pressed=-1;
                return true;
            default:
                return pressed>=0;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(PREVIOUS,"前一个琴徽"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(NEXT,"后一个琴徽"));
    }

    @Override public boolean performAccessibilityAction(int action,Bundle extras) {
        if(action==PREVIOUS || action==NEXT) {
            int next=selected+(action==NEXT ? 1 : -1);
            select(Math.max(0,Math.min(INLAYS.length-1,next)));
            return true;
        }
        return super.performAccessibilityAction(action,extras);
    }

    private void select(int index) {
        selected=index;
        onSelect.accept(index+1);
        invalidate();
    }

    private int hit(float x,float y) {
        float[] points=scene.get();
        if(points==null) return -1;
        float nearest=dp(11)*dp(11);
        int result=-1;
        for(int i=0;i<INLAYS.length;i++) {
            float dx=x-points[2*i]*getWidth(), dy=y-points[2*i+1]*getHeight();
            float distance=dx*dx+dy*dy;
            if(distance<nearest) {
                nearest=distance;
                result=i;
            }
        }
        return result;
    }

    private boolean inside(float x,float y) {
        return x>dp(7) && x<getWidth()-dp(7) && y>dp(7) && y<getHeight()-dp(7);
    }

    private float dp(float value) { return value*density; }
}
