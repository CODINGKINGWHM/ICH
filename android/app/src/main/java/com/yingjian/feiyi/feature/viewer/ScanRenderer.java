package com.yingjian.feiyi.feature.viewer;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.util.Log;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

final class ScanRenderer implements GLSurfaceView.Renderer {
    private static final String VERTEX=
            "#version 300 es\n"+
            "in vec3 aPosition;\n"+
            "in vec3 aNormal;\n"+
            "in vec2 aUv;\n"+
            "in vec4 aTangent;\n"+
            "uniform mat4 uViewProjection;\n"+
            "out mediump vec3 vPosition;\n"+
            "out mediump vec3 vNormal;\n"+
            "out mediump vec2 vUv;\n"+
            "out mediump vec4 vTangent;\n"+
            "void main(){\n"+
            "    vPosition=aPosition; vNormal=aNormal; vUv=aUv; vTangent=aTangent;\n"+
            "    gl_Position=uViewProjection*vec4(aPosition,1.0);\n"+
            "}\n";
    private static final String FRAGMENT=
            "#version 300 es\n"+
            "precision mediump float;\n"+
            "uniform sampler2D uScan;\n"+
            "uniform sampler2D uNormalMap;\n"+
            "uniform vec3 uEye;\n"+
            "uniform bool uPedestal;\n"+
            "uniform bool uLacquer;\n"+
            "uniform bool uGuqin;\n"+
            "uniform int uEnamelRegion;\n"+
            "uniform bool uInspect;\n"+
            "uniform float uLamp;\n"+
            "uniform float uPatternFocus;\n"+
            "uniform int uPatternRegion;\n"+
            "in vec3 vPosition;\n"+
            "in vec3 vNormal;\n"+
            "in vec2 vUv;\n"+
            "in vec4 vTangent;\n"+
            "out vec4 outColor;\n"+
            "float band(float low,float high,float edge){\n"+
            "    return smoothstep(low-edge,low+edge,vPosition.y)*(1.0-smoothstep(high-edge,high+edge,vPosition.y));\n"+
            "}\n"+
            "float regionMask(vec3 normal){\n"+
            "    float radius=length(vPosition.xz);\n"+
            "    if(uPatternRegion==1) return band(0.817,1.157,0.02)*smoothstep(0.25,0.282,radius);\n"+
            "    if(uPatternRegion==2) {\n"+
            "        float edges=max(band(1.165,1.233,0.012),max(band(0.751,0.822,0.014),band(-1.187,-1.117,0.012)));\n"+
            "        return edges*smoothstep(0.252,0.283,radius);\n"+
            "    }\n"+
            "    if(uPatternRegion==3) {\n"+
            "        return (1.0-smoothstep(0.127,0.167,radius))*smoothstep(0.55,0.89,-normal.y)*(1.0-smoothstep(-1.21,-1.17,vPosition.y));\n"+
            "    }\n"+
            "    return band(-1.10,0.735,0.025);\n"+
            "}\n"+
            "vec3 textureNormal(vec3 N,float strength){\n"+
            "    vec3 T=normalize(vTangent.xyz-N*dot(N,vTangent.xyz));\n"+
            "    vec3 B=cross(N,T)*vTangent.w;\n"+
            "    vec3 detail=texture(uNormalMap,vUv).rgb*2.0-1.0;\n"+
            "    return normalize(mix(N,mat3(T,B,N)*detail,strength));\n"+
            "}\n"+
            "void main(){\n"+
            "    if(uPedestal){\n"+
            "        if(uGuqin){\n"+
            "            float oval=length(vPosition.xz*vec2(.62,1.25));\n"+
            "            float rim=1.0-smoothstep(.01,.025,abs(oval-1.24));\n"+
            "            float inner=1.0-smoothstep(.01,.025,abs(oval-1.16));\n"+
            "            float falloff=exp(-oval*oval*1.55);\n"+
            "            vec3 jade=vec3(.042,.081,.077)+falloff*vec3(.15,.22,.18);\n"+
            "            outColor=vec4(jade+vec3(.64,.66,.44)*(rim*.18+inner*.075),1.0);\n"+
            "            return;\n"+
            "        }\n"+
            "        float r=length(vPosition.xz);\n"+
            "        float radius=uLacquer ? 1.52 : 1.16;\n"+
            "        float ring=1.0-smoothstep(0.005,0.017,abs(r-radius));\n"+
            "        float second=1.0-smoothstep(0.005,0.015,abs(r-radius-0.09));\n"+
            "        float glow=exp(-2.25*r*r)*(1.0-exp(-8.0*r*r)*0.65);\n"+
            "        vec3 background=uLacquer ? vec3(0.09,0.061,0.057) : vec3(0.043,0.075,0.106);\n"+
            "        vec3 accent=uLacquer ? vec3(0.43,0.26,0.16) : vec3(0.17,0.31,0.46);\n"+
            "        outColor=vec4(background+accent*(glow*0.42+ring*0.42+second*0.19),1.0);\n"+
            "    } else {\n"+
            "        vec3 base=texture(uScan,vUv).rgb;\n"+
            "        vec3 N=normalize(vNormal);\n"+
            "        vec3 E=normalize(uEye-vPosition);\n"+
            "        if(uGuqin){\n"+
            "            N=textureNormal(N,.48);\n"+
            "            vec3 key=normalize(vec3(-.48,.84,.28));\n"+
            "            vec3 fill=normalize(vec3(.50,-.71,.48));\n"+
            "            float light=.70+.22*max(dot(N,key),0.0)+.24*max(dot(N,fill),0.0);\n"+
            "            float satin=pow(max(dot(N,normalize(E+key)),0.0),48.0)*.036;\n"+
            "            float edge=pow(1.0-abs(dot(N,E)),3.0)*.047;\n"+
            "            vec3 lacquer=pow(max(base,vec3(0.0)),vec3(.81))*light;\n"+
            "            outColor=vec4(lacquer+vec3(.90,.86,.65)*(satin+edge),1.0);\n"+
            "            return;\n"+
            "        }\n"+
            "        if(uLacquer){\n"+
            "            N=textureNormal(N,1.0);\n"+
            "            vec3 forward=normalize(vec3(uEye.x,0.0,uEye.z));\n"+
            "            vec3 right=vec3(forward.z,0.0,-forward.x);\n"+
            "            float angle=uInspect ? uLamp*1.46 : -0.66;\n"+
            "            float elevation=uInspect ? 0.37 : 0.80;\n"+
            "            vec3 lamp=normalize(forward*cos(angle)+right*sin(angle)+vec3(0.0,elevation,0.0));\n"+
            "            vec3 halfVector=normalize(lamp+E);\n"+
            "            float diffuse=max(dot(N,lamp),0.0);\n"+
            "            float specular=pow(max(dot(N,halfVector),0.0),30.0)*diffuse;\n"+
            "            float rim=pow(1.0-abs(dot(N,E)),3.0)*0.025;\n"+
            "            float shade=uInspect ? 0.48+diffuse*0.72 : 0.77+diffuse*0.38;\n"+
            "            outColor=vec4(base*shade+vec3(0.98,0.71,0.49)*(rim+specular*0.095),1.0);\n"+
            "            return;\n"+
            "        }\n"+
            "        vec3 L=normalize(vec3(-0.56,0.74,0.64));\n"+
            "        float shading=0.91+0.12*max(dot(N,L),0.0)+0.035*max(dot(N,vec3(0.72,0.12,-0.68)),0.0);\n"+
            "        float rim=pow(1.0-abs(dot(N,E)),3.0)*0.025;\n"+
            "        vec3 porcelain=base*shading+vec3(0.73,0.85,1.0)*rim;\n"+
            "        float muted=dot(porcelain,vec3(0.2126,0.7152,0.0722));\n"+
            "        vec3 subdued=mix(vec3(muted),porcelain,0.22)*0.47;\n"+
            "        float emphasis=uPatternFocus>0.0 ? (1.0-regionMask(N))*uPatternFocus : 0.0;\n"+
            "        if(uEnamelRegion>0){\n"+
            "            float focus=uEnamelRegion==1 ? smoothstep(-.07,.11,vPosition.y) : uEnamelRegion==2 ? band(-.73,.09,.10) : 1.0-smoothstep(-.85,-.55,vPosition.y);\n"+
            "            emphasis=.56*(1.0-focus);\n"+
            "        }\n"+
            "        outColor=vec4(mix(porcelain,subdued,emphasis),1.0);\n"+
            "    }\n"+
            "}\n";

    private final AssetManager assets;
    private final BiConsumer<Exhibit,Bitmap[]> ready;
    private final Consumer<Exhibit> failed;
    private final float[] projection=new float[16], view=new float[16], viewProjection=new float[16];
    private final float[] eye=new float[3];
    volatile ScanView.Camera camera=ScanView.FRONT;
    volatile float patternFocus;
    volatile PatternRegion patternRegion=PatternRegion.COURTYARD;
    private Exhibit requested=Exhibit.PORCELAIN;
    volatile boolean inspect;
    volatile float lamp=-.65f;
    volatile float puppetSplit;
    volatile boolean puppetLayers;
    volatile int puppetSelected=-1;
    volatile PuppetOverlay.Marker[] puppetMarkers;
    volatile Runnable puppetFrame;
    volatile boolean showGuqinHui;
    volatile float[] guqinHuiPoints;
    volatile Runnable guqinFrame;
    volatile int enamelRegion;
    private PuppetModel puppetModel;
    private Exhibit displayed;
    private float floorHeight;
    volatile float displayAspect=1f;
    private int program,positionSlot,normalSlot,uvSlot,matrixSlot,eyeSlot,tableSlot,samplerSlot,focusSlot,regionSlot;
    private int tangentSlot,lacquerSlot,guqinSlot,enamelSlot,inspectSlot,lampSlot,normalSamplerSlot,textureLimit;
    private int colorTexture,normalTexture,meshVertices,meshIndices,floorVertices,indexCount;
    private boolean frameReported;
    private Bitmap[] patternDetails;

    ScanRenderer(AssetManager assets,BiConsumer<Exhibit,Bitmap[]> ready,Consumer<Exhibit> failed) {
        this.assets=assets;
        this.ready=ready;
        this.failed=failed;
    }

    void select(Exhibit exhibit) {
        requested=exhibit;
        if(displayed==exhibit && indexCount==0 && puppetModel==null) displayed=null;
        frameReported=false;
    }

    @Override public void onSurfaceCreated(GL10 ignored,EGLConfig config) {
        frameReported=false;
        displayed=null;
        puppetModel=null;
        program=colorTexture=normalTexture=meshVertices=meshIndices=floorVertices=indexCount=0;
        try {
            program=link(VERTEX,FRAGMENT);
            positionSlot=GLES30.glGetAttribLocation(program,"aPosition");
            normalSlot=GLES30.glGetAttribLocation(program,"aNormal");
            uvSlot=GLES30.glGetAttribLocation(program,"aUv");
            tangentSlot=GLES30.glGetAttribLocation(program,"aTangent");
            matrixSlot=GLES30.glGetUniformLocation(program,"uViewProjection");
            eyeSlot=GLES30.glGetUniformLocation(program,"uEye");
            tableSlot=GLES30.glGetUniformLocation(program,"uPedestal");
            samplerSlot=GLES30.glGetUniformLocation(program,"uScan");
            focusSlot=GLES30.glGetUniformLocation(program,"uPatternFocus");
            regionSlot=GLES30.glGetUniformLocation(program,"uPatternRegion");
            normalSamplerSlot=GLES30.glGetUniformLocation(program,"uNormalMap");
            lacquerSlot=GLES30.glGetUniformLocation(program,"uLacquer");
            guqinSlot=GLES30.glGetUniformLocation(program,"uGuqin");
            enamelSlot=GLES30.glGetUniformLocation(program,"uEnamelRegion");
            inspectSlot=GLES30.glGetUniformLocation(program,"uInspect");
            lampSlot=GLES30.glGetUniformLocation(program,"uLamp");
            GLES30.glClearColor(.043f,.075f,.106f,1f);
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);
            int[] limit=new int[1];
            GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE,limit,0);
            textureLimit=limit[0];
        } catch(Exception error) {
            program=0;
            Log.e("GalleryPreview","Unable to start OpenGL",error);
        }
    }

    private void load(Exhibit exhibit) {
        releaseScan();
        displayed=exhibit;
        frameReported=false;
        try {
            if(program==0) throw new IllegalStateException("OpenGL is unavailable");
            if(exhibit==Exhibit.PUPPET) {
                puppetModel=PuppetModel.load(assets,exhibit.asset);
                return;
            }
            int cap=exhibit==Exhibit.PORCELAIN ? 4096 : 2048;
            ScanMesh mesh=ScanMesh.load(assets,exhibit,Math.min(cap,textureLimit));
            patternDetails=mesh.patternDetails;
            floorHeight=mesh.floor;
            try {
                meshVertices=buffer(GLES30.GL_ARRAY_BUFFER,mesh.vertices,mesh.vertices.capacity()*Float.BYTES);
                meshIndices=buffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,mesh.triangles,mesh.triangles.capacity()*Integer.BYTES);
                indexCount=mesh.triangles.capacity();
                floorVertices=buffer(GLES30.GL_ARRAY_BUFFER,floor(floorHeight),6*ScanMesh.STRIDE);
                colorTexture=upload(mesh.colorTexture);
                if(mesh.normalTexture!=null) normalTexture=upload(mesh.normalTexture);
            } finally {
                mesh.colorTexture.recycle();
                if(mesh.normalTexture!=null) mesh.normalTexture.recycle();
            }
            int error=GLES30.glGetError();
            if(error!=GLES30.GL_NO_ERROR) throw new IllegalStateException("OpenGL upload error "+error);
        } catch(Exception error) {
            releaseScan();
            Log.e("GalleryPreview","Unable to load "+exhibit.name(),error);
            failed.accept(exhibit);
        }
    }

    private void releaseScan() {
        publishGuqin(null);
        if(puppetModel!=null) {
            puppetModel.release();
            puppetModel=null;
            publishPuppet(null);
        }
        GLES30.glDeleteBuffers(3,new int[]{meshVertices,meshIndices,floorVertices},0);
        GLES30.glDeleteTextures(2,new int[]{colorTexture,normalTexture},0);
        colorTexture=normalTexture=meshVertices=meshIndices=floorVertices=indexCount=0;
        patternDetails=null;
    }

    static int upload(Bitmap bitmap) {
        int[] texture=new int[1];
        GLES30.glGenTextures(1,texture,0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture[0]);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D,0,bitmap,0);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        return texture[0];
    }

    @Override public void onSurfaceChanged(GL10 ignored,int w,int h) {
        GLES30.glViewport(0,0,w,h);
    }

    @Override public void onDrawFrame(GL10 ignored) {
        Exhibit exhibit=requested;
        if(displayed!=exhibit) load(exhibit);
        boolean lacquer=exhibit==Exhibit.LACQUER;
        boolean puppet=exhibit==Exhibit.PUPPET;
        boolean guqin=exhibit==Exhibit.GUQIN;
        boolean enamel=exhibit==Exhibit.ENAMEL;
        if(puppet) GLES30.glClearColor(.09f,.071f,.086f,1f);
        else if(guqin) GLES30.glClearColor(.042f,.081f,.077f,1f);
        else if(lacquer) GLES30.glClearColor(.09f,.061f,.057f,1f);
        else GLES30.glClearColor(.043f,.075f,.106f,1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT|GLES30.GL_DEPTH_BUFFER_BIT);
        if(indexCount==0 && puppetModel==null) return;
        ScanView.Camera pose=camera;
        float aspect=Math.max(.05f,displayAspect);
        float distance=pose.distance*Math.max(1f,.55f/Math.max(.28f,aspect));
        float span=distance*(float)Math.cos(pose.pitch);
        eye[0]=span*(float)Math.sin(pose.yaw);
        eye[1]=pose.center+distance*(float)Math.sin(pose.pitch);
        eye[2]=span*(float)Math.cos(pose.yaw);
        Matrix.setLookAtM(view,0,eye[0],eye[1],eye[2],0,pose.center,0,0,1,0);
        float focus=exhibit==Exhibit.PORCELAIN ? patternFocus : 0f;
        Matrix.perspectiveM(projection,0,38f,aspect,.08f,35f);
        projection[8]=focus*.34f;
        Matrix.multiplyMM(viewProjection,0,projection,0,view,0);

        if(puppet) {
            float split=puppetSplit;
            boolean layers=puppetLayers;
            int selection=puppetSelected;
            puppetModel.draw(viewProjection,aspect,split,layers,selection);
            publishPuppet(puppetModel.guides(viewProjection,split,layers,selection));
            if(!frameReported) {
                frameReported=true;
                ready.accept(exhibit,null);
            }
            return;
        }
        GLES30.glUseProgram(program);
        GLES30.glUniformMatrix4fv(matrixSlot,1,false,viewProjection,0);
        GLES30.glUniform3fv(eyeSlot,1,eye,0);
        GLES30.glUniform1f(focusSlot,focus);
        GLES30.glUniform1i(regionSlot,patternRegion.ordinal());
        GLES30.glUniform1i(lacquerSlot,lacquer ? 1 : 0);
        GLES30.glUniform1i(guqinSlot,guqin ? 1 : 0);
        GLES30.glUniform1i(enamelSlot,enamel ? enamelRegion : 0);
        GLES30.glUniform1i(inspectSlot,inspect ? 1 : 0);
        GLES30.glUniform1f(lampSlot,lamp);
        GLES30.glUniform1i(samplerSlot,0);
        GLES30.glUniform1i(normalSamplerSlot,1);
        if(eye[1]>floorHeight+.05f && (lacquer || guqin || pose.pitch<.86f)) {
            GLES30.glDisable(GLES30.GL_CULL_FACE);
            GLES30.glUniform1i(tableSlot,1);
            bind(floorVertices);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,6);
        }
        GLES30.glUniform1i(tableSlot,0);
        if(lacquer) GLES30.glDisable(GLES30.GL_CULL_FACE);
        else GLES30.glEnable(GLES30.GL_CULL_FACE);
        if(lacquer || guqin) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,normalTexture);
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,colorTexture);
        bind(meshVertices);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,meshIndices);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES,indexCount,GLES30.GL_UNSIGNED_INT,0);
        if(guqin) publishGuqin(showGuqinHui && pose.pitch>.18f ? GuqinHui.project(viewProjection) : null);
        if(!frameReported) {
            frameReported=true;
            ready.accept(exhibit,patternDetails);
        }
    }

    private void publishPuppet(PuppetOverlay.Marker[] markers) {
        if(puppetMarkers==null && markers==null) return;
        puppetMarkers=markers;
        Runnable frame=puppetFrame;
        if(frame!=null) frame.run();
    }

    private void publishGuqin(float[] points) {
        if(guqinHuiPoints==null && points==null) return;
        guqinHuiPoints=points;
        Runnable frame=guqinFrame;
        if(frame!=null) frame.run();
    }

    static float[] project(float[] m,float x,float y,float z) {
        float w=m[3]*x+m[7]*y+m[11]*z+m[15];
        if(w<=.001f) return null;
        float px=m[0]*x+m[4]*y+m[8]*z+m[12];
        float py=m[1]*x+m[5]*y+m[9]*z+m[13];
        return new float[]{.5f+.5f*px/w,.5f-.5f*py/w};
    }

    private void bind(int handle) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,handle);
        GLES30.glEnableVertexAttribArray(positionSlot);
        GLES30.glEnableVertexAttribArray(normalSlot);
        GLES30.glEnableVertexAttribArray(uvSlot);
        GLES30.glEnableVertexAttribArray(tangentSlot);
        GLES30.glVertexAttribPointer(positionSlot,3,GLES30.GL_FLOAT,false,ScanMesh.STRIDE,0);
        GLES30.glVertexAttribPointer(normalSlot,3,GLES30.GL_FLOAT,false,ScanMesh.STRIDE,12);
        GLES30.glVertexAttribPointer(uvSlot,2,GLES30.GL_FLOAT,false,ScanMesh.STRIDE,24);
        GLES30.glVertexAttribPointer(tangentSlot,4,GLES30.GL_FLOAT,false,ScanMesh.STRIDE,32);
    }

    static int buffer(int type,Buffer data,int bytes) {
        int[] name=new int[1];
        GLES30.glGenBuffers(1,name,0);
        GLES30.glBindBuffer(type,name[0]);
        GLES30.glBufferData(type,bytes,data,GLES30.GL_STATIC_DRAW);
        return name[0];
    }

    private static FloatBuffer floor(float level) {
        FloatBuffer result=ByteBuffer.allocateDirect(6*ScanMesh.STRIDE)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int[] xz : new int[][]{{-7,-7},{7,-7},{7,7},{-7,-7},{7,7},{-7,7}}) {
            result.put(new float[]{xz[0],level,xz[1],0,1,0,0,0,1,0,0,1});
        }
        result.position(0);
        return result;
    }

    static int link(String vertex,String fragment) {
        int v=compile(GLES30.GL_VERTEX_SHADER,vertex), f=compile(GLES30.GL_FRAGMENT_SHADER,fragment);
        int handle=GLES30.glCreateProgram();
        GLES30.glAttachShader(handle,v);
        GLES30.glAttachShader(handle,f);
        GLES30.glLinkProgram(handle);
        int[] status=new int[1];
        GLES30.glGetProgramiv(handle,GLES30.GL_LINK_STATUS,status,0);
        if(status[0]==GLES30.GL_FALSE) throw new IllegalStateException(GLES30.glGetProgramInfoLog(handle));
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
        return handle;
    }

    private static int compile(int kind,String code) {
        int handle=GLES30.glCreateShader(kind);
        GLES30.glShaderSource(handle,code);
        GLES30.glCompileShader(handle);
        int[] status=new int[1];
        GLES30.glGetShaderiv(handle,GLES30.GL_COMPILE_STATUS,status,0);
        if(status[0]==GLES30.GL_FALSE) throw new IllegalStateException(GLES30.glGetShaderInfoLog(handle));
        return handle;
    }
}
