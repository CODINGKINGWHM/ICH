package com.yingjian.feiyi.feature.viewer;

import android.graphics.Bitmap;

enum PatternRegion {
    COURTYARD("人物纹","庭院人物纹","瓶腹纹样",
            "乐舞人物沿庭院排开，衣褶和栏杆用深浅不同的青花线描画。",
            "沿瓶腹转一圈，可以看到庭院里的乐舞人物、栏杆和树石。",
            new ScanView.Camera(-3.11f,.09f,5.10f,-.04f),105,540,414,890),
    FLOWERS("花枝纹","瓶颈花枝纹","瓶颈纹样",
            "花枝沿瓶颈一圈展开，花瓣和叶片以不同深浅的青花绘成。",
            "转动瓶颈，可以看清花枝怎样沿曲面连续铺开。",
            new ScanView.Camera(-3.10f,.08f,5.07f,.25f),139,259,372,358),
    BORDERS("几何边饰","几何边饰","口沿、瓶肩与近足处",
            "斜线交错成带，沿口沿、瓶肩和近足处环绕，给画面分出层次。",
            "三圈边饰同时保留原色，转动瓶身可以对照它们的位置。",
            new ScanView.Camera(-2.96f,.11f,5.30f,-.03f),166,342,379,430),
    LEAF("底足叶纹","底足叶纹","瓶底纹样",
            "一片青花叶子绘在底心，外侧可见随圈足围合的双线。",
            "从下方看底心叶纹。原扫描也记录了圈足的磨痕。",
            new ScanView.Camera(2.63f,-1.47f,3.10f,-.70f),431,48,592,208);

    final String label,title,location,caption,hint;
    final ScanView.Camera camera;
    private final int left,top,right,bottom;

    PatternRegion(String label,String title,String location,String caption,String hint,ScanView.Camera camera,
                  int left,int top,int right,int bottom) {
        this.label=label;
        this.title=title;
        this.location=location;
        this.caption=caption;
        this.hint=hint;
        this.camera=camera;
        this.left=left;
        this.top=top;
        this.right=right;
        this.bottom=bottom;
    }

    Bitmap crop(Bitmap atlas) {
        // Atlas coordinates are expressed in a 1024 px reference square.
        int width=atlas.getWidth(), height=atlas.getHeight();
        int x=width*left/1024, y=height*top/1024;
        return Bitmap.createBitmap(atlas,x,y,width*right/1024-x,height*bottom/1024-y);
    }
}
