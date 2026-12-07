package com.yingjian.feiyi.feature.viewer;

final class PuppetPose {
    static final float SHOULDER_X=264f, SHOULDER_Y=222f;
    static final float ELBOW_X=329f, ELBOW_Y=264f;
    static final float WRIST_X=420f, WRIST_Y=269f;
    static final float ROD_X=424f, ROD_Y=299f;
    private static final float ROD_DX=-22f, ROD_DY=260f;
    private static final float UPPER=length(ELBOW_X-SHOULDER_X,ELBOW_Y-SHOULDER_Y);
    private static final float LOWER=length(WRIST_X-ELBOW_X,WRIST_Y-ELBOW_Y);
    private static final float UPPER_REST=angle(ELBOW_X-SHOULDER_X,ELBOW_Y-SHOULDER_Y);
    private static final float LOWER_REST=angle(WRIST_X-ELBOW_X,WRIST_Y-ELBOW_Y);
    float elbowX,elbowY,wristX,wristY,upperAngle,lowerAngle,handAngle,rodX,rodY;

    PuppetPose() {
        reset();
    }

    void reset() {
        move(WRIST_X,WRIST_Y);
    }

    void move(float x,float y) {
        float dx=clamp(x,SHOULDER_X+25f,SHOULDER_X+UPPER+LOWER)-SHOULDER_X;
        float dy=clamp(y,76f,327f)-SHOULDER_Y;
        float requested=length(dx,dy);
        float distance=clamp(requested,Math.abs(UPPER-LOWER)+3f,UPPER+LOWER-.5f);
        float unitX=dx/requested, unitY=dy/requested;
        float along=(UPPER*UPPER+distance*distance-LOWER*LOWER)/(2f*distance);
        float across=(float)Math.sqrt(Math.max(0f,UPPER*UPPER-along*along));
        wristX=SHOULDER_X+unitX*distance;
        wristY=SHOULDER_Y+unitY*distance;
        elbowX=SHOULDER_X+unitX*along-unitY*across;
        elbowY=SHOULDER_Y+unitY*along+unitX*across;
        upperAngle=angle(elbowX-SHOULDER_X,elbowY-SHOULDER_Y)-UPPER_REST;
        lowerAngle=angle(wristX-elbowX,wristY-elbowY)-LOWER_REST;
        handAngle=clamp(lowerAngle*.55f,-36f,36f);

        double turn=Math.toRadians(handAngle);
        float handX=ROD_X-WRIST_X, handY=ROD_Y-WRIST_Y;
        rodX=wristX+(float)(handX*Math.cos(turn)-handY*Math.sin(turn));
        rodY=wristY+(float)(handX*Math.sin(turn)+handY*Math.cos(turn));
    }

    float gripX() { return rodX+ROD_DX; }
    float gripY() { return rodY+ROD_DY; }

    private static float angle(float dx,float dy) {
        return (float)Math.toDegrees(Math.atan2(dy,dx));
    }

    private static float length(float dx,float dy) {
        return (float)Math.hypot(dx,dy);
    }

    private static float clamp(float value,float min,float max) {
        return Math.max(min,Math.min(max,value));
    }
}
