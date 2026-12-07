package com.yingjian.feiyi.feature.viewer;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES30;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class PuppetModel {
    private static final int STRIDE=32;
    private static final int FIRST_LAYER=PuppetPart.OUTLINE.ordinal();
    private static final String BACKDROP_VERTEX=
            "#version 300 es\n"+
            "out vec2 vScreen;\n"+
            "void main(){\n"+
            "    vec2 p=vec2(gl_VertexID==1 ? 3.0 : -1.0,gl_VertexID==2 ? 3.0 : -1.0);\n"+
            "    vScreen=p*.5+.5; gl_Position=vec4(p,0.0,1.0);\n"+
            "}\n";
    private static final String BACKDROP_FRAGMENT=
            "#version 300 es\n"+
            "precision highp float;\n"+
            "in vec2 vScreen; out vec4 outColor;\n"+
            "uniform float uAspect;\n"+
            "float roundedBox(vec2 p,vec2 halfSize,float r){\n"+
            "    vec2 q=abs(p)-halfSize+vec2(r);\n"+
            "    return length(max(q,0.0))+min(max(q.x,q.y),0.0)-r;\n"+
            "}\n"+
            "void main(){\n"+
            "    vec2 p=vScreen-vec2(.50,.49); p.x*=uAspect;\n"+
            "    float edge=roundedBox(p,vec2(.454*uAspect,.466),.031);\n"+
            "    vec2 fromLight=(vScreen-vec2(.44,.59))*vec2(1.04,.92);\n"+
            "    float glow=exp(-dot(fromLight,fromLight)*5.8);\n"+
            "    vec3 fabric=mix(vec3(.235,.124,.102),vec3(.665,.404,.219),glow);\n"+
            "    float grain=fract(52.9829189*fract(dot(floor(vScreen*1200.0),vec2(.06711056,.00583715))));\n"+
            "    float threads=(fract(vScreen.x*532.0)-.5)*(fract(vScreen.y*500.0)-.5);\n"+
            "    fabric+=(grain-.5)*.025+threads*.005;\n"+
            "    float trim=1.0-smoothstep(.0004,.0023,abs(edge+.006));\n"+
            "    fabric=mix(fabric,vec3(.65,.407,.255),trim*.72);\n"+
            "    vec3 outside=vec3(.09,.071,.086);\n"+
            "    outColor=vec4(mix(fabric,outside,smoothstep(-.001,.002,edge)),1.0);\n"+
            "}\n";
    private static final String VERTEX=
            "#version 300 es\n"+
            "in vec3 aPosition; in vec3 aNormal; in vec2 aUv;\n"+
            "uniform mat4 uViewProjection; uniform vec3 uShift;\n"+
            "out mediump vec3 vNormal; out mediump vec2 vUv;\n"+
            "void main(){vNormal=aNormal; vUv=aUv; gl_Position=uViewProjection*vec4(aPosition+uShift,1.0);}\n";
    private static final String FRAGMENT=
            "#version 300 es\n"+
            "precision mediump float;\n"+
            "uniform sampler2D uPhoto; uniform int uMaterial;\n"+
            "in vec3 vNormal; in vec2 vUv; out vec4 outColor;\n"+
            "void main(){\n"+
            "    vec3 N=normalize(vNormal);\n"+
            "    float light=.62+.25*max(dot(N,normalize(vec3(-.45,.8,.45))),0.0)\n"+
            "        +.17*max(dot(N,normalize(vec3(.50,.20,-.87))),0.0);\n"+
            "    vec3 base;\n"+
            "    if(uMaterial==0){\n"+
            "        float gray=texture(uPhoto,vUv).r;\n"+
            "        base=mix(vec3(.09,.059,.044),vec3(1.0,.91,.72),gray);\n"+
            "        light=.89+.11*max(N.z,0.0);\n"+
            "    } else if(uMaterial==2){base=vec3(.79,.46,.245);}\n"+
            "      else if(uMaterial==3){base=vec3(.99,.84,.55);}\n"+
            "      else {base=mix(vec3(.96,.71,.43),vec3(.50,.31,.21),max(-N.z,0.0));}\n"+
            "    outColor=vec4(base*light,1.0);\n"+
            "}\n";

    private final Part[] parts=new Part[PuppetPart.values().length];
    private final int[] handles=new int[parts.length*2];
    private int texture,program,position,normal,uv,projection,shift,material,sampler,backdrop,backdropAspect;

    static PuppetModel load(AssetManager assets,String name) throws IOException,JSONException {
        PuppetModel model=new PuppetModel();
        try {
            model.prepare(assets,name);
            return model;
        } catch(IOException | JSONException | RuntimeException error) {
            model.release();
            throw error;
        }
    }

    private void prepare(AssetManager assets,String name) throws IOException,JSONException {
        byte[] bytes;
        try(InputStream input=assets.open(name); ByteArrayOutputStream output=new ByteArrayOutputStream()) {
            byte[] chunk=new byte[32768];
            int count;
            while((count=input.read(chunk))!=-1) output.write(chunk,0,count);
            bytes=output.toByteArray();
        }
        ByteBuffer file=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if(file.remaining()<28 || file.getInt()!=0x46546c67 || file.getInt()!=2 || file.getInt()!=bytes.length) {
            throw new IOException("Invalid puppet GLB header");
        }
        int jsonSize=file.getInt();
        if(file.getInt()!=0x4e4f534a || jsonSize<1 || jsonSize>file.remaining()-8) {
            throw new IOException("Invalid puppet GLB manifest");
        }
        byte[] json=new byte[jsonSize];
        file.get(json);
        int binSize=file.getInt();
        if(file.getInt()!=0x004e4942 || binSize!=file.remaining()) throw new IOException("Invalid puppet GLB data");
        int binStart=file.position();
        JSONObject manifest=new JSONObject(new String(json,StandardCharsets.UTF_8));
        JSONArray nodes=manifest.getJSONArray("nodes"), meshes=manifest.getJSONArray("meshes");
        JSONArray views=manifest.getJSONArray("bufferViews"), accessors=manifest.getJSONArray("accessors");
        if(nodes.length()!=parts.length) throw new IOException("Wrong number of puppet parts");

        program=ScanRenderer.link(VERTEX,FRAGMENT);
        backdrop=ScanRenderer.link(BACKDROP_VERTEX,BACKDROP_FRAGMENT);
        backdropAspect=GLES30.glGetUniformLocation(backdrop,"uAspect");
        position=GLES30.glGetAttribLocation(program,"aPosition");
        normal=GLES30.glGetAttribLocation(program,"aNormal");
        uv=GLES30.glGetAttribLocation(program,"aUv");
        projection=GLES30.glGetUniformLocation(program,"uViewProjection");
        shift=GLES30.glGetUniformLocation(program,"uShift");
        material=GLES30.glGetUniformLocation(program,"uMaterial");
        sampler=GLES30.glGetUniformLocation(program,"uPhoto");
        PuppetPart[] expected=PuppetPart.values();
        for(int i=0;i<parts.length;i++) {
            JSONObject node=nodes.getJSONObject(i);
            if(!expected[i].key.equals(node.getString("name"))) throw new IOException("Unexpected puppet part");
            JSONArray primitives=meshes.getJSONObject(node.getInt("mesh")).getJSONArray("primitives");
            Surface front=readSurface(file,accessors,views,primitives.getJSONObject(0),binStart,binSize,i*2);
            Surface back=readSurface(file,accessors,views,primitives.getJSONObject(1),binStart,binSize,i*2+1);
            JSONArray offset=node.getJSONObject("extras").getJSONArray("offset");
            parts[i]=new Part(front,back,vector(offset));
        }
        JSONObject image=manifest.getJSONArray("images").getJSONObject(0);
        JSONObject imageView=views.getJSONObject(image.getInt("bufferView"));
        int photoStart=imageView.getInt("byteOffset"), photoLength=imageView.getInt("byteLength");
        if(photoStart<0 || photoLength<1 || photoLength>binSize-photoStart) throw new IOException("Invalid puppet texture");
        Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,binStart+photoStart,photoLength);
        if(bitmap==null) throw new IOException("Cannot decode puppet photograph");
        try {
            texture=ScanRenderer.upload(bitmap);
        } finally {
            bitmap.recycle();
        }
        int error=GLES30.glGetError();
        if(error!=GLES30.GL_NO_ERROR) throw new IOException("OpenGL puppet upload error "+error);
    }

    private Surface readSurface(ByteBuffer file,JSONArray accessors,JSONArray views,JSONObject primitive,
                                int binStart,int binSize,int slot) throws JSONException,IOException {
        JSONObject accessor=accessors.getJSONObject(primitive.getJSONObject("attributes").getInt("POSITION"));
        JSONObject view=views.getJSONObject(accessor.getInt("bufferView"));
        int start=view.getInt("byteOffset"), length=view.getInt("byteLength"), count=accessor.getInt("count");
        if(view.getInt("byteStride")!=STRIDE || accessor.optInt("byteOffset")!=0 || count<3 || count%3!=0
                || count*STRIDE!=length || start<0 || length>binSize-start) throw new IOException("Invalid puppet surface");
        ByteBuffer data=ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder());
        file.position(binStart+start);
        file.limit(binStart+start+length);
        data.put(file).flip();
        file.limit(file.capacity());
        int handle=ScanRenderer.buffer(GLES30.GL_ARRAY_BUFFER,data,length);
        handles[slot]=handle;
        return new Surface(handle,count,primitive.getInt("material"),
                vector(accessor.getJSONArray("min")),vector(accessor.getJSONArray("max")));
    }

    private static float[] vector(JSONArray data) throws JSONException {
        return new float[]{(float)data.getDouble(0),(float)data.getDouble(1),(float)data.getDouble(2)};
    }

    void draw(float[] viewProjection,float aspect,float split,boolean layers,int selected) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(backdrop);
        GLES30.glUniform1f(backdropAspect,aspect);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glUseProgram(program);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,0);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture);
        GLES30.glUniform1i(sampler,0);
        GLES30.glUniformMatrix4fv(projection,1,false,viewProjection,0);
        int first=layers ? FIRST_LAYER : 0;
        int last=layers ? parts.length : FIRST_LAYER;
        boolean isolate=selected>=first && selected<last;
        if(isolate) {
            Part part=parts[selected];
            GLES30.glUniform3f(shift,-part.center[0],-part.center[1],-part.center[2]);
            draw(part.front);
            draw(part.back);
            return;
        }
        for(int i=first;i<last;i++) {
            Part part=parts[i];
            GLES30.glUniform3f(shift,part.offset[0]*split,part.offset[1]*split,part.offset[2]*split);
            draw(part.front);
            draw(part.back);
        }
    }

    PuppetOverlay.Marker[] guides(float[] matrix,float split,boolean layers,int selected) {
        if(selected>=0 || split<.04f) return null;
        int first=layers ? FIRST_LAYER : 0;
        int last=layers ? parts.length : FIRST_LAYER;
        PuppetOverlay.Marker[] markers=new PuppetOverlay.Marker[last-first];
        PuppetPart[] names=PuppetPart.values();
        for(int i=first;i<last;i++) {
            Part part=parts[i];
            float x=part.center[0], y=part.center[1], z=part.center[2];
            float dx=part.offset[0]*split, dy=part.offset[1]*split, dz=part.offset[2]*split;
            float[] origin=ScanRenderer.project(matrix,x,y,z);
            float[] center=ScanRenderer.project(matrix,x+dx,y+dy,z+dz);
            float[] upper=ScanRenderer.project(matrix,x+dx,part.top+dy,z+dz);
            if(origin!=null && center!=null && upper!=null) {
                markers[i-first]=new PuppetOverlay.Marker(names[i],origin[0],origin[1],center[0],center[1],upper[1]);
            }
        }
        return markers;
    }

    private void draw(Surface surface) {
        GLES30.glUniform1i(material,surface.material);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,surface.handle);
        GLES30.glEnableVertexAttribArray(position);
        GLES30.glEnableVertexAttribArray(normal);
        GLES30.glEnableVertexAttribArray(uv);
        GLES30.glVertexAttribPointer(position,3,GLES30.GL_FLOAT,false,STRIDE,0);
        GLES30.glVertexAttribPointer(normal,3,GLES30.GL_FLOAT,false,STRIDE,12);
        GLES30.glVertexAttribPointer(uv,2,GLES30.GL_FLOAT,false,STRIDE,24);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,surface.count);
    }

    void release() {
        GLES30.glDeleteBuffers(handles.length,handles,0);
        GLES30.glDeleteTextures(1,new int[]{texture},0);
        if(program!=0) GLES30.glDeleteProgram(program);
        if(backdrop!=0) GLES30.glDeleteProgram(backdrop);
    }

    private static final class Surface {
        final int handle,count,material;
        final float[] min,max;

        Surface(int handle,int count,int material,float[] min,float[] max) {
            this.handle=handle;
            this.count=count;
            this.material=material;
            this.min=min;
            this.max=max;
        }
    }

    private static final class Part {
        final Surface front,back;
        final float[] offset,center=new float[3];
        final float top;

        Part(Surface front,Surface back,float[] offset) {
            this.front=front;
            this.back=back;
            this.offset=offset;
            top=Math.max(front.max[1],back.max[1]);
            for(int axis=0;axis<3;axis++) {
                center[axis]=(Math.min(front.min[axis],back.min[axis])+Math.max(front.max[axis],back.max[axis]))*.5f;
            }
        }
    }
}
