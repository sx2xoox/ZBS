package zbs.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import zbs.client.Sounds;
import zbs.client.ZbsClient;
import zbs.core.augment.Tier;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;

/**
 * 라운드 사이에 증강 세 장 가운데 하나를 고른다.
 *
 * <p>카드 틀과 선화는 tools/build_cards.py가 만든다.
 */
public final class CardScreen extends Panel {

    private static final int CARD_WIDTH = 306;
    private static final int CARD_HEIGHT = 433;
    private static final int STEP = 352;
    private static final int TOP = 191;
    /** 틀 그림 둘레의 그림자 폭. */
    private static final int PAD = 16;
    private static final int SEGMENTS = 6;
    private static final int BAR = 456;


    /** 대가가 따르는 증강. 등급 옆에 적어 준다. */
    private static final Set<String> RISKY = Set.of("glass-cannon", "small", "fun-god");

    /** 등급마다 다른 글자색. */
    private record Look(int tag, int icon, int title, int body, int pick) {
        static Look of(Tier tier) {
            return switch (tier) {
                case SILVER -> new Look(Theme.INK, Theme.SLATE, Theme.WHITE, Theme.SILVER, Theme.WHITE);
                case GOLD -> new Look(Theme.INK, Theme.WHITE, Theme.WHITE, Theme.SILVER, Theme.YELLOW);
                case PRISM -> new Look(Theme.WHITE, Theme.INK, Theme.INK, Theme.SLATE, Theme.RED);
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
        Sheet.ornaments(g);
        Sheet page = Sheet.page(g);
        long left = Math.max(0, end - System.currentTimeMillis());
        page.header("ROUND %02d  ·  증강 선택".formatted(ZbsClient.state().stage().round()),
                "%02ds".formatted((left + 999) / 1000));
        timer(page, left);
        for (int i = 0; i < cards.size(); i++) {
            card(page, cards.get(i), i, i * STEP - ((cards.size() - 1) * STEP + CARD_WIDTH) / 2);
        }
    }

    private void timer(Sheet page, long left) {
        page.fill(-236, 121, 472, 21, 0x70101012);
        page.fill(-236, 121, 472, 2, Theme.WHITE);
        page.fill(-236, 140, 472, 2, Theme.WHITE);
        page.fill(-236, 121, 5, 21, Theme.WHITE);
        page.fill(231, 121, 5, 21, Theme.WHITE);
        // 방금 지나간 1초는 흰색으로 남겨 줄어드는 것이 보이게 한다.
        page.fill(-228, 127, (int) (BAR * Math.min(total, left + 1000) / total), 10, Theme.WHITE);
        page.fill(-228, 127, (int) (BAR * left / total), 10, Theme.YELLOW);
        for (int i = 1; i < SEGMENTS; i++) {
            int x = -228 + BAR * i / SEGMENTS;
            page.fill(x - 4, 126, 8, 12, 0xFF2A2B2F);
            page.fill(x - 1, 126, 2, 12, Theme.WHITE);
        }
    }

    private void card(Sheet page, Card card, int index, int x) {
        int realX = page.guiX(x);
        int realY = page.guiY(TOP);
        int realWidth = page.guiSize(CARD_WIDTH);
        int realHeight = page.guiSize(CARD_HEIGHT);
        boolean chosen = picked == index;
        boolean over = picked < 0 && hovered(realX, realY, realWidth, realHeight);
        int y = chosen || over ? TOP - 9 : TOP;
        Look look = Look.of(card.tier());

        page.image("frame-" + card.tier().name().toLowerCase(Locale.ROOT), x - PAD, y - PAD, CARD_WIDTH + 2 * PAD,
                CARD_HEIGHT + 2 * PAD, -1);
        String tag = card.tier().name() + (RISKY.contains(card.id()) ? " · 리스크" : "");
        page.write(PixelText.CARD, tag, x + 40, y + 30, 16, 0, look.tag);
        page.image(card.id(), x + 53, y + 68, 200, 170, look.icon);
        page.write(PixelText.HEAVY, card.name(), x + 37, y + 267, 27, 0, look.title);
        page.paragraph(card.effect(), x + 38, y + 311, 240, 17, 2, 26, look.body);
        String key = ZbsClient.moves().key(card.id());
        if (!key.isEmpty()) {
            page.write(PixelText.CARD, key, x + 50, y + 393, 18, 0.5f, look.pick);
        }
        page.write(PixelText.CARD, chosen ? "선택됨" : "[ " + (index + 1) + " ] 선택", x + 186, y + 391, 17, 0.5f,
                look.pick);
        if (picked >= 0 && !chosen) {
            // 고르지 않은 카드는 가라앉힌다.
            page.image("shade", x, y, CARD_WIDTH, CARD_HEIGHT, 0xB0141416);
        }
        hot(realX, realY, realWidth, realHeight, () -> pick(index));
    }

    private void pick(int index) {
        if (picked < 0 && index < cards.size()) {
            picked = index;
            Sounds.play("zbs:fx.pick", 0.9f, 1);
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
