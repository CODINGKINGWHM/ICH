package com.yingjian.feiyi.feature.viewer;

enum EnamelViewpoint {
    WHOLE("全器", "铜胎掐丝珐琅",
            "转动香炉，观察铜丝勾出的纹样、彩釉和三足。局部按钮会对准相应的位置。",
            new ScanView.Camera(.20f,.17f,5.55f,0f)),
    LID("炉盖", "炉盖 · 盖钮与纹饰",
            "从斜上方看盖钮和弧面，留意彩色纹样如何沿盖面展开。",
            new ScanView.Camera(.20f,.49f,3.75f,.66f)),
    BODY("炉身", "炉身 · 铜丝与色区",
            "贴近看纹样边界。细铜丝围出一个个色区，匠人再往空隙中填施珐琅釉。",
            new ScanView.Camera(.20f,.02f,3.78f,-.30f)),
    FEET("三足", "三足 · 支承形态",
            "从较低角度看三足和炉身的连接，左右拖动可以比较各足的曲线。",
            new ScanView.Camera(.20f,-.26f,3.85f,-.93f));

    final String label, title, detail;
    final ScanView.Camera camera;

    EnamelViewpoint(String label,String title,String detail,ScanView.Camera camera) {
        this.label=label;
        this.title=title;
        this.detail=detail;
        this.camera=camera;
    }
}
