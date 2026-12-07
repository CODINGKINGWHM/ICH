package com.yingjian.feiyi.feature.viewer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import android.view.animation.AccelerateDecelerateInterpolator;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class ScanView extends GLSurfaceView {
    static final float TURN=(float)(2*Math.PI);
    static final Camera FRONT=new Camera(1.80f,.18f,5.23f,-.02f);
    static final Camera MOUTH=new Camera(1.80f,1.37f,3.53f,.64f);
    static final Camera BASE=new Camera(1.80f,-1.47f,2.77f,-.70f);
    static final Camera LACQUER_FRONT=new Camera(.22f,.78f,5.35f,-.02f);
    static final Camera LACQUER_SIDE=new Camera(.48f,.11f,5.30f,-.10f);
    static final Camera LACQUER_DETAIL=new Camera(.22f,1.13f,4.15f,.36f);
    static final Camera PUPPET_FRONT=new Camera(-.14f,.07f,4.90f,0);
    static final Camera PUPPET_SIDE=new Camera(1.26f,.09f,4.75f,0);
    static final Camera PUPPET_BACK=new Camera(3.05f,.06f,4.95f,0);
    static final Camera PUPPET_EXPLODED=new Camera(-.41f,.13f,7.05f,0);
    static final Camera PUPPET_LAYERS=new Camera(-.45f,.28f,6.20f,0);
    static final Camera PUPPET_DETAIL=new Camera(.14f,.12f,2.92f,0);
    static final Camera GUQIN_FACE=new Camera(1.06f,1.04f,5.30f,0);
    static final Camera GUQIN_HUI=new Camera(1.16f,1.30f,4.44f,.07f);
    static final Camera GUQIN_BACK=new Camera(1.08f,-1.15f,5.03f,0);

    static final class Camera {
        final float yaw,pitch,distance,center;
        Camera(float yaw,float pitch,float distance,float center) {
            this.yaw=yaw; this.pitch=pitch; this.distance=distance; this.center=center;
        }
    }

    private final ScanRenderer renderer;
    private final ScaleGestureDetector pinch;
    private final Runnable onGesture;
    private final int touchSlop;
    private ValueAnimator transition, focusTransition, puppetTransition;
    private int pointer=-1;
    private float downX,downY,lastX,lastY;
    private boolean dragging,spinning;
    private long lastFrame;
    private final Runnable orbit=new Runnable() {
        @Override public void run() {
            if(!spinning) return;
            long now=SystemClock.uptimeMillis();
            float elapsed=Math.min(now-lastFrame,50)/1000f;
            lastFrame=now;
            Camera current=renderer.camera;
            apply(new Camera((current.yaw+.36f*elapsed)%TURN,current.pitch,current.distance,current.center));
            postOnAnimation(this);
        }
    };

    ScanView(Context context,BiConsumer<Exhibit,Bitmap[]> loadReady,Consumer<Exhibit> loadFailed,Runnable onGesture) {
        super(context);
        this.onGesture=onGesture;
        touchSlop=ViewConfiguration.get(context).getScaledTouchSlop();
        renderer=new ScanRenderer(context.getAssets(),
                (exhibit,images) -> post(() -> loadReady.accept(exhibit,images)),
                exhibit -> post(() -> loadFailed.accept(exhibit)));
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8,8,8,0,16,0);
        setPreserveEGLContextOnPause(true);
        // Keep resize callbacks out of exhibit switching. The GL thread may
        // still be decoding a scan when the text and controls change height.
        int surfaceSize=Math.min(1440,getResources().getDisplayMetrics().widthPixels);
        getHolder().setFixedSize(surfaceSize,surfaceSize);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setContentDescription("青花瓷瓶扫描。单指拖动旋转，双指缩放，也可使用下方三个视角按钮。");
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                float factor=detector.getScaleFactor();
                if(Float.isFinite(factor) && factor>0) {
                    Camera current=renderer.camera;
                    apply(new Camera(current.yaw,current.pitch,clamp(current.distance/factor,2.23f,9.2f),current.center));
                }
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }

    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight) {
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        renderer.displayAspect=width/(float)Math.max(1,height);
        requestRender();
    }

    void selectExhibit(Exhibit exhibit) {
        stopTransition();
        finishPatternTransition();
        renderer.patternFocus=0f;
        renderer.inspect=false;
        switch(exhibit) {
            case PUPPET: renderer.camera=PUPPET_FRONT; break;
            case GUQIN: renderer.camera=GUQIN_FACE; break;
            case ENAMEL: renderer.camera=EnamelViewpoint.WHOLE.camera; break;
            case LACQUER: renderer.camera=LACQUER_FRONT; break;
            default: renderer.camera=FRONT;
        }
        setContentDescription(exhibit.title+"。单指拖动旋转，双指缩放。");
        queueEvent(() -> renderer.select(exhibit));
        requestRender();
    }

    void setInspection(boolean active) {
        renderer.inspect=active;
        requestRender();
    }

    void setLamp(float direction) {
        renderer.lamp=direction;
        requestRender();
    }

    PuppetOverlay.Marker[] puppetMarkers() {
        return renderer.puppetMarkers;
    }

    void onPuppetFrame(Runnable listener) {
        renderer.puppetFrame=listener;
    }

    float[] guqinHuiPoints() {
        return renderer.guqinHuiPoints;
    }

    void onGuqinFrame(Runnable listener) {
        renderer.guqinFrame=listener;
    }

    void setGuqinHuiVisible(boolean visible) {
        renderer.showGuqinHui=visible;
        requestRender();
    }

    void setEnamelRegion(int region) {
        renderer.enamelRegion=region;
        requestRender();
    }

    void showPuppet(boolean layers,boolean split,PuppetPart selected,boolean animate) {
        if(puppetTransition!=null) puppetTransition.cancel();
        renderer.puppetSelected=selected==null ? -1 : selected.ordinal();
        if(renderer.puppetLayers!=layers) renderer.puppetSplit=0f;
        renderer.puppetLayers=layers;
        float end=split ? 1f : 0f;
        if(!animate || selected!=null) {
            renderer.puppetSplit=end;
            requestRender();
            return;
        }
        puppetTransition=ValueAnimator.ofFloat(renderer.puppetSplit,end);
        puppetTransition.setDuration(520);
        puppetTransition.setInterpolator(new AccelerateDecelerateInterpolator());
        puppetTransition.addUpdateListener(value -> {
            renderer.puppetSplit=(Float)value.getAnimatedValue();
            requestRender();
        });
        puppetTransition.start();
    }

    void moveTo(Camera target) {
        stopTransition();
        Camera from=renderer.camera;
        float delta=target.yaw-from.yaw;
        delta=(float)Math.atan2(Math.sin(delta),Math.cos(delta));
        float angle=from.yaw+delta;
        transition=ValueAnimator.ofFloat(0f,1f);
        transition.setDuration(540);
        transition.setInterpolator(new AccelerateDecelerateInterpolator());
        transition.addUpdateListener(value -> {
            float p=(Float)value.getAnimatedValue();
            apply(new Camera(mix(from.yaw,angle,p),mix(from.pitch,target.pitch,p),
                    mix(from.distance,target.distance,p),mix(from.center,target.center,p)));
        });
        transition.start();
    }

    void setSpinning(boolean spin) {
        removeCallbacks(orbit);
        spinning=spin;
        if(spin) {
            lastFrame=SystemClock.uptimeMillis();
            postOnAnimation(orbit);
        }
    }

    void selectPattern(PatternRegion region) {
        renderer.patternRegion=region;
        requestRender();
    }

    void setPatternFocus(boolean focused) {
        if(focusTransition!=null) focusTransition.cancel();
        focusTransition=ValueAnimator.ofFloat(renderer.patternFocus,focused ? 1f : 0f);
        focusTransition.setDuration(420);
        focusTransition.setInterpolator(new AccelerateDecelerateInterpolator());
        focusTransition.addUpdateListener(value -> {
            renderer.patternFocus=(Float)value.getAnimatedValue();
            requestRender();
        });
        focusTransition.start();
    }

    void finishPatternTransition() {
        if(focusTransition!=null && focusTransition.isRunning()) focusTransition.end();
    }

    void stopTransition() {
        if(transition!=null) transition.cancel();
    }

    private void apply(Camera camera) {
        renderer.camera=camera;
        requestRender();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if(!isEnabled()) return false;
        pinch.onTouchEvent(event);
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stopTransition();
                onGesture.run();
                pointer=event.getPointerId(0);
                downX=lastX=event.getX();
                downY=lastY=event.getY();
                dragging=false;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                dragging=true;
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if(event.getPointerCount()==2) {
                    int remaining=event.getActionIndex()==0 ? 1 : 0;
                    pointer=event.getPointerId(remaining);
                    lastX=event.getX(remaining);
                    lastY=event.getY(remaining);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                int index=event.findPointerIndex(pointer);
                if(index>=0 && event.getPointerCount()==1 && !pinch.isInProgress()) {
                    float x=event.getX(index), y=event.getY(index);
                    if(dragging || Math.hypot(x-downX,y-downY)>touchSlop) {
                        dragging=true;
                        Camera current=renderer.camera;
                        float sensitivity=.009f/getResources().getDisplayMetrics().density;
                        float yaw=(current.yaw-(x-lastX)*sensitivity)%TURN;
                        float pitch=clamp(current.pitch+(y-lastY)*sensitivity,-1.49f,1.49f);
                        apply(new Camera(yaw,pitch,current.distance,current.center));
                        lastX=x; lastY=y;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if(!dragging) performClick();
                pointer=-1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                pointer=-1;
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private static float clamp(float n,float a,float b) { return Math.min(b,Math.max(a,n)); }
    private static float mix(float a,float b,float p) { return a+(b-a)*p; }
}
