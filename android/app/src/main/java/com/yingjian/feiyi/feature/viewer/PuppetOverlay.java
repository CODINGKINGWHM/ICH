package com.yingjian.feiyi.feature.viewer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class PuppetOverlay extends View {
    static final class Marker {
        final PuppetPart part;
        final float fromX,fromY,x,y,top;

        Marker(PuppetPart part,float fromX,float fromY,float x,float y,float top) {
            this.part=part;
            this.fromX=fromX;
            this.fromY=fromY;
            this.x=x;
            this.y=y;
            this.top=top;
        }
    }

    private final Supplier<Marker[]> scene;
    private final Consumer<PuppetPart> open;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[] labels=new RectF[7];
    private final PuppetPart[] active=new PuppetPart[labels.length];
    private final DashPathEffect dash;
    private final float density, font;
    private PuppetPart pressed;

    PuppetOverlay(Context context,Supplier<Marker[]> scene,Consumer<PuppetPart> open) {
        super(context);
        this.scene=scene;
        this.open=open;
        density=getResources().getDisplayMetrics().density;
        font=11f*getResources().getDisplayMetrics().scaledDensity;
        dash=new DashPathEffect(new float[]{dp(3),dp(4)},0);
        for(int i=0;i<labels.length;i++) labels[i]=new RectF();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for(int i=0;i<active.length;i++) active[i]=null;
        Marker[] markers=scene.get();
        if(markers==null) return;
        float width=getWidth(), height=getHeight();
        canvas.save();
        canvas.clipRect(width*.049f,height*.045f,width*.951f,height*.972f);
        if(markers.length==3) {
            for(int i=1;i<markers.length;i++) {
                Marker previous=markers[i-1], next=markers[i];
                if(previous!=null && next!=null) {
                    guide(canvas,previous.x*width,previous.y*height,next.x*width,next.y*height);
                }
            }
        } else {
            for(Marker point : markers) {
                if(point!=null) guide(canvas,point.fromX*width,point.fromY*height,point.x*width,point.y*height);
            }
        }
        paint.setTextSize(font);
        paint.setTextAlign(Paint.Align.CENTER);
        float margin=width*.055f;
        for(int i=0;i<markers.length;i++) {
            Marker point=markers[i];
            if(point==null || point.x<.05f || point.x>.95f || point.top<0f || point.top>.91f) continue;
            String name=point.part.label;
            float x=point.x*width;
            float centerX=Math.max(margin,Math.min(width-margin,x));
            float halfWidth=paint.measureText(name)*.5f+dp(8);
            centerX=Math.max(margin+halfWidth,Math.min(width-margin-halfWidth,centerX));
            float y=point.top*height-dp(27);
            if(point.part==PuppetPart.ROD) {
                y=point.y*height-dp(11);
                centerX=Math.max(margin+halfWidth,centerX-halfWidth-dp(9));
            }
            y=Math.max(dp(37),y);
            RectF box=labels[i];
            box.set(centerX-halfWidth,y,centerX+halfWidth,y+dp(22));
            adjustLabel(box,i,margin,width);
            active[i]=point.part;
            paint.setColor(0xf039251d);
            canvas.drawRoundRect(box,dp(7),dp(7),paint);
            paint.setColor(0xbeefc08c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(.6f));
            canvas.drawRoundRect(box,dp(7),dp(7),paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffffdfaf);
            canvas.drawText(name,box.centerX(),box.centerY()-(paint.ascent()+paint.descent())*.5f,paint);
        }
        canvas.restore();
    }

    private void adjustLabel(RectF box,int end,float margin,float width) {
        for(int j=0;j<end;j++) {
            RectF earlier=labels[j];
            if(active[j]==null || !RectF.intersects(box,earlier)) continue;
            if(earlier.right+dp(5)+box.width()<width-margin) {
                box.offset(earlier.right+dp(5)-box.left,0f);
            } else {
                box.offset(0f,earlier.top-dp(3)-box.bottom);
            }
        }
    }

    private void guide(Canvas canvas,float x,float y,float toX,float toY) {
        float dx=toX-x, dy=toY-y;
        float length=(float)Math.hypot(dx,dy);
        if(length<dp(19)) return;
        float unitX=dx/length, unitY=dy/length;
        paint.setColor(0xcbe7b683);
        paint.setStrokeWidth(dp(.85f));
        paint.setPathEffect(dash);
        canvas.drawLine(x,y,toX-unitX*dp(10),toY-unitY*dp(10),paint);
        paint.setPathEffect(null);
        canvas.drawCircle(x,y,dp(1.5f),paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x=event.getX(), y=event.getY();
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed=at(x,y);
                return pressed!=null;
            case MotionEvent.ACTION_UP:
                PuppetPart target=pressed;
                pressed=null;
                if(target!=null && at(x,y)==target) {
                    performClick();
                    open.accept(target);
                }
                return target!=null;
            case MotionEvent.ACTION_CANCEL:
                pressed=null;
                return true;
            default:
                return pressed!=null;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private PuppetPart at(float x,float y) {
        for(int i=active.length-1;i>=0;i--) {
            if(active[i]!=null && labels[i].contains(x,y)) return active[i];
        }
        return null;
    }

    private float dp(float value) { return value*density; }
}
