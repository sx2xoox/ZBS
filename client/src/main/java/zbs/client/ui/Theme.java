package zbs.client.ui;

import zbs.core.augment.Tier;
import zbs.core.match.Side;

/** 증강 카드 시안에서 가져온 색. 모든 화면이 함께 쓴다. */
final class Theme {

    static final int YELLOW = 0xFFE7B62B;
    static final int INK = 0xFF1E1C21;
    static final int RED = 0xFFE34635;
    static final int WHITE = 0xFFEDEDEF;
    static final int SILVER = 0xFFCFD4D7;
    static final int STEEL = 0xFF969EA9;
    static final int SLATE = 0xFF33383C;

    // 전투 화면
    static final int PAPER = 0xFFF4F4F0;
    static final int SIGNAL = 0xFFF6C426;
    static final int VERMILION = 0xFFE43828;
    static final int CHARCOAL = 0xBF121417;
    /** 비어 있는 칸. */
    static final int HOLLOW = 0x38F4F4F0;

    private Theme() {
    }

    static int alpha(int color, float alpha) {
        return Math.round((color >>> 24) * Math.clamp(alpha, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    static int blend(int from, int to, float t) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            mixed |= Math.round(a + ((to >>> shift & 0xFF) - a) * Math.clamp(t, 0, 1)) << shift;
        }
        return mixed;
    }

    static int color(Side side) {
        return side == null ? STEEL : side == Side.OLIVE ? 0xFFA9BF78 : 0xFFE58346;
    }

    static String name(Side side) {
        return side == Side.OLIVE ? "올리브팀" : "러스트팀";
    }

    static int color(Tier tier) {
        return switch (tier) {
            case SILVER -> SILVER;
            case GOLD -> YELLOW;
            case PRISM -> RED;
        };
    }

    static String clock(long millis) {
        long seconds = (millis + 999) / 1000;
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
