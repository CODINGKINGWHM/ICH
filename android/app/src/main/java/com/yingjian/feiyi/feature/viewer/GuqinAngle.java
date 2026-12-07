package com.yingjian.feiyi.feature.viewer;

enum GuqinAngle {
    FACE("琴面","琴面 · 琴弦与漆纹",
            "斜看琴面，观察弦在琴身上的排列，以及漆面留下的断纹。",ScanView.GUQIN_FACE),
    HUI("琴徽","琴徽 · 标出取音位置",
            "点亮圈查看对应的是第几徽。琴徽为沿弦取音提供参照。",ScanView.GUQIN_HUI),
    BASE("琴底","琴底 · 琴足与题刻",
            "翻到琴底，观察支撑琴身的琴足、音孔与漆面上的题刻。",ScanView.GUQIN_BACK);

    final String label,title,detail;
    final ScanView.Camera camera;

    GuqinAngle(String label,String title,String detail,ScanView.Camera camera) {
        this.label=label;
        this.title=title;
        this.detail=detail;
        this.camera=camera;
    }
}
