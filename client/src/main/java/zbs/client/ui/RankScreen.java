package zbs.client.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Rank;

/** 서버에 쌓인 전적. */
public final class RankScreen extends Panel {

    private static final int LEFT = -512;
    private static final int WIDTH = 1024;
    private static final int TOP = 172;
    private static final int ROW = 44;
    private static final int ROWS = 9;

    public RankScreen() {
        super("전적");
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        List<Rank> ranks = state.ranks();
        Member me = state.me();
        Sheet.ornaments(g);
        Sheet page = Sheet.page(g);
        page.header("전적", "사람끼리 끝까지 겨룬 경기만 셉니다");
        if (ranks.isEmpty()) {
            page.write(PixelText.CARD, "아직 남은 경기가 없습니다", 0, 340, 22, 0.5f, Theme.SILVER);
        } else {
            columns(page);
        }
        for (int i = 0; i < ranks.size(); i++) {
            boolean mine = me != null && ranks.get(i).name().equals(me.name());
            if (i < ROWS) {
                row(page, state, ranks.get(i), i + 1, TOP + i * ROW, mine);
            } else if (mine) {
                // 순위 밖이면 내 줄만 따로 아래에 붙인다.
                row(page, state, ranks.get(i), i + 1, TOP + ROWS * ROW + 12, true);
            }
        }
        button(page, "대기실로", -134, 640, 268, 50, 20, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
    }

    private static void columns(Sheet page) {
        int y = TOP - 24;
        page.write(PixelText.CARD, "승", LEFT + 392, y, 16, 1, Theme.STEEL);
        page.write(PixelText.CARD, "패", LEFT + 456, y, 16, 1, Theme.STEEL);
        page.write(PixelText.CARD, "승률", LEFT + 544, y, 16, 1, Theme.STEEL);
        page.write(PixelText.CARD, "킬 / 데스", LEFT + 672, y, 16, 1, Theme.STEEL);
        page.write(PixelText.CARD, "머리", LEFT + 760, y, 16, 1, Theme.STEEL);
        page.write(PixelText.CARD, "자주 잡은 총", LEFT + WIDTH - 20, y, 16, 1, Theme.STEEL);
    }

    private static void row(Sheet page, GameState state, Rank rank, int place, int y, boolean mine) {
        int accent = place == 1 ? Theme.SIGNAL : place <= 3 ? Theme.SILVER : Theme.STEEL;
        page.fill(LEFT, y, WIDTH, ROW - 4, mine ? 0xE033383C : Theme.alpha(Theme.INK, 0.86f));
        page.fill(LEFT, y, 4, ROW - 4, mine ? Theme.SIGNAL : place <= 3 ? accent : 0x40FFFFFF);
        page.write(PixelText.HEAVY, String.valueOf(place), LEFT + 40, y + 12, 22, 0.5f, accent);
        page.write(PixelText.CARD, rank.name(), LEFT + 84, y + 12, 20, 0, mine ? Theme.YELLOW : Theme.WHITE);
        page.write(PixelText.HEAVY, String.valueOf(rank.wins()), LEFT + 392, y + 12, 20, 1, Theme.WHITE);
        page.write(PixelText.HEAVY, String.valueOf(rank.matches() - rank.wins()), LEFT + 456, y + 12, 20, 1, Theme.STEEL);
        page.write(PixelText.HEAVY, percent(rank.wins(), rank.matches()), LEFT + 544, y + 12, 20, 1, Theme.WHITE);
        page.write(PixelText.HEAVY, rank.kills() + " / " + rank.deaths(), LEFT + 672, y + 12, 20, 1, Theme.WHITE);
        page.write(PixelText.HEAVY, percent(rank.heads(), rank.kills()), LEFT + 760, y + 12, 20, 1, Theme.WHITE);
        var gun = state.gun(rank.gun());
        if (gun != null) {
            page.image("gun-" + rank.gun(), LEFT + 786, y + 6, 84, 28, Theme.SILVER);
            page.write(PixelText.CARD, gun.name(), LEFT + WIDTH - 20, y + 13, 16, 1, Theme.SILVER);
        }
    }

    private static String percent(int part, int whole) {
        return whole == 0 ? "-" : Math.round(100f * part / whole) + "%";
    }
}
