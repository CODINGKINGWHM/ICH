package com.yingjian.feiyi.feature.viewer;

enum Exhibit {
    PORCELAIN("kangxi-blue-white-vase", "青花瓷", "康熙青花人物纹瓶", "景德镇瓷 · 史密森尼国立亚洲艺术博物馆",
            "viewer/models/kangxi-blue-white-vase.glb"),
    LACQUER("qianlong-carved-lacquer-box", "雕漆", "乾隆雕漆龙纹盒", "清代宫廷雕漆 · 雅盖隆大学博物馆",
            "viewer/models/qianlong-carved-lacquer-box.glb"),
    PUPPET("shadow-figure", "皮影", "武将皮影", "19 世纪中国皮影 · 大都会艺术博物馆",
            "viewer/models/met-military-general.glb"),
    GUQIN("met-prince-lu-guqin", "古琴", "明代潞王制古琴", "1634 年 · 大都会艺术博物馆",
            "viewer/models/met-prince-lu-guqin.glb"),
    ENAMEL("fitzwilliam-cloisonne-censer", "景泰蓝", "清代掐丝珐琅香炉", "19 世纪初 · 菲茨威廉博物馆实物扫描",
            "viewer/models/fitzwilliam-cloisonne-censer.glb");

    final String assetId;
    final String label;
    final String title;
    final String credit;
    final String asset;

    Exhibit(String assetId,String label,String title,String credit,String asset) {
        this.assetId=assetId;
        this.label=label;
        this.title=title;
        this.credit=credit;
        this.asset=asset;
    }

    static Exhibit fromAssetId(String assetId) {
        for(Exhibit item : values()) {
            if(item.assetId.equals(assetId)) return item;
        }
        return PORCELAIN;
    }
}
