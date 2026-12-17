package com.yingjian.feiyi.ui;

import java.util.Arrays;

final class InterestQuiz {
    enum Axis {
        CRAFT, ART, OPERA, MUSIC, CUSTOMS, GAMES;

        static Axis category(String category, String artKey) {
            if ("paper".equals(artKey)) return ART;
            if (category == null) return null;
            if (category.contains("戏剧") || category.contains("戏曲") || category.contains("曲艺")
                    || category.equals("表演")) return OPERA;
            if (category.contains("技艺") || category.contains("工艺")) return CRAFT;
            if (category.contains("美术") || category.contains("造型")) return ART;
            if (category.contains("音乐")) return MUSIC;
            if (category.contains("民俗") || category.contains("节庆")) return CUSTOMS;
            if (category.contains("体育") || category.contains("游艺") || category.contains("杂技")) return GAMES;
            return null;
        }
    }

    record Option(String text, Axis axis) {}
    record Question(String text, Option... options) {}
    record Result(int[] scores, Axis primary, Axis secondary) {}

    private static final Axis[] AXES = Axis.values();
    static final Question[] QUESTIONS = {
            new Question("周末走进一座非遗综合展馆，进门就是分流口，你最先被哪边吸引？",
                    new Option("现场工坊：看匠人揉泥拉坯、选木开榫，一锤一凿把器物做出来", Axis.CRAFT),
                    new Option("年画与刺绣墙：满墙的刻版年画、剪纸窗花、皮影人物纹样", Axis.ART),
                    new Option("小戏台前：正有人勾脸开嗓，说书人一拍醒木", Axis.OPERA)),
            new Question("旅行到一座古镇，拿出半天自由活动，你更想怎么过？",
                    new Option("找家老茶馆，听一段古琴、丝竹，或当地方言山歌", Axis.MUSIC),
                    new Option("正好赶上庙会巡游、灯会或一场节庆表演，跟着人群走", Axis.CUSTOMS),
                    new Option("去广场上投壶、抖空竹，或看一场龙舟、武术表演", Axis.GAMES)),
            new Question("朋友约你报一门非遗体验课，名额只剩三个，你会挑？",
                    new Option("画一张年画、刻一版皮影，或做一幅扎染纹样", Axis.ART),
                    new Option("学几句唱腔、练一段水袖身段，或打一段快板", Axis.OPERA),
                    new Option("摸一摸古琴、竹笛，先学着听出曲牌和韵味", Axis.MUSIC)),
            new Question("你在规划两天一夜的文化小旅行，最想把行程定成？",
                    new Option("追着当地一个节令或庙会走，看祭典、逛灯会", Axis.CUSTOMS),
                    new Option("看龙舟赛、赛马或陀螺竞技，自己也想下场试试", Axis.GAMES),
                    new Option("住进手工作坊村，跟着匠人从头做一件完整器物", Axis.CRAFT)),
            new Question("逛文创市集，哪个摊位最让你挪不动脚？",
                    new Option("戏曲周边、说书摊，或看摊主来一段现场表演", Axis.OPERA),
                    new Option("乐器摊前试弹试吹，听摊主即兴来一段", Axis.MUSIC),
                    new Option("花灯、面具、节令小吃和手作节庆饰品", Axis.CUSTOMS)),
            new Question("社区要办一个非遗文化角，让你牵头选一个主题，你选？",
                    new Option("办一场投壶、毽子、棋类或武术的小比赛", Axis.GAMES),
                    new Option("摆开木工、陶艺、竹编的工作台，让大家动手做", Axis.CRAFT),
                    new Option("做剪纸、年画、泥塑的作品展和现场创作", Axis.ART))
    };

    private InterestQuiz() {}

    static Result score(int[] choices) {
        if (choices.length != QUESTIONS.length) throw new IllegalArgumentException("Incomplete quiz");
        int[] scores = new int[AXES.length];
        int[] first = new int[AXES.length];
        Arrays.fill(first, choices.length);
        for (int i = 0; i < choices.length; i++) {
            int axis = QUESTIONS[i].options()[choices[i]].axis().ordinal();
            scores[axis]++;
            first[axis] = Math.min(first[axis], i);
        }
        int primary = best(scores, first, -1);
        int secondary = best(scores, first, primary);
        return new Result(scores, AXES[primary], secondary < 0 ? null : AXES[secondary]);
    }

    private static int best(int[] scores, int[] first, int excluded) {
        int winner = -1;
        for (int axis = 0; axis < scores.length; axis++) {
            if (axis == excluded || scores[axis] == 0) continue;
            if (winner < 0 || scores[axis] > scores[winner]
                    || scores[axis] == scores[winner] && first[axis] < first[winner]) winner = axis;
        }
        return winner;
    }
}
