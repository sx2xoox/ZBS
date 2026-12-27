package zbs.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import zbs.client.ZbsClient;
import zbs.client.ui.Theme.Face;
import zbs.core.augment.Tier;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;

/** 라운드 사이에 증강 세 장 가운데 하나를 고른다. */
public final class CardScreen extends Panel {

    private static final int CARD_WIDTH = 124;
    private static final int CARD_HEIGHT = 138;
    private static final int GAP = 12;

    private final List<Card> cards;
    private final long total;
    private final long end;
    private boolean picked;

    public CardScreen(List<String> ids, int millis) {
        super("증강 선택");
        cards = ids.stream().map(ZbsClient.state()::card).filter(Objects::nonNull).toList();
        total = millis;
        end = System.currentTimeMillis() + millis;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        long left = Math.max(0, end - System.currentTimeMillis());
        int span = cards.size() * CARD_WIDTH + (cards.size() - 1) * GAP;
        int x = (width - span) / 2;
        int y = (height - CARD_HEIGHT) / 2 + 6;
        var stage = ZbsClient.state().stage();
        Theme.text(g, Face.TITLE, stage.round() + "라운드 증강", x, y - 34, Theme.PAPER);
        Theme.right(g, Face.TITLE, (left + 999) / 1000 + "초", x + span, y - 34,
                left < 4000 ? Theme.ORANGE : Theme.PAPER);
        g.fill(x, y - 14, x + span, y - 12, Theme.IRON_LIGHT);
        g.fill(x, y - 14, x + (int) (span * left / Math.max(1, total)), y - 12, Theme.ORANGE);
        for (int i = 0; i < cards.size(); i++) {
            card(g, cards.get(i), i, x + i * (CARD_WIDTH + GAP), y);
        }
    }

    private void card(GuiGraphicsExtractor g, Card card, int index, int x, int y) {
        boolean over = !picked && hovered(x, y, CARD_WIDTH, CARD_HEIGHT);
        int top = over ? y - 3 : y;
        int bottom = top + CARD_HEIGHT;
        int tint = Theme.color(card.tier());
        g.fill(x, top, x + CARD_WIDTH, bottom, Theme.IRON);
        g.fill(x, top, x + CARD_WIDTH, top + 18, card.tier() == Tier.PRISM ? 0xFF3A444B : Theme.OLIVE);
        Theme.text(g, Face.UI, Theme.name(card.tier()), x + 8, top + 6, tint);
        Theme.right(g, Face.UI, String.valueOf(index + 1), x + CARD_WIDTH - 8, top + 6, Theme.PAPER);
        Theme.text(g, Face.TITLE, card.name(), x + 8, top + 32, Theme.PAPER);
        g.fill(x + 8, top + 51, x + 32, top + 52, tint);
        Theme.wrapped(g, card.effect(), x + 8, top + 61, CARD_WIDTH - 16, 0xFFC4C5B8);
        String key = ZbsClient.moves().key(card.id());
        if (!key.isEmpty()) {
            int w = Theme.width(Face.UI, key) + 8;
            g.fill(x + 8, bottom - 21, x + 8 + w, bottom - 8, Theme.IRON_LIGHT);
            Theme.text(g, Face.UI, key, x + 12, bottom - 18, Theme.ORANGE);
        }
        g.outline(x, top, CARD_WIDTH, CARD_HEIGHT, over ? Theme.ORANGE : tint);
        if (card.tier() == Tier.PRISM) {
            g.outline(x + 2, top + 2, CARD_WIDTH - 4, CARD_HEIGHT - 4, Theme.alpha(tint, 0.35f));
        }
        hot(x, y, CARD_WIDTH, CARD_HEIGHT, () -> pick(index));
    }

    private void pick(int index) {
        if (!picked && index < cards.size()) {
            picked = true;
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
