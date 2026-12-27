package zbs.client.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.client.ui.Theme.Face;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Wish;

/** 팀을 고르고 준비한다. 닫으면 사격장에서 총을 쏴 볼 수 있다. */
public final class LobbyScreen extends Panel {

    private static final int WIDTH = 330;
    private static final int HEIGHT = 196;

    public LobbyScreen() {
        super("대기실");
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        g.fill(x, y, x + WIDTH, y + HEIGHT, Theme.alpha(Theme.IRON, 0.96f));
        g.fill(x, y, x + WIDTH, y + 26, Theme.OLIVE);
        Theme.text(g, Face.TITLE, "대기실", x + 12, y + 8, Theme.PAPER);
        boolean lobby = state.stage().phase() == Phase.LOBBY;
        if (!lobby) {
            Theme.right(g, Face.UI, state.alone() ? "혼자 연습 중" : "경기 중. 끝나면 들어갈 수 있음", x + WIDTH - 12, y + 10, Theme.PAPER);
            roster(g, state, x, y);
            if (state.alone()) {
                button(g, "연습 끝내기", x + WIDTH - 102, y + HEIGHT - 30, 90, 20, false,
                        () -> ZbsClient.send(new ModMessage.Ready(false)));
            }
            return;
        }
        Theme.right(g, Face.UI, "맵: " + state.stage().map(), x + WIDTH - 62, y + 10, Theme.PAPER);
        button(g, "바꾸기", x + WIDTH - 54, y + 5, 46, 16, false, () -> ZbsClient.send(new ModMessage.CycleMap()));
        button(g, "총 고르기", x + 72, y + 5, 58, 16, false, () -> minecraft.gui.setScreen(new GunScreen()));
        roster(g, state, x, y);

        Member me = state.me();
        Wish wish = me == null ? Wish.AUTO : me.watching() ? Wish.SPECTATE : me.side() == null ? Wish.AUTO
                : me.side() == Side.OLIVE ? Wish.OLIVE : Wish.RUST;
        int row = y + HEIGHT - 30;
        String[] names = {"자동", "올리브", "러스트", "관전"};
        for (Wish option : Wish.values()) {
            button(g, names[option.ordinal()], x + 12 + option.ordinal() * 50, row, 46, 20, option == wish,
                    () -> ZbsClient.send(new ModMessage.Join(option)));
        }
        boolean ready = me != null && me.ready();
        long left = state.stageLeft();
        if (wish != Wish.SPECTATE) {
            button(g, left > 0 ? (left + 999) / 1000 + "초 뒤 시작" : ready ? "준비 완료" : state.alone() ? "혼자 시작" : "준비", x + WIDTH - 102, row, 90,
                    20, ready, () -> ZbsClient.send(new ModMessage.Ready(!ready)));
        }
        Theme.centered(g, Face.UI, "ESC로 닫으면 사격 연습, " + ZbsClient.moves().lobbyKey() + "로 다시 열기", width / 2,
                y + HEIGHT + 8, Theme.MUTED);
    }

    private static void roster(GuiGraphicsExtractor g, GameState state, int x, int y) {
        column(g, "올리브팀", Theme.color(Side.OLIVE), members(state, Side.OLIVE), x + 12, y + 36);
        column(g, "러스트팀", Theme.color(Side.RUST), members(state, Side.RUST), x + 118, y + 36);
        List<Member> rest = state.roster().stream().filter(m -> m.side() == null).toList();
        column(g, "자동 배정", Theme.MUTED, rest, x + 224, y + 36);
    }

    private static List<Member> members(GameState state, Side side) {
        return state.roster().stream().filter(m -> m.side() == side && !m.watching()).toList();
    }

    private static void column(GuiGraphicsExtractor g, String title, int color, List<Member> members, int x, int y) {
        Theme.text(g, Face.UI, title, x, y, color);
        g.fill(x, y + 11, x + 94, y + 12, color);
        int row = y + 18;
        for (Member member : members) {
            Theme.text(g, Face.UI, member.name(), x, row, Theme.PAPER);
            String mark = member.watching() ? "관전" : member.ready() ? "준비" : "";
            Theme.right(g, Face.UI, mark, x + 94, row, member.ready() ? Theme.ORANGE : Theme.MUTED);
            row += 13;
        }
    }
}
