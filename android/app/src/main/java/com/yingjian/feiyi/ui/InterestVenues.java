package com.yingjian.feiyi.ui;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.List;

import static com.yingjian.feiyi.ui.InterestQuiz.Axis.*;

final class InterestVenues {
    record Venue(String id, String name, String region, String focus, String url,
                 List<InterestQuiz.Axis> axes, List<String> keywords) {
        boolean matches(String title) {
            return keywords.stream().anyMatch(title::contains);
        }
    }

    private static final List<Venue> VENUES = Arrays.asList(
            new Venue("ceramics", "景德镇中国陶瓷博物馆", "江西 · 景德镇",
                    "沿着历代陶瓷看器形、釉色和制瓷工艺的变化。",
                    "https://jdz.gov.cn/zjcd/mljdz/lylx/t932954.shtml",
                    Arrays.asList(CRAFT, ART), Arrays.asList("陶瓷", "青花", "制瓷", "陶艺")),
            new Venue("silk", "中国丝绸博物馆", "浙江 · 杭州",
                    "从织造、染色和服饰纹样认识丝绸工艺。",
                    "https://chinasilkmuseum.com/bwggk/index_3.aspx",
                    Arrays.asList(CRAFT, ART), Arrays.asList("云锦", "丝绸", "织", "染", "刺绣")),
            new Venue("opera", "苏州戏曲博物馆", "江苏 · 苏州",
                    "结合昆曲和苏州评弹的陈列，了解唱腔、身段和传统舞台。",
                    "https://www.suzhou.gov.cn/szsrmzf/bmwj/202502/69c1ccce20a84cb3a31eeb8252780966.shtml",
                    Arrays.asList(OPERA, MUSIC), Arrays.asList("昆曲", "评弹", "戏曲", "皮影")),
            new Venue("sports", "中国体育博物馆", "北京",
                    "通过体育文物与民族传统体育展览，了解传统竞技和游艺。",
                    "https://www.olympic.cn/museum/lxwm/about",
                    java.util.Collections.singletonList(GAMES), Arrays.asList("龙舟", "武术", "投壶", "空竹", "传统体育")),
            new Venue("crafts", "中国工艺美术馆（中国非物质文化遗产馆）", "北京",
                    "在同一个展馆里看工艺美术作品和代表性非遗项目。",
                    "https://gmfyg.org.cn/overview",
                    Arrays.asList(CRAFT, ART, OPERA, MUSIC, CUSTOMS, GAMES), Arrays.asList("剪纸", "年画", "民俗", "节庆"))
    );

    static List<Venue> select(int[] quiz, int[] favorites, List<String> titles) {
        int total = Arrays.stream(favorites).sum();
        return VENUES.stream().filter(venue -> weight(venue, quiz, favorites, total, titles) > 0)
                .sorted(Comparator.comparingDouble((Venue venue) -> weight(venue, quiz, favorites, total, titles)).reversed())
                .limit(3).collect(Collectors.toList());
    }

    private static double weight(Venue venue, int[] quiz, int[] favorites, int total, List<String> titles) {
        double peak = 0;
        for (InterestQuiz.Axis axis : venue.axes()) {
            int i = axis.ordinal();
            peak = Math.max(peak, quiz[i] / 3.0 + (total > 0 ? 1.5 * favorites[i] / total : 0));
        }
        if (venue.axes().size() == InterestQuiz.Axis.values().length) peak *= .6;
        return peak + 2 * titles.stream().filter(venue::matches).count();
    }

    private InterestVenues() {}
}
