package zbs.client.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * 시안의 좌표로 그리는 종이. 창 크기에 맞춰 통째로 늘어나고 GUI 크기 설정에는 영향받지 않는다.
 *
 * <p>세로는 언제나 756칸이다. 원점은 화면의 한 점에 붙인다.
 */
final class Sheet {

    static final int HEIGHT = 756;
    /** 화면에 꼭 들어가야 하는 폭. 창이 이보다 좁으면 줄인다. */
    private static final int WIDTH = 1080;

    private final GuiGraphicsExtractor g;
    private final float originX;
    private final float originY;
    private final float scale;
    private final float pixels;

    private Sheet(GuiGraphicsExtractor g, float originX, float originY) {
        this.g = g;
        this.originX = originX;
        this.originY = originY;
        scale = Math.min((float) g.guiHeight() / HEIGHT, (float) g.guiWidth() / WIDTH);
        pixels = Minecraft.getInstance().getWindow().getGuiScale();
    }

    private Sheet(GuiGraphicsExtractor g) {
        this.g = g;
        originX = 0;
        originY = 0;
        scale = 1;
        pixels = 1;
    }

    /** 원점을 화면의 이 비율 자리에 둔다. (0, 0)은 왼쪽 위, (1, 1)은 오른쪽 아래. */
    static Sheet at(GuiGraphicsExtractor g, float x, float y) {
        return new Sheet(g, g.guiWidth() * x, g.guiHeight() * y);
    }

    /** 가로는 화면 가운데, 세로는 시안의 윗변이 원점이다. */
    static Sheet page(GuiGraphicsExtractor g) {
        Sheet middle = at(g, 0.5f, 0.5f);
        return new Sheet(g, middle.originX, middle.originY - HEIGHT / 2f * middle.scale);
    }

    GuiGraphicsExtractor graphics() {
        return g;
    }

    float scale() {
        return scale;
    }

    int guiX(float x) {
        return Math.round(originX + x * scale);
    }

    int guiY(float y) {
        return Math.round(originY + y * scale);
    }

    int guiSize(float size) {
        return Math.round(size * scale);
    }

    void push(float x, float y) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(originX + x * scale, originY + y * scale);
        pose.scale(scale, scale);
    }

    void pop() {
        g.pose().popMatrix();
    }

    /** push한 자리를 원점으로 삼아 그 배율 그대로 그리는 종이. */
    Sheet here() {
        return new Sheet(g);
    }

    void fill(float x, float y, int w, int h, int color) {
        push(x, y);
        g.fill(0, 0, w, h, color);
        pop();
    }

    void image(String name, float x, float y, int w, int h, int color) {
        image(name, x, y, w, h, false, false, color);
    }

    void image(String name, float x, float y, int w, int h, boolean mirror, boolean flip, int color) {
        push(x, y);
        g.blit(GuiPipeline.TEXTURED, texture(name),
                0, 0, mirror ? w : 0, flip ? h : 0, w, h, mirror ? -w : w, flip ? -h : h, w, h, color);
        pop();
    }

    /** 그림의 한 조각만 그린다. from과 to는 가로 또는 세로로 자를 비율이다. */
    void slice(String name, float x, float y, int w, int h, float from, float to, boolean upright, boolean mirror,
               int color) {
        // 큰 좌표로 그려 자르는 자리를 매끈하게 한다.
        int fine = 16;
        int a = Math.round((upright ? h : w) * fine * from);
        int b = Math.round((upright ? h : w) * fine * to);
        if (b <= a) {
            return;
        }
        int left = upright ? 0 : a;
        int top = upright ? a : 0;
        int wide = upright ? w * fine : b - a;
        int tall = upright ? b - a : h * fine;
        push(x, y);
        g.pose().scale(1f / fine, 1f / fine);
        g.blit(GuiPipeline.TEXTURED, texture(name), left, top, mirror ? w * fine - left : left, top, wide, tall,
                mirror ? -wide : wide, tall, w * fine, h * fine, color);
        pop();
    }

    /** 가운데를 (x, y)에 두고 돌리고 늘려 그린다. */
    void spin(String name, float x, float y, int w, int h, float degrees, float size, int color) {
        push(x, y);
        g.pose().rotate((float) Math.toRadians(degrees));
        g.pose().scale(size, size);
        g.pose().translate(-w / 2f, -h / 2f);
        g.blit(GuiPipeline.TEXTURED, texture(name), 0, 0, 0, 0, w, h, w, h, w, h, color);
        pop();
    }

    /** 원점을 둘러싼 원 위에, 위쪽을 바깥으로 두고 그린다. degrees는 시계 방향이고 0이 위다. */
    void orbit(String name, float radius, int w, int h, float degrees, float size, int color) {
        push(0, 0);
        g.pose().rotate((float) Math.toRadians(degrees));
        g.pose().translate(0, -radius);
        g.pose().scale(size, size);
        g.pose().translate(-w / 2f, -h / 2f);
        g.blit(GuiPipeline.TEXTURED, texture(name), 0, 0, 0, 0, w, h, w, h, w, h, color);
        pop();
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("zbs", "textures/gui/card/" + name + ".png");
    }

    /** 모서리를 깎은 판. 크기는 tools/build_cards.py의 PLATES에 있는 것만 된다. */
    void plate(float x, float y, int w, int h, int fill, int line) {
        String size = w + "x" + h;
        image("plate-" + size, x, y, w, h, fill);
        image("line-" + size, x, y, w, h, line);
    }

    /** 비스듬한 칸을 이어 붙인 막대. 채운 비율만큼 color로 칠한다. */
    void cells(float x, float y, int count, float step, int w, int h, double filled, int color, int empty) {
        for (int i = 0; i < count; i++) {
            image("slash", x + i * step, y, w, h, i < Math.ceil(filled * count - 1e-6) ? color : empty);
        }
    }

    // ── 글자. y는 대문자 윗변이고 align은 0 왼쪽, 0.5 가운데, 1 오른쪽

    private int fit(PixelText font, float size) {
        return font.fit(size * scale * pixels);
    }

    void write(PixelText font, String text, float x, float y, float size, float align, int color) {
        font.draw(g, text, (originX + x * scale) * pixels, (originY + y * scale) * pixels, fit(font, size), align,
                color);
    }

    /** 배경 없이 풍경 위에 쓰는 글자. 밝은 곳에서도 읽히게 옅은 그림자를 깐다. */
    void bare(PixelText font, String text, float x, float y, float size, float align, int color) {
        int fade = color >>> 24;
        int far = fade * 70 / 255 << 24;
        int near = fade * 130 / 255 << 24;
        float step = Math.max(1, scale * pixels * 1.3f) / (scale * pixels);
        write(font, text, x + step, y + step, size, align, near);
        write(font, text, x - step, y + step, size, align, far);
        write(font, text, x, y + 2 * step, size, align, far);
        write(font, text, x, y, size, align, color);
    }

    float width(PixelText font, String text, float size) {
        return font.width(text, fit(font, size)) / (scale * pixels);
    }

    /** 폭에 맞춰 줄을 나눠 쓴다. lines줄을 넘으면 글자를 한 단계 줄인다. */
    int paragraph(String text, float x, float y, int width, float size, int lines, float step, int color) {
        int fitted = fit(PixelText.CARD, size);
        int limit = (int) (width * scale * pixels);
        List<FormattedCharSequence> rows = PixelText.CARD.split(text, fitted, limit);
        if (rows.size() > lines) {
            fitted = PixelText.CARD.fit(fitted * 0.9f);
            rows = PixelText.CARD.split(text, fitted, limit);
            step = rows.size() > lines ? step * lines / rows.size() : step;
        }
        for (FormattedCharSequence row : rows) {
            PixelText.CARD.draw(g, row, (originX + x * scale) * pixels, (originY + y * scale) * pixels, fitted, 0,
                    color);
            y += step;
        }
        return rows.size();
    }

    // ── 전용 화면이 함께 쓰는 장식

    /** 네 모서리와 가장자리의 조준 틀. */
    static void ornaments(GuiGraphicsExtractor g) {
        int line = 0x90FFFFFF;
        for (int side = 0; side < 4; side++) {
            boolean right = side % 2 == 1;
            boolean bottom = side >= 2;
            at(g, right ? 1 : 0, bottom ? 1 : 0).image("corner", right ? -354 : 22, bottom ? -46 : 22, 332, 24, right,
                    bottom, -1);
        }
        Sheet top = at(g, 0.5f, 0);
        top.fill(-25, 22, 50, 1, line);
        top.fill(0, 23, 1, 12, line);
        Sheet low = at(g, 0.5f, 1);
        low.fill(-25, -23, 50, 1, line);
        low.fill(0, -35, 1, 12, line);
        Sheet left = at(g, 0, 0.5f);
        left.fill(22, -23, 1, 46, line);
        left.fill(23, 0, 13, 1, line);
        Sheet right = at(g, 1, 0.5f);
        right.fill(-23, -23, 1, 46, line);
        right.fill(-36, 0, 13, 1, line);
    }

    /** 화면 위의 제목과 그 아래 노란 한 줄. */
    void header(String title, String below) {
        write(PixelText.HEAVY, title, 0, 67, 31, 0.5f, Theme.WHITE);
        write(PixelText.CARD, below, 0, 103, 18, 0.5f, Theme.YELLOW);
    }
}
