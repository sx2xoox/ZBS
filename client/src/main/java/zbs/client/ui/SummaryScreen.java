package zbs.client.ui;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Award;
import zbs.core.net.ModMessage.Card;
import zbs.core.net.ModMessage.Phase;

/** 경기 결과와 한 판 더. */
public final class SummaryScreen extends Panel {

    private static final int CARD_WIDTH = 306;
    private static final int CARD_HEIGHT = 433;
    private static final int STEP = 336;
    private static final int TOP = 158;
    private static final int LIST = 9;

    private final ModMessage.Summary summary;

    public SummaryScreen(ModMessage.Summary summary) {
        super("결과");
        this.summary = summary;
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        Sheet.ornaments(g);
        Sheet page = Sheet.page(g);
        page.write(PixelText.HEAVY, Theme.name(summary.winner()) + " 승리", 0, 56, 36, 0.5f,
                Theme.color(summary.winner()));
        page.write(PixelText.HEAVY, String.valueOf(summary.olive()), -22, 104, 30, 1, Theme.color(Side.OLIVE));
        page.write(PixelText.HEAVY, ":", 0, 102, 30, 0.5f, Theme.STEEL);
        page.write(PixelText.HEAVY, String.valueOf(summary.rust()), 22, 104, 30, 0, Theme.color(Side.RUST));
        int count = summary.awards().size();
        for (int i = 0; i < count; i++) {
            award(page, summary.awards().get(i), i * STEP - ((count - 1) * STEP + CARD_WIDTH) / 2, i == 0);
        }

        var me = state.me();
        boolean over = state.stage().phase() == Phase.LOBBY;
        boolean mine = me != null && me.ready();
        long ready = state.roster().stream().filter(m -> m.ready()).count();
        long players = state.roster().stream().filter(m -> !m.watching()).count();
        if (over) {
            button(page, "대기실로", -134, 612, 268, 50, 20, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
            return;
        }
        button(page, "대기실로", -238, 612, 196, 50, 19, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
        button(page, "한 판 더  " + ready + "/" + players, -30, 612, 268, 50, 20, mine,
                () -> ZbsClient.send(new ModMessage.Ready(!mine)));
        String note = state.stage().note();
        page.write(PixelText.CARD, (note.isEmpty() ? "" : note + ". ") + "모두 누르면 같은 팀으로 바로 시작  "
                + (state.stageLeft() + 999) / 1000 + "초", 0, 676, 16, 0.5f, Theme.SILVER);
    }

    /** 증강 카드와 같은 틀에 담는다. 첫째가 가장 귀한 카드다. */
    private static void award(Sheet page, Award award, int x, boolean first) {
        page.image("award-" + (first ? "gold" : "silver"), x, TOP, CARD_WIDTH, CARD_HEIGHT, -1);
        page.write(PixelText.HEAVY, award.title(), x + 40, TOP + 28, 20, 0, Theme.INK);
        page.write(PixelText.HEAVY, award.player(), x + 36, TOP + 76, 29, 0, Theme.color(award.side()));
        page.write(PixelText.CARD, award.detail(), x + 36, TOP + 112, 17, 0, Theme.SILVER);
        List<Card> cards = award.augments().stream().map(ZbsClient.state()::card).filter(Objects::nonNull).toList();
        int shown = cards.size() > LIST ? LIST - 1 : cards.size();
        int y = TOP + 158;
        for (Card card : cards.subList(0, shown)) {
            page.image("slash", x + 36, y + 2, 20, 8, Theme.color(card.tier()));
            page.write(PixelText.CARD, card.name(), x + 66, y, 17, 0, Theme.WHITE);
            y += 27;
        }
        if (shown < cards.size()) {
            page.write(PixelText.CARD, "외 " + (cards.size() - shown) + "개", x + 66, y, 17, 0, Theme.STEEL);
        }
    }
}
