package com.yingjian.feiyi.feature.craft;

record PoemLine(String id, String title, String author, String period, String text) {
    static final PoemLine[] OPTIONS = {
            new PoemLine("stork-tower", "登鹳雀楼", "王之涣", "唐", "白日依山尽"),
            new PoemLine("shadow-candle", "影之刃零", "游戏文案", "当代", "灭烛见真火"),
            new PoemLine("shadow-sword", "影之刃零", "游戏文案", "当代", "望剑看神兵"),
            new PoemLine("plum", "梅花", "王安石", "北宋", "墙角数枝梅"),
            new PoemLine("red-beans", "相思", "王维", "唐", "红豆生南国"),
            new PoemLine("night", "静夜思", "李白", "唐", "床前明月光"),
            new PoemLine("deer-enclosure", "鹿柴", "王维", "唐", "空山不见人"),
            new PoemLine("river-snow", "江雪", "柳宗元", "唐", "千山鸟飞绝"),
            new PoemLine("waterfall", "望庐山瀑布·其二", "李白", "唐", "飞流直下三千尺"),
            new PoemLine("mountain-walk", "山行", "杜牧", "唐", "停车坐爱枫林晚"),
            new PoemLine("farewell", "送元二使安西", "王维", "唐", "渭城朝雨浥轻尘"),
            new PoemLine("liangzhou", "凉州词", "王之涣", "唐", "黄河远上白云间"),
            new PoemLine("bamboo-grove", "竹里馆", "王维", "唐", "独坐幽篁里"),
            new PoemLine("spring-dawn", "春晓", "孟浩然", "唐", "春眠不觉晓"),
            new PoemLine("bamboo-rock", "竹石", "郑燮", "清", "千磨万击还坚劲")
    };

    static PoemLine find(String id) {
        for (PoemLine line : OPTIONS) {
            if (line.id.equals(id)) return line;
        }
        return null;
    }
}
