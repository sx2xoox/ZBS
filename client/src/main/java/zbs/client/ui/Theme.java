package zbs.client.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import zbs.core.augment.Tier;
import zbs.core.match.Side;

/** 작전 카드풍 화면의 색과 글꼴. */
final class Theme {

    static final int IRON = 0xFF262925;
    static final int IRON_LIGHT = 0xFF343831;
    static final int OLIVE = 0xFF4B5343;
    static final int ORANGE = 0xFFD97A2B;
    static final int PAPER = 0xFFE6E2D3;
    static final int MUTED = 0xFF9DA294;
    static final int PLATINUM = 0xFFC9D6DE;
    static final int BRASS = 0xFFB08D4A;

    private Theme() {
    }

    enum Face {
        UI(9), TITLE(15), NUMBER(28);

        private final int size;
        private final FontDescription font;

        Face(int size) {
            this.size = size;
            font = new FontDescription.Resource(Identifier.fromNamespaceAndPath("zbs", name().toLowerCase()));
        }

        private MutableComponent of(String text) {
            return Component.literal(text).withStyle(style -> style.withFont(font));
        }

        /** 글자 윗변을 y에 맞추려고 내릴 거리. 글꼴은 기준선이 y+7에 온다. */
        private int drop() {
            return Math.round(size * 0.72f) - 7;
        }
    }

    static int width(Face face, String text) {
        return Minecraft.getInstance().font.width(face.of(text));
    }

    static void text(GuiGraphicsExtractor g, Face face, String text, int x, int y, int color) {
        g.text(Minecraft.getInstance().font, face.of(text), x, y + face.drop(), color, false);
    }

    static void centered(GuiGraphicsExtractor g, Face face, String text, int x, int y, int color) {
        text(g, face, text, x - width(face, text) / 2, y, color);
    }

    static void right(GuiGraphicsExtractor g, Face face, String text, int x, int y, int color) {
        text(g, face, text, x - width(face, text), y, color);
    }

    /** 폭에 맞춰 줄을 바꿔 쓰고 아랫변을 돌려준다. */
    static int wrapped(GuiGraphicsExtractor g, String text, int x, int y, int width, int color) {
        List<FormattedCharSequence> lines = Minecraft.getInstance().font.split(Face.UI.of(text), width);
        for (FormattedCharSequence line : lines) {
            g.text(Minecraft.getInstance().font, line, x, y, color, false);
            y += 12;
        }
        return y;
    }

    /** 어두운 철판. 왼쪽 위에 표시 띠가 붙는다. */
    static void plate(GuiGraphicsExtractor g, int x, int y, int width, int height, int band) {
        g.fill(x, y, x + width, y + height, alpha(IRON, 0.88f));
        g.fill(x, y, x + 2, y + height, band);
    }

    static int alpha(int color, float alpha) {
        return Math.round((color >>> 24) * Math.clamp(alpha, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    static int color(Side side) {
        return side == null ? MUTED : side == Side.OLIVE ? 0xFF8FA468 : 0xFFD0733A;
    }

    static String name(Side side) {
        return side == Side.OLIVE ? "올리브팀" : "러스트팀";
    }

    static int color(Tier tier) {
        return switch (tier) {
            case SILVER -> 0xFF8E938A;
            case GOLD -> BRASS;
            case PRISM -> PLATINUM;
        };
    }

    static String name(Tier tier) {
        return switch (tier) {
            case SILVER -> "실버";
            case GOLD -> "골드";
            case PRISM -> "프리즘";
        };
    }

    static String clock(long millis) {
        long seconds = (millis + 999) / 1000;
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
