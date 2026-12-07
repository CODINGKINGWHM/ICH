package com.yingjian.feiyi.feature.viewer;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.Matrix;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;

final class ScanMesh {
    static final int STRIDE=48;
    final FloatBuffer vertices;
    final IntBuffer triangles;
    final Bitmap colorTexture;
    final Bitmap normalTexture;
    final Bitmap[] patternDetails;
    final float floor;

    private ScanMesh(FloatBuffer vertices,IntBuffer triangles,Bitmap colorTexture,Bitmap normalTexture,
                     Bitmap[] patternDetails,float floor) {
        this.vertices=vertices;
        this.triangles=triangles;
        this.colorTexture=colorTexture;
        this.normalTexture=normalTexture;
        this.patternDetails=patternDetails;
        this.floor=floor;
    }

    // The bundled scans use uncompressed triangle meshes and share one material per model.
    static ScanMesh load(AssetManager assets,Exhibit exhibit,int textureLimit) throws IOException,JSONException {
        boolean lacquer=exhibit==Exhibit.LACQUER;
        boolean guqin=exhibit==Exhibit.GUQIN;
        boolean normalMapped=lacquer || guqin;
        byte[] bytes;
        try (InputStream input=assets.open(exhibit.asset);
             ByteArrayOutputStream output=new ByteArrayOutputStream()) {
            byte[] scratch=new byte[32768];
            int count;
            while ((count=input.read(scratch))!=-1) output.write(scratch,0,count);
            bytes=output.toByteArray();
        }
        ByteBuffer source=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (source.remaining()<28 || source.getInt()!=0x46546c67 || source.getInt()!=2 || source.getInt()!=bytes.length) {
            throw new IOException("Invalid GLB header");
        }
        int jsonLength=source.getInt();
        if (source.getInt()!=0x4e4f534a || jsonLength<1 || jsonLength>source.remaining()-8) {
            throw new IOException("Invalid GLB manifest chunk");
        }
        byte[] json=new byte[jsonLength];
        source.get(json);
        int dataLength=source.getInt();
        if (source.getInt()!=0x004e4942 || dataLength!=source.remaining()) {
            throw new IOException("Invalid GLB binary chunk");
        }
        int dataStart=source.position();
        JSONObject document=new JSONObject(new String(json,StandardCharsets.UTF_8));
        JSONArray accessors=document.getJSONArray("accessors");
        JSONArray views=document.getJSONArray("bufferViews");
        float[] root=new float[16];
        Matrix.setIdentityM(root,0);
        if(lacquer || exhibit==Exhibit.ENAMEL) {
            // These scans export a shared rigid transform at the scene root.
            JSONArray matrix=document.getJSONArray("nodes").getJSONObject(0).getJSONArray("matrix");
            for(int i=0;i<root.length;i++) root[i]=(float)matrix.getDouble(i);
        }
        JSONArray meshes=document.getJSONArray("meshes");
        Primitive[] parts=new Primitive[meshes.length()];
        int vertexCount=0, indexCount=0, materialId=-1;
        float[] low={Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY};
        float[] high={Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY};
        float[] vector=new float[4], transformed=new float[4];
        for(int i=0;i<parts.length;i++) {
            JSONObject primitive=meshes.getJSONObject(i).getJSONArray("primitives").getJSONObject(0);
            Primitive part=new Primitive(primitive,accessors,views,dataStart,dataLength,normalMapped);
            parts[i]=part;
            vertexCount+=part.positions.count;
            indexCount+=part.indexes.count;
            int nextMaterial=primitive.getInt("material");
            if(materialId!=-1 && nextMaterial!=materialId) throw new IOException("Unexpected scan material");
            materialId=nextMaterial;
            for(int j=0;j<part.positions.count;j++) {
                transform(source,part.positions.at(j),root,1f,vector,transformed);
                for(int axis=0;axis<3;axis++) {
                    low[axis]=Math.min(low[axis],transformed[axis]);
                    high[axis]=Math.max(high[axis],transformed[axis]);
                }
            }
        }
        float height=high[1]-low[1];
        float extent=normalMapped ? Math.max(height,Math.max(high[0]-low[0],high[2]-low[2])) : height;
        if(!(extent>0) || !Float.isFinite(extent)) throw new IOException("Invalid scan dimensions");
        float scale=(guqin ? 3.18f : 2.54f)/extent;
        float cx=(low[0]+high[0])*.5f, cy=(low[1]+high[1])*.5f, cz=(low[2]+high[2])*.5f;
        FloatBuffer vertices=ByteBuffer.allocateDirect(vertexCount*STRIDE)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        IntBuffer triangles=ByteBuffer.allocateDirect(indexCount*Integer.BYTES)
                .order(ByteOrder.nativeOrder()).asIntBuffer();
        int baseVertex=0;
        for(Primitive part : parts) {
            for(int i=0;i<part.positions.count;i++) {
                transform(source,part.positions.at(i),root,1f,vector,transformed);
                vertices.put((transformed[0]-cx)*scale).put((transformed[1]-cy)*scale).put((transformed[2]-cz)*scale);
                transform(source,part.normals.at(i),root,0f,vector,transformed);
                vertices.put(transformed,0,3);
                int uv=part.uv.at(i);
                vertices.put(source.getFloat(uv)).put(source.getFloat(uv+4));
                if(part.tangents!=null) {
                    int tangent=part.tangents.at(i);
                    transform(source,tangent,root,0f,vector,transformed);
                    vertices.put(transformed,0,3).put(source.getFloat(tangent+12));
                } else {
                    vertices.put(1f).put(0f).put(0f).put(1f);
                }
            }
            for(int i=0;i<part.indexes.count;i++) {
                int index=source.getInt(part.indexes.at(i));
                if(index<0 || index>=part.positions.count) throw new IOException("Triangle index out of bounds");
                triangles.put(baseVertex+index);
            }
            baseVertex+=part.positions.count;
        }
        vertices.flip();
        triangles.flip();

        JSONObject material=document.getJSONArray("materials").getJSONObject(materialId);
        int textureId=material.getJSONObject("pbrMetallicRoughness").getJSONObject("baseColorTexture").getInt("index");
        Bitmap color=readTexture(bytes,document,views,dataStart,dataLength,textureId,textureLimit);
        try {
            Bitmap normal=normalMapped ? readTexture(bytes,document,views,dataStart,dataLength,
                    material.getJSONObject("normalTexture").getInt("index"),textureLimit) : null;
            PatternRegion[] regions=PatternRegion.values();
            Bitmap[] details=new Bitmap[exhibit==Exhibit.PORCELAIN ? regions.length : 0];
            if(exhibit==Exhibit.PORCELAIN) {
                for(PatternRegion region : regions) details[region.ordinal()]=region.crop(color);
            }
            return new ScanMesh(vertices,triangles,color,normal,details,-height*scale*.5f-.014f);
        } catch(IOException | JSONException | RuntimeException error) {
            color.recycle();
            throw error;
        }
    }

    private static Bitmap readTexture(byte[] bytes,JSONObject document,JSONArray views,int dataStart,
                                      int dataLength,int textureId,int textureLimit) throws JSONException,IOException {
        int imageId=document.getJSONArray("textures").getJSONObject(textureId).getInt("source");
        JSONObject image=document.getJSONArray("images").getJSONObject(imageId);
        JSONObject imageView=views.getJSONObject(image.getInt("bufferView"));
        int photoOffset=imageView.optInt("byteOffset"), photoLength=imageView.getInt("byteLength");
        if (photoOffset<0 || photoLength<1 || photoLength>dataLength-photoOffset) {
            throw new IOException("Invalid color texture bounds");
        }
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,dataStart+photoOffset,photoLength,options);
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while (Math.max(options.outWidth,options.outHeight)/options.inSampleSize>textureLimit) {
            options.inSampleSize*=2;
        }
        Bitmap color=BitmapFactory.decodeByteArray(bytes,dataStart+photoOffset,photoLength,options);
        if (color==null) throw new IOException("Cannot decode the scan texture");
        return color;
    }

    private static void transform(ByteBuffer source,int offset,float[] root,float w,float[] vector,float[] out) {
        vector[0]=source.getFloat(offset);
        vector[1]=source.getFloat(offset+4);
        vector[2]=source.getFloat(offset+8);
        vector[3]=w;
        Matrix.multiplyMV(out,0,root,0,vector,0);
    }

    private static final class Primitive {
        final Stream positions,normals,uv,tangents,indexes;

        Primitive(JSONObject primitive,JSONArray accessors,JSONArray views,int start,int length,boolean normalMapped)
                throws JSONException,IOException {
            JSONObject attributes=primitive.getJSONObject("attributes");
            positions=new Stream(accessors.getJSONObject(attributes.getInt("POSITION")),views,start,length,12,5126);
            normals=new Stream(accessors.getJSONObject(attributes.getInt("NORMAL")),views,start,length,12,5126);
            uv=new Stream(accessors.getJSONObject(attributes.getInt("TEXCOORD_0")),views,start,length,8,5126);
            tangents=normalMapped
                    ? new Stream(accessors.getJSONObject(attributes.getInt("TANGENT")),views,start,length,16,5126) : null;
            indexes=new Stream(accessors.getJSONObject(primitive.getInt("indices")),views,start,length,4,5125);
            if(primitive.optInt("mode",4)!=4 || positions.count!=normals.count || positions.count!=uv.count
                    || (tangents!=null && tangents.count!=positions.count) || indexes.count%3!=0) {
                throw new IOException("Unexpected indexed triangle mesh");
            }
        }
    }

    private static final class Stream {
        final int start,stride,count;

        Stream(JSONObject accessor,JSONArray views,int base,int available,int elementSize,int componentType)
                throws JSONException,IOException {
            JSONObject view=views.getJSONObject(accessor.getInt("bufferView"));
            int relative=view.optInt("byteOffset"), offset=accessor.optInt("byteOffset");
            int length=view.getInt("byteLength");
            count=accessor.getInt("count");
            stride=view.optInt("byteStride",elementSize);
            if (accessor.getInt("componentType")!=componentType || relative<0 || offset<0 || length<0
                    || length>available-relative || stride<elementSize || count<1
                    || offset+(long)(count-1)*stride+elementSize>length) throw new IOException("Invalid mesh stream");
            start=base+relative+offset;
        }

        int at(int index) { return start+index*stride; }
    }
}
