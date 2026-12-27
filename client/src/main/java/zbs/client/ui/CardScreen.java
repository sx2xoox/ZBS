package zbs.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import zbs.client.ZbsClient;
import zbs.core.augment.Tier;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;

/**
 * 라운드 사이에 증강 세 장 가운데 하나를 고른다.
 *
 * <p>시안(1344×756)의 좌표를 그대로 쓰고 창 크기에 맞춰 통째로 늘린다. 그림은 tools/build_cards.py가 만든다.
 */
public final class CardScreen extends Panel {

    private static final int SHEET_HEIGHT = 756;
    /** 카드 세 장과 양옆 여백. 창이 좁으면 이 폭에 맞춘다. */
    private static final int SHEET_WIDTH = 1080;
    private static final int CARD_WIDTH = 306;
    private static final int CARD_HEIGHT = 433;
    private static final int STEP = 352;
    private static final int TOP = 191;
    /** 틀 그림 둘레의 그림자 폭. */
    private static final int PAD = 16;
    private static final int SEGMENTS = 6;

    private static final int YELLOW = 0xFFE7B62B;
    private static final int INK = 0xFF1E1C21;
    private static final int RED = 0xFFE34635;
    private static final int WHITE = 0xFFEDEDEF;

    /** 대가가 따르는 증강. 등급 옆에 적어 준다. */
    private static final Set<String> RISKY = Set.of("glass-cannon", "small", "fun-god");

    /** 등급마다 다른 글자색. */
    private record Look(int tag, int icon, int title, int body, int pick) {
        static Look of(Tier tier) {
            return switch (tier) {
                case SILVER -> new Look(INK, 0xFF33383C, WHITE, 0xFFCFD4D7, WHITE);
                case GOLD -> new Look(INK, WHITE, WHITE, 0xFFCFD4D7, YELLOW);
                case PRISM -> new Look(WHITE, INK, INK, 0xFF33383C, RED);
            };
        }
    }

    private final List<Card> cards;
    private final long total;
    private final long end;
    private int picked = -1;

    public CardScreen(List<String> ids, int millis) {
        super("증강 선택");
        cards = ids.stream().map(ZbsClient.state()::card).filter(Objects::nonNull).toList();
        total = Math.max(1, millis);
        end = System.currentTimeMillis() + millis;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        float scale = scale();
        ornaments(g, scale);
        var pose = g.pose();
        pose.pushMatrix();
        // 시안의 가운데를 창의 가운데에 맞춘다.
        pose.translate(width / 2f, height / 2f);
        pose.scale(scale, scale);
        pose.translate(0, -SHEET_HEIGHT / 2f);
        header(g);
        for (int i = 0; i < cards.size(); i++) {
            int left = i * STEP - ((cards.size() - 1) * STEP + CARD_WIDTH) / 2;
            card(g, cards.get(i), i, left, scale);
        }
        pose.popMatrix();
    }

    /** 네 모서리와 가장자리의 조준 틀. */
    private void ornaments(GuiGraphicsExtractor g, float scale) {
        var pose = g.pose();
        for (int side = 0; side < 4; side++) {
            boolean right = side % 2 == 1;
            boolean bottom = side >= 2;
            pose.pushMatrix();
            pose.translate(right ? width : 0, bottom ? height : 0);
            pose.scale(scale, scale);
            int x = right ? -22 - 332 : 22;
            int y = bottom ? -22 - 24 : 22;
            image(g, "corner", x, y, 332, 24, right, bottom, 0xFFFFFFFF);
            pose.popMatrix();
        }
        int line = 0x90FFFFFF;
        pose.pushMatrix();
        pose.translate(width / 2f, 0);
        pose.scale(scale, scale);
        g.fill(-25, 22, 25, 23, line);
        g.fill(0, 23, 1, 35, line);
        int low = Math.round(height / scale);
        g.fill(-25, low - 23, 25, low - 22, line);
        g.fill(0, low - 35, 1, low - 23, line);
        pose.popMatrix();
        pose.pushMatrix();
        pose.translate(0, height / 2f);
        pose.scale(scale, scale);
        int far = Math.round(width / scale);
        g.fill(22, -23, 23, 23, line);
        g.fill(23, 0, 36, 1, line);
        g.fill(far - 23, -23, far - 22, 23, line);
        g.fill(far - 36, 0, far - 23, 1, line);
        pose.popMatrix();
    }

    private void header(GuiGraphicsExtractor g) {
        long left = Math.max(0, end - System.currentTimeMillis());
        write(g, PixelText.HEAVY, "ROUND %02d  ·  증강 선택".formatted(ZbsClient.state().stage().round()), 0, 67, 31,
                0.5f, WHITE);
        write(g, PixelText.CARD, "%02ds".formatted((left + 999) / 1000), 0, 103, 18, 0.5f, YELLOW);
        g.fill(-236, 121, 236, 142, 0x70101012);
        g.fill(-236, 121, 236, 123, WHITE);
        g.fill(-236, 140, 236, 142, WHITE);
        g.fill(-236, 121, -231, 142, WHITE);
        g.fill(231, 121, 236, 142, WHITE);
        int inner = 456;
        int now = (int) (inner * left / total);
        // 방금 지나간 1초는 흰색으로 남겨 줄어드는 것이 보이게 한다.
        int before = (int) (inner * Math.min(total, left + 1000) / total);
        g.fill(-228, 127, -228 + before, 137, WHITE);
        g.fill(-228, 127, -228 + now, 137, YELLOW);
        for (int i = 1; i < SEGMENTS; i++) {
            int x = -228 + inner * i / SEGMENTS;
            g.fill(x - 4, 126, x + 4, 138, 0xFF2A2B2F);
            g.fill(x - 1, 126, x + 1, 138, WHITE);
        }
    }

    private void card(GuiGraphicsExtractor g, Card card, int index, int x, float scale) {
        int realX = Math.round(width / 2f + x * scale);
        int realY = Math.round(height / 2f + (TOP - SHEET_HEIGHT / 2f) * scale);
        int realWidth = Math.round(CARD_WIDTH * scale);
        int realHeight = Math.round(CARD_HEIGHT * scale);
        boolean chosen = picked == index;
        boolean over = picked < 0 && hovered(realX, realY, realWidth, realHeight);
        int y = chosen || over ? TOP - 9 : TOP;
        Look look = Look.of(card.tier());

        image(g, "frame-" + card.tier().name().toLowerCase(java.util.Locale.ROOT), x - PAD, y - PAD,
                CARD_WIDTH + 2 * PAD, CARD_HEIGHT + 2 * PAD, false, false, 0xFFFFFFFF);
        String tag = card.tier().name() + (RISKY.contains(card.id()) ? " · 리스크" : "");
        write(g, PixelText.CARD, tag, x + 40, y + 30, 16, 0, look.tag);
        image(g, card.id(), x + 53, y + 68, 200, 170, false, false, look.icon);
        write(g, PixelText.HEAVY, card.name(), x + 37, y + 267, 27, 0, look.title);
        body(g, card.effect(), x + 38, y + 311, look.body);
        String key = ZbsClient.moves().key(card.id());
        if (!key.isEmpty()) {
            write(g, PixelText.CARD, key, x + 50, y + 393, 18, 0.5f, look.pick);
        }
        write(g, PixelText.CARD, chosen ? "선택됨" : "[ " + (index + 1) + " ] 선택", x + 186, y + 391, 17, 0.5f,
                look.pick);
        if (picked >= 0 && !chosen) {
            // 고르지 않은 카드는 가라앉힌다.
            image(g, "shade", x, y, CARD_WIDTH, CARD_HEIGHT, false, false, 0xB0141416);
        }
        hot(realX, realY, realWidth, realHeight, () -> pick(index));
    }

    /** 효과. 두 줄에 들어가지 않으면 글자를 줄인다. */
    private void body(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        float unit = unit();
        int size = PixelText.CARD.fit(17 * unit);
        List<FormattedCharSequence> lines = PixelText.CARD.split(text, size, (int) (240 * unit));
        if (lines.size() > 2) {
            size = PixelText.CARD.fit(size * 0.9f);
            lines = PixelText.CARD.split(text, size, (int) (240 * unit));
        }
        int step = lines.size() > 2 ? 20 : 26;
        for (FormattedCharSequence line : lines) {
            PixelText.CARD.draw(g, line, pixelX(x), pixelY(y), size, 0, color);
            y += step;
        }
    }

    /** 시안 좌표로 글자를 쓴다. */
    private void write(GuiGraphicsExtractor g, PixelText font, String text, float x, float y, float size, float align,
                       int color) {
        font.draw(g, text, pixelX(x), pixelY(y), font.fit(size * unit()), align, color);
    }

    private float scale() {
        return Math.min((float) height / SHEET_HEIGHT, (float) width / SHEET_WIDTH);
    }

    /** 시안 한 칸의 화면 픽셀 수. */
    private float unit() {
        return scale() * minecraft.getWindow().getGuiScale();
    }

    private float pixelX(float x) {
        return width * minecraft.getWindow().getGuiScale() / 2f + x * unit();
    }

    private float pixelY(float y) {
        return height * minecraft.getWindow().getGuiScale() / 2f + (y - SHEET_HEIGHT / 2f) * unit();
    }

    private static void image(GuiGraphicsExtractor g, String name, int x, int y, int w, int h, boolean mirror,
                              boolean flip, int color) {
        g.blit(GuiPipeline.TEXTURED, Identifier.fromNamespaceAndPath("zbs", "textures/gui/card/" + name + ".png"),
                x, y, mirror ? w : 0, flip ? h : 0, w, h, mirror ? -w : w, flip ? -h : h, w, h, color);
    }

    private void pick(int index) {
        if (picked < 0 && index < cards.size()) {
            picked = index;
            ZbsClient.send(new ModMessage.Pick(index));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int index = switch (event.key()) {
            case InputConstants.KEY_1 -> 0;
            case InputConstants.KEY_2 -> 1;
            case InputConstants.KEY_3 -> 2;
            default -> -1;
        };
        if (index >= 0) {
            pick(index);
            return true;
        }
        return super.keyPressed(event);
    }
}
