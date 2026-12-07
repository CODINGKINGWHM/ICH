package com.yingjian.feiyi.feature.viewer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Consumer;

final class PuppetStageView extends View {
    private static final String[] PARTS={"body","upper","forearm","hand"};
    private static final int ACTION_RAISE=0x01000401, ACTION_LOWER=0x01000402;
    private static final int PAGE=0xff171216, LINE=0xffddad73;
    private static final int GRIP_INK=0xff43291e;
    private static final RectF PHOTO=new RectF(0,0,451,624);
    private static final ColorFilter AMBER=new ColorMatrixColorFilter(new float[]{
            .81f,0,0,0,31, 0,.58f,0,0,18, 0,0,.35f,0,13, 0,0,0,1,0
    });

    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF screen=new RectF();
    private final PuppetPose pose=new PuppetPose();
    private Bitmap[] sprites;
    private Shader frontLight, backLight;
    private float scale, originX, originY, initialX, initialY, wristX, wristY;
    private boolean backstage,showJoints,dragging,loading;
    private int pointer=-1;

    PuppetStageView(Context context) {
        super(context);
        setFocusable(true);
        setClickable(true);
        setContentDescription("武将皮影操纵杆。拖动操纵杆可以抬起或放下手臂。");
    }

    void prepare(Consumer<Boolean> ready) {
        if(sprites!=null) {
            ready.accept(true);
            return;
        }
        if(loading) return;
        loading=true;
        new Thread(() -> {
            Bitmap[] images=readSprites();
            post(() -> {
                loading=false;
                sprites=images;
                invalidate();
                ready.accept(sprites!=null);
            });
        },"PuppetSprites").start();
    }

    private Bitmap[] readSprites() {
        Bitmap[] images=new Bitmap[PARTS.length];
        try {
            for(int i=0;i<PARTS.length;i++) {
                try(InputStream input=getContext().getAssets().open("viewer/puppet/"+PARTS[i]+".png")) {
                    images[i]=BitmapFactory.decodeStream(input);
                    if(images[i]==null) throw new IOException("Invalid puppet sprite");
                }
            }
        } catch(IOException error) {
            for(Bitmap image : images) if(image!=null) image.recycle();
            return null;
        }
        return images;
    }

    void showBackstage(boolean enabled) {
        backstage=enabled;
        invalidate();
    }

    void showJoints(boolean enabled) {
        showJoints=enabled;
        invalidate();
    }

    void resetPose() {
        endDrag();
        pose.reset();
        invalidate();
    }

    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight) {
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        float margin=Math.min(dp(18),width*.055f);
        screen.set(margin,dp(5),width-margin,Math.max(dp(6),height-dp(8)));
        scale=Math.min(screen.width()/505f,screen.height()/684f);
        originX=screen.centerX()-224f*scale;
        originY=screen.centerY()-312f*scale;
        frontLight=new RadialGradient(screen.centerX(),screen.top+screen.height()*.48f,
                Math.max(1f,screen.height()*.68f),
                new int[]{0xffffdea2,0xffcf9352,0xff82502e},
                new float[]{0f,.64f,1f},Shader.TileMode.CLAMP);
        backLight=new LinearGradient(0,screen.top,0,screen.bottom,
                0xffe2d7c4,0xffaca495,Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(PAGE);
        paint.setShader(backstage ? backLight : frontLight);
        canvas.drawRoundRect(screen,dp(15),dp(15),paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(backstage ? 0xff695d59 : 0xffefbc81);
        canvas.drawRoundRect(screen,dp(15),dp(15),paint);
        paint.setStyle(Paint.Style.FILL);
        if(sprites==null || scale<=0f) return;

        canvas.save();
        canvas.translate(originX,originY);
        canvas.scale(scale,scale);
        drawControlRod(canvas);
        drawPuppet(canvas);
        if(showJoints) drawJoints(canvas);
        drawGrip(canvas);
        canvas.restore();
    }

    private void drawPuppet(Canvas canvas) {
        paint.setColor(0xffffffff);
        paint.setColorFilter(backstage ? null : AMBER);
        drawPart(canvas,0,0,0,0,0,0);
        drawPart(canvas,1,PuppetPose.SHOULDER_X,PuppetPose.SHOULDER_Y,
                PuppetPose.SHOULDER_X,PuppetPose.SHOULDER_Y,pose.upperAngle);
        drawPart(canvas,2,pose.elbowX,pose.elbowY,PuppetPose.ELBOW_X,PuppetPose.ELBOW_Y,pose.lowerAngle);
        drawPart(canvas,3,pose.wristX,pose.wristY,PuppetPose.WRIST_X,PuppetPose.WRIST_Y,pose.handAngle);
        paint.setColorFilter(null);
    }

    private void drawPart(Canvas canvas,int index,float x,float y,float restX,float restY,float angle) {
        canvas.save();
        canvas.translate(x,y);
        canvas.rotate(angle);
        canvas.translate(-restX,-restY);
        canvas.drawBitmap(sprites[index],null,PHOTO,paint);
        canvas.restore();
    }

    private void drawControlRod(Canvas canvas) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dragging ? 5f : 4f);
        paint.setColor(backstage ? 0xff594943 : 0xff603923);
        canvas.drawLine(pose.rodX,pose.rodY,pose.gripX(),pose.gripY(),paint);
        paint.setStrokeWidth(1.3f);
        paint.setColor(dragging ? 0xffffdca8 : 0xb9ecb875);
        canvas.drawLine(pose.rodX+1,pose.rodY,pose.gripX()+1,pose.gripY(),paint);
    }

    private void drawJoints(Canvas canvas) {
        paint.setColor(0xffffe2a7);
        paint.setStrokeWidth(2f);
        canvas.drawLine(PuppetPose.SHOULDER_X,PuppetPose.SHOULDER_Y,pose.elbowX,pose.elbowY,paint);
        canvas.drawLine(pose.elbowX,pose.elbowY,pose.wristX,pose.wristY,paint);
        drawJoint(canvas,PuppetPose.SHOULDER_X,PuppetPose.SHOULDER_Y);
        drawJoint(canvas,pose.elbowX,pose.elbowY);
        drawJoint(canvas,pose.wristX,pose.wristY);
    }

    private void drawJoint(Canvas canvas,float x,float y) {
        paint.setColor(GRIP_INK);
        canvas.drawCircle(x,y,8f,paint);
        paint.setColor(0xffffd18a);
        canvas.drawCircle(x,y,5f,paint);
    }

    private void drawGrip(Canvas canvas) {
        float x=pose.gripX(), y=pose.gripY();
        paint.setColor(dragging ? 0xffffdf9c : 0xffffcf88);
        canvas.drawCircle(x,y,dragging ? 21f : 18f,paint);
        paint.setColor(GRIP_INK);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f);
        canvas.drawCircle(x,y,dragging ? 21f : 18f,paint);
        paint.setStyle(Paint.Style.FILL);
        for(int i=-1;i<=1;i++) canvas.drawCircle(x+5f*i,y,1.6f,paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if(sprites==null || scale<=0f) return false;
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                float x=toArtX(event.getX()), y=toArtY(event.getY());
                float radius=Math.max(24f,dp(27)/scale);
                if(!touchesRod(x,y,radius)) return false;
                pointer=event.getPointerId(0);
                initialX=x;
                initialY=y;
                wristX=pose.wristX;
                wristY=pose.wristY;
                dragging=true;
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                int index=event.findPointerIndex(pointer);
                if(index>=0) {
                    pose.move(wristX+toArtX(event.getX(index))-initialX,
                            wristY+toArtY(event.getY(index))-initialY);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if(pointer==event.getPointerId(event.getActionIndex())) endDrag();
                return true;
            case MotionEvent.ACTION_UP:
                endDrag();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                endDrag();
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_RAISE,"抬起手臂"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_LOWER,"放下手臂"));
    }

    @Override public boolean performAccessibilityAction(int action,Bundle arguments) {
        if(action==ACTION_RAISE || action==ACTION_LOWER) {
            nudge(action==ACTION_RAISE ? -24f : 24f);
            return true;
        }
        return super.performAccessibilityAction(action,arguments);
    }

    @Override public boolean onKeyDown(int keyCode,KeyEvent event) {
        if(keyCode==KeyEvent.KEYCODE_DPAD_UP || keyCode==KeyEvent.KEYCODE_DPAD_DOWN) {
            nudge(keyCode==KeyEvent.KEYCODE_DPAD_UP ? -24f : 24f);
            return true;
        }
        return super.onKeyDown(keyCode,event);
    }

    private void nudge(float delta) {
        pose.move(pose.wristX,pose.wristY+delta);
        invalidate();
    }

    private boolean touchesRod(float x,float y,float radius) {
        float dx=pose.gripX()-pose.rodX, dy=pose.gripY()-pose.rodY;
        float along=((x-pose.rodX)*dx+(y-pose.rodY)*dy)/(dx*dx+dy*dy);
        float t=Math.max(0f,Math.min(1f,along));
        return Math.hypot(x-pose.rodX-t*dx,y-pose.rodY-t*dy)<=radius;
    }

    private void endDrag() {
        pointer=-1;
        dragging=false;
        if(getParent()!=null) getParent().requestDisallowInterceptTouchEvent(false);
        invalidate();
    }

    private float toArtX(float x) { return (x-originX)/scale; }
    private float toArtY(float y) { return (y-originY)/scale; }
    private float dp(int value) { return value*getResources().getDisplayMetrics().density; }
}
