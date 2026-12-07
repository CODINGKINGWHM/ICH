package com.yingjian.feiyi.feature.viewer;

enum PuppetPart {
    HEAD("head","头茬","头冠、脸谱和胡须来自馆藏正面照片。"),
    BODY("body","躯干","从正面看甲衣纹饰，转向侧面观察皮片的叠放关系。"),
    UPPER("upper","上臂","上臂从肩部起，肘关节连接前臂。"),
    FOREARM("forearm","前臂","袖口采用正面照片。可点「看纹样」进一步观察。"),
    HAND("hand","手","手腕是可转动的关节，操纵杆的移动带动影人的手。"),
    SKIRT("skirt","下裳","下裳与靴子的轮廓来自照片中的可见部分。"),
    ROD("rod","操纵杆","沿实物照片里可见的杆重建，杆的截面和连接深度为示意。"),
    OUTLINE("outline","外轮廓","按照片可见边界提取袖口外形。"),
    CARVING("carving","镂刻示意","依据照片里的明暗纹路做成示意，用于理解镂刻。"),
    SURFACE("surface","表面纹样","对应袖口的馆藏黑白实拍，用暖色光展示细节。");

    final String key,label,description;

    PuppetPart(String key,String label,String description) {
        this.key=key;
        this.label=label;
        this.description=description;
    }
}
