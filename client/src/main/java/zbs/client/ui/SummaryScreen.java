package zbs.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.client.ui.Theme.Face;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Award;
import zbs.core.net.ModMessage.Card;
import zbs.core.net.ModMessage.Phase;

/** 경기 결과와 한 판 더. */
public final class SummaryScreen extends Panel {

    private static final int BOX = 124;
    private static final int GAP = 8;
    private static final int LIST = 8;

    private final ModMessage.Summary summary;

    public SummaryScreen(ModMessage.Summary summary) {
        super("결과");
        this.summary = summary;
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        int span = BOX * 3 + GAP * 2;
        int x = (width - span) / 2;
        int y = Math.max(8, height / 2 - 112);
        Theme.text(g, Face.TITLE, Theme.name(summary.winner()) + " 승리", x, y, Theme.color(summary.winner()));
        Theme.text(g, Face.UI, state.stage().note(), x, y + 17, Theme.MUTED);
        score(g, x + span, y);

        int row = y + 34;
        for (int i = 0; i < summary.awards().size(); i++) {
            award(g, summary.awards().get(i), x + i * (BOX + GAP), row, i == 0);
        }

        int bottom = row + 158;
        var me = state.me();
        boolean over = state.stage().phase() == Phase.LOBBY;
        long ready = state.roster().stream().filter(m -> m.ready()).count();
        boolean mine = me != null && me.ready();
        if (!over) {
            button(g, "한 판 더 (" + ready + "/" + state.roster().stream().filter(m -> !m.watching()).count() + ")",
                    x + span - 130, bottom, 130, 22, mine, () -> ZbsClient.send(new ModMessage.Ready(!mine)));
        }
        button(g, "대기실로", x + span - 200, bottom, 64, 22, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
        if (!over && state.stageLeft() > 0) {
            Theme.text(g, Face.UI, "모두 누르면 같은 팀으로 바로 시작. " + (state.stageLeft() + 999) / 1000 + "초", x,
                    bottom + 8, Theme.MUTED);
        }
    }

    private void score(GuiGraphicsExtractor g, int right, int y) {
        String rust = String.valueOf(summary.rust());
        Theme.right(g, Face.NUMBER, rust, right, y, Theme.color(Side.RUST));
        int x = right - Theme.width(Face.NUMBER, rust) - 9;
        Theme.right(g, Face.NUMBER, ":", x, y, Theme.MUTED);
        Theme.right(g, Face.NUMBER, String.valueOf(summary.olive()), x - 15, y, Theme.color(Side.OLIVE));
    }

    private static void award(GuiGraphicsExtractor g, Award award, int x, int y, boolean first) {
        g.fill(x, y, x + BOX, y + 150, Theme.alpha(Theme.IRON, 0.96f));
        g.fill(x, y, x + BOX, y + 18, first ? Theme.ORANGE : Theme.OLIVE);
        Theme.text(g, Face.UI, award.title(), x + 8, y + 6, first ? Theme.IRON : Theme.PAPER);
        Theme.text(g, Face.TITLE, award.player(), x + 8, y + 27, Theme.color(award.side()));
        Theme.text(g, Face.UI, award.detail(), x + 8, y + 44, Theme.PAPER);
        int row = y + 60;
        int shown = 0;
        for (String id : award.augments()) {
            Card card = ZbsClient.state().card(id);
            if (card == null) {
                continue;
            }
            if (++shown == LIST && award.augments().size() > LIST) {
                Theme.text(g, Face.UI, "외 " + (award.augments().size() - LIST + 1) + "개", x + 8, row, Theme.MUTED);
                break;
            }
            g.fill(x + 8, row + 1, x + 10, row + 7, Theme.color(card.tier()));
            Theme.text(g, Face.UI, card.name(), x + 14, row, 0xFFC4C5B8);
            row += 11;
        }
    }
}
