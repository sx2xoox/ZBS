package zbs.client.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * 늘어난 그림 위에 쓰는 글자.
 *
 * <p>글꼴 그림을 늘리거나 줄이면 획이 깨지므로, 화면 픽셀과 크기가 같은 글꼴을 골라 픽셀에 맞춰 찍는다.
 */
enum PixelText {
    CARD(10, 12, 14, 16, 18, 20, 22, 24, 28, 32, 36, 42, 48),
    HEAVY(16, 20, 23, 26, 29, 32, 36, 39, 44, 48, 52, 58, 64, 78, 90);

    /** 글꼴의 기준선은 그리는 자리에서 7만큼 아래다. */
    private static final int BASELINE = 7;
    private static final float CAP = 0.72f;

    private final int[] sizes;

    PixelText(int... sizes) {
        this.sizes = sizes;
    }

    /** 이 크기에 가장 가까운 글꼴. 조금 큰 것까지는 허용한다. */
    int fit(float pixels) {
        int best = sizes[0];
        for (int size : sizes) {
            if (size <= pixels * 1.06f) {
                best = size;
            }
        }
        return best;
    }

    private Component of(String text, int size) {
        var font = new FontDescription.Resource(
                Identifier.fromNamespaceAndPath("zbs", name().toLowerCase(java.util.Locale.ROOT) + "_" + size));
        return Component.literal(text).withStyle(style -> style.withFont(font));
    }

    int width(String text, int size) {
        return Minecraft.getInstance().font.width(of(text, size));
    }

    List<FormattedCharSequence> split(String text, int size, int width) {
        return Minecraft.getInstance().font.split(of(text, size), width);
    }

    /**
     * @param x     화면 픽셀 좌표
     * @param top   대문자 윗변의 화면 픽셀 좌표
     * @param align 0 왼쪽, 0.5 가운데
     */
    void draw(GuiGraphicsExtractor g, String text, float x, float top, int size, float align, int color) {
        draw(g, of(text, size).getVisualOrderText(), x, top, size, align, color);
    }

    void draw(GuiGraphicsExtractor g, FormattedCharSequence text, float x, float top, int size, float align,
              int color) {
        var minecraft = Minecraft.getInstance();
        float pixel = 1f / minecraft.getWindow().getGuiScale();
        var pose = g.pose();
        pose.pushMatrix();
        pose.identity();
        pose.scale(pixel, pixel);
        pose.translate(Math.round(x - minecraft.font.width(text) * align), Math.round(top + CAP * size) - BASELINE);
        g.text(minecraft.font, text, 0, 0, color, false);
        pose.popMatrix();
    }
}
