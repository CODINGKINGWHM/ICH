package com.yingjian.feiyi.feature.viewer;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import java.util.function.IntConsumer;

final class GallerySelector extends LinearLayout {
    private final IntConsumer swipe;
    private final int slop;
    private final float distance;
    private float downX,downY;
    private boolean swiping;

    GallerySelector(Context context,IntConsumer swipe) {
        super(context);
        this.swipe=swipe;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        distance=40*getResources().getDisplayMetrics().density;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                start(event);
                return false;
            case MotionEvent.ACTION_MOVE:
                float dx=Math.abs(event.getX()-downX);
                swiping=dx>slop && dx>Math.abs(event.getY()-downY);
                return swiping;
            default:
                return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                start(event);
                return true;
            case MotionEvent.ACTION_MOVE:
                swiping=true;
                return true;
            case MotionEvent.ACTION_UP:
                float dx=event.getX()-downX;
                if(swiping && Math.abs(dx)>=distance && Math.abs(dx)>Math.abs(event.getY()-downY)) {
                    swipe.accept(dx<0 ? 1 : -1);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                swiping=false;
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void start(MotionEvent event) {
        downX=event.getX();
        downY=event.getY();
        swiping=false;
    }
}
