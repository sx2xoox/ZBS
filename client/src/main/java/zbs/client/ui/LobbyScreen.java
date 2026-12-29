package zbs.client.ui;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Wish;

/** 팀을 고르고 준비한다. 닫으면 사격장에서 총을 쏴 볼 수 있다. */
public final class LobbyScreen extends Panel {

    /** 업데이트가 적용됐는지 눈으로 알 수 있게 적는다. */
    private static final String VERSION = "v" + FabricLoader.getInstance().getModContainer("zbs").orElseThrow()
            .getMetadata().getVersion().getFriendlyString();

    private static final int PANEL_WIDTH = 424;
    private static final int PANEL_HEIGHT = 372;
    private static final int TOP = 164;
    private static final int SEATS = 4;
    private static final int SEAT_HEIGHT = 68;

    public LobbyScreen() {
        super("대기실");
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        boolean lobby = state.stage().phase() == Phase.LOBBY;
        Sheet.ornaments(g);
        Sheet page = Sheet.page(g);
        page.header(lobby ? "대기실" : state.alone() ? "혼자 연습 중" : "경기 중", (lobby ? "맵  " : "")
                + state.stage().map() + (state.free() ? "     개인전" : state.formats() ? "     팀전" : ""));
        team(page, state, Side.OLIVE, -PANEL_WIDTH - 88, lobby);
        team(page, state, Side.RUST, 88, lobby);
        waiting(page, state);
        if (lobby) {
            controls(page, state);
        } else if (state.alone()) {
            button(page, "연습 끝내기", -134, 580, 268, 50, 20, false,
                    () -> ZbsClient.send(new ModMessage.Ready(false)));
        } else {
            page.write(PixelText.CARD, "이번 경기가 끝나면 들어갈 수 있습니다", 0, 596, 18, 0.5f, Theme.SILVER);
        }
    }

    /** 팀 한 칸. 누르면 그 팀으로 간다. */
    private void team(Sheet page, GameState state, Side side, int x, boolean lobby) {
        boolean free = state.free();
        int first = free && side == Side.RUST ? SEATS : 0;
        int color = free ? Theme.YELLOW : Theme.color(side);
        int left = page.guiX(x);
        int top = page.guiY(TOP);
        int wide = page.guiSize(PANEL_WIDTH);
        int tall = page.guiSize(PANEL_HEIGHT);
        boolean over = lobby && hovered(left, top, wide, tall);
        page.plate(x, TOP, PANEL_WIDTH, PANEL_HEIGHT, Theme.alpha(Theme.INK, 0.9f), over ? color : 0x60FFFFFF);
        page.image("band", x + 12, TOP + 12, 400, 44, color);
        page.write(PixelText.HEAVY, free ? "개인전" : Theme.name(side), x + 42, TOP + 25, 23, 0, Theme.INK);
        List<Member> members = state.roster().stream().filter(m -> (free || m.side() == side) && !m.watching())
                .skip(first).limit(free ? SEATS : Long.MAX_VALUE).toList();
        page.write(PixelText.HEAVY, free ? first + 1 + " - " + (first + SEATS) : members.size() + " / " + SEATS, x + 396, TOP + 20, 16, 1, Theme.INK);
        for (int i = 0; i < SEATS; i++) {
            int y = TOP + 74 + i * SEAT_HEIGHT;
            page.write(PixelText.HEAVY, "0" + (first + i + 1), x + 32, y + 22, 20, 0, i < members.size() ? color : 0x50FFFFFF);
            if (i < members.size()) {
                seat(page, state, members.get(i), x + 78, y + 22);
            } else {
                page.write(PixelText.CARD, i == members.size() && over ? "여기로 들어가기" : "빈자리", x + 78, y + 23, 17, 0,
                        i == members.size() && over ? Theme.WHITE : 0x60FFFFFF);
            }
            if (i < SEATS - 1) {
                page.fill(x + 30, y + SEAT_HEIGHT - 4, PANEL_WIDTH - 60, 1, 0x28FFFFFF);
            }
        }
        if (lobby) {
            hot(left, top, wide, tall, () -> ZbsClient.send(
                    new ModMessage.Join(free ? Wish.AUTO : side == Side.OLIVE ? Wish.OLIVE : Wish.RUST)));
        }
    }

    private static void seat(Sheet page, GameState state, Member member, int x, int y) {
        page.write(PixelText.CARD, member.name(), x, y, 22, 0, member == state.me() ? Theme.YELLOW : Theme.WHITE);
        List<ModMessage.Rank> ranks = state.ranks();
        for (int i = 0; i < ranks.size(); i++) {
            ModMessage.Rank rank = ranks.get(i);
            if (rank.name().equals(member.name())) {
                page.write(PixelText.CARD, "%d위   %d승 %d패".formatted(i + 1, rank.wins(), rank.matches() - rank.wins()),
                        x, y + 24, 15, 0, Theme.STEEL);
            }
        }
        if (state.stage().phase() == Phase.LOBBY) {
            page.write(PixelText.CARD, member.ready() ? "준비 완료" : "대기", x + 316, y + 3, 17, 1,
                    member.ready() ? Theme.YELLOW : Theme.STEEL);
        } else {
            page.write(PixelText.CARD, member.kills() + "킬 " + member.deaths() + "데스", x + 316, y + 3, 17, 1,
                    Theme.STEEL);
        }
    }

    /** 가운데. 팀을 고르지 않은 사람과 관전자. */
    private static void waiting(Sheet page, GameState state) {
        page.write(PixelText.HEAVY, state.free() ? state.roster().stream().filter(m -> !m.watching()).count() + "명"
                : "VS", 0, TOP + 20, 30, 0.5f, Theme.WHITE);
        page.cells(-33, TOP + 56, 3, 22, 24, 6, 1, Theme.YELLOW, 0);
        int y = TOP + 92;
        y = group(page, "자동 배정", state.roster().stream()
                .filter(m -> !state.free() && m.side() == null && !m.watching()).toList(), y);
        group(page, "관전", state.roster().stream().filter(Member::watching).toList(), y);
    }

    private static int group(Sheet page, String title, List<Member> members, int y) {
        if (members.isEmpty()) {
            return y;
        }
        page.write(PixelText.CARD, title, 0, y, 16, 0.5f, Theme.STEEL);
        y += 26;
        for (Member member : members) {
            page.write(PixelText.CARD, member.name(), 0, y, 18, 0.5f, member.ready() ? Theme.YELLOW : Theme.WHITE);
            y += 26;
        }
        return y + 16;
    }

    private void controls(Sheet page, GameState state) {
        Member me = state.me();
        boolean watching = me != null && me.watching();
        boolean auto = me != null && !watching && me.side() == null;
        boolean ready = me != null && me.ready();
        long left = state.stageLeft();
        int y = 562;
        button(page, state.free() ? "참가" : "자동 배정", -512, y, 196, 50, 19, auto, () -> ZbsClient.send(new ModMessage.Join(Wish.AUTO)));
        button(page, "관전", -306, y, 196, 50, 19, watching,
                () -> ZbsClient.send(new ModMessage.Join(Wish.SPECTATE)));
        if (state.formats()) {
            button(page, state.free() ? "팀전으로" : "개인전으로", -98, y, 196, 50, 19, false,
                    () -> ZbsClient.send(new ModMessage.CycleFormat()));
        }
        button(page, "맵 바꾸기", 110, y, 196, 50, 19, false, () -> ZbsClient.send(new ModMessage.CycleMap()));
        button(page, "총 쏴 보기", 316, y, 196, 50, 19, false, () -> minecraft.gui.setScreen(new GunScreen()));
        if (!watching) {
            button(page, left > 0 ? (left + 999) / 1000 + "초 뒤 시작" : ready ? "준비 완료" : state.alone() ? "혼자 시작"
                    : "준비", -134, y + 66, 268, 50, 22, ready, () -> ZbsClient.send(new ModMessage.Ready(!ready)));
        }
        if (state.alone() && !state.botLevel().isEmpty()) {
            button(page, "상대  " + state.botLevel(), 144, y + 66, 196, 50, 19, false,
                    () -> ZbsClient.send(new ModMessage.CycleBots()));
        } else if (state.fills()) {
            button(page, "빈자리 봇  " + (state.filled() ? "켬" : "끔"), 144, y + 66, 196, 50, 19, state.filled(),
                    () -> ZbsClient.send(new ModMessage.CycleFill()));
            if (state.filled()) {
                button(page, state.botLevel(), -340, y + 66, 196, 50, 19, false,
                        () -> ZbsClient.send(new ModMessage.CycleBots()));
            }
        }
        if (state.ranked()) {
            button(page, "전적", 350, y + 66, 162, 50, 19, false, () -> minecraft.gui.setScreen(new RankScreen()));
        }
        page.write(PixelText.CARD, "ESC 사격장     " + ZbsClient.moves().lobbyKey() + " 대기실     " + VERSION, 0, y + 134, 16, 0.5f,
                Theme.STEEL);
    }
}
