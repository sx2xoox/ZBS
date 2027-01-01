package zbs.client.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import zbs.client.GameState;
import zbs.client.GunControl;
import zbs.client.ZbsClient;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;
import zbs.core.net.ModMessage.Kill;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Slot;
import zbs.core.weapon.WeaponSpec;

/** 바닐라 화면 표시를 대신한다. */
public final class HudView {

    /** 이보다 많이 드는 총은 한 발을 한 칸으로 나누지 않고 이어진 막대로 보인다. */
    private static final int MOST_CELLS = 15;
    private static final int FEED_MILLIS = 6000;
    /** 바닐라 체력 1이 이 게임의 체력 5다. */
    private static final int HEALTH_SCALE = 5;
    private static final int KIT_ROW = 6;
    private static final int DOWNED_MILLIS = 1900;
    private static final int FALLEN_MILLIS = 8000;

    private HudView() {
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof Panel) {
            return;
        }
        LocalPlayer player = minecraft.player;
        GameState state = ZbsClient.state();
        GunControl control = ZbsClient.control();
        boolean armed = control.active() && !player.isSpectator();
        ZbsClient.overlays().under(g, armed ? control.aimProgress() : 0);
        g.nextStratum();
        if (armed) {
            SightView.draw(g, control);
        }
        // 샷건은 한가운데 붉은 X가 그 일을 한다.
        if (!armed || !control.spec().id().startsWith("s12")) {
            ZbsClient.overlays().hitMarker(g);
        }
        if (!state.inLobby()) {
            scoreboard(g, state);
        }
        if (!player.isSpectator()) {
            health(g, player);
            if (control.active()) {
                ammo(g, control);
            }
            ZbsClient.overlays().strikes(g, player.getYRot());
            kit(g, state);
        } else {
            watching(g, minecraft, state);
            fallen(g, state);
        }
        downed(g, state);
        feed(g, state);
        // 명단이 같은 자리에 뜬다.
        if (minecraft.options.keyPlayerList.isDown()) {
            roster(g, state);
        } else {
            notice(g, state);
        }
    }

    // ── 위 가운데

    private static void scoreboard(GuiGraphicsExtractor g, GameState state) {
        var stage = state.stage();
        Sheet top = Sheet.at(g, 0.5f, 0);
        boolean gas = stage.phase() == Phase.GAS;
        top.image("hud-score", -280, 16, 560, 68, Theme.CHARCOAL);
        top.fill(-34, 16, 68, 3, gas ? Theme.VERMILION : Theme.SIGNAL);
        top.write(PixelText.CARD, "ROUND %02d".formatted(stage.round()), 0, 27, 14, 0.5f, Theme.STEEL);
        top.write(PixelText.HEAVY, state.stageLeft() == 0 ? "-" : Theme.clock(state.stageLeft()), 0, 45, 34, 0.5f,
                gas ? Theme.VERMILION : Theme.PAPER);
        team(top, state, Side.OLIVE, stage.olive(), -1);
        team(top, state, Side.RUST, stage.rust(), 1);
    }

    /** 점수와 살아 있는 사람. 쓰러진 사람은 빈 자리로 남는다. */
    private static void team(Sheet top, GameState state, Side side, int score, int way) {
        int color = Theme.color(side);
        top.fill(way * 76 - 1, 26, 2, 38, 0x30F4F4F0);
        top.write(PixelText.HEAVY, String.valueOf(score), way * 108, 31, 38, 0.5f, color);
        if (state.free() && side == Side.RUST) {
            // 상대가 일곱까지 늘어나므로 남은 수만 적는다.
            long left = state.roster().stream().filter(m -> m.side() == side && !m.watching() && m.alive()).count();
            top.image("hud-person", way * 146 - 8, 35, 16, 20, color);
            top.write(PixelText.HEAVY, String.valueOf(left), way * 166, 36, 24, 0, color);
            return;
        }
        int index = 0;
        for (Member member : state.roster()) {
            if (member.side() == side && !member.watching()) {
                float x = way * (152 + 24 * index++) - 8;
                top.image("hud-person", x, 35, 16, 20, member.alive() ? color : Theme.HOLLOW);
            }
        }
    }

    private static void waiting(GuiGraphicsExtractor g, GameState state) {
        Sheet top = Sheet.at(g, 0.5f, 0);
        boolean soon = state.stageLeft() > 0;
        top.image("hud-tag", -125, 16, 250, 40, Theme.CHARCOAL);
        top.image("hud-tag-head", -125, 16, 82, 40, soon ? Theme.VERMILION : Theme.SIGNAL);
        top.write(PixelText.HEAVY, soon ? "START" : "WAIT", -84, 29, 18, 0.5f, soon ? Theme.PAPER : Theme.INK);
        top.write(PixelText.CARD, soon ? (state.stageLeft() + 999) / 1000 + "초 뒤 시작" : "사격장", soon ? 32 : 12, 28,
                18, 0.5f, Theme.PAPER);
        if (!soon) {
            // 대기실을 여는 키
            top.image("plate-30x24", 72, 24, 30, 24, 0x40F4F4F0);
            top.write(PixelText.HEAVY, ZbsClient.moves().lobbyKey(), 87, 30, 16, 0.5f, Theme.PAPER);
        }
    }

    // ── 왼쪽 아래

    private static void health(GuiGraphicsExtractor g, LocalPlayer player) {
        int health = (int) Math.ceil(player.getHealth() * HEALTH_SCALE - 0.01);
        int max = Math.max(1, Math.round(player.getMaxHealth() * HEALTH_SCALE));
        double left = (double) health / max;
        int color = left <= 0.25 ? Theme.VERMILION : left <= 0.5 ? Theme.SIGNAL : Theme.PAPER;
        Sheet corner = Sheet.at(g, 0, 1);
        corner.image("hud-health", 28, -124, 320, 96, Theme.CHARCOAL);
        corner.fill(28, -100, 4, 72, left <= 0.25 ? Theme.VERMILION : Theme.SIGNAL);
        corner.write(PixelText.HEAVY, String.valueOf(health), 50, -108, 58, 0, color);
        float wide = corner.width(PixelText.HEAVY, String.valueOf(health), 58);
        corner.write(PixelText.CARD, "/ " + max, 60 + wide, -84, 20, 0, Theme.STEEL);
        corner.write(PixelText.HEAVY, "HP", 328, -108, 18, 1, Theme.STEEL);
        cells(corner, 50, -50, 20, 278, 8, left, color);
    }

    /** 얇은 칸 게이지. */
    private static void cells(Sheet sheet, float x, float y, int count, float width, int height, double filled,
                              int color) {
        float step = width / count;
        for (int i = 0; i < count; i++) {
            sheet.fill(x + i * step, y, Math.round(step - 3), height, i < Math.ceil(filled * count - 1e-6) ? color
                    : Theme.HOLLOW);
        }
    }

    /** 가진 증강. 누르는 것은 키를, 기다리는 중이면 남은 초를 보인다. */
    private static void kit(GuiGraphicsExtractor g, GameState state) {
        Sheet corner = Sheet.at(g, 0, 1);
        int index = 0;
        for (Slot slot : state.kit()) {
            Card card = state.card(slot.id());
            if (card == null) {
                continue;
            }
            float x = 28 + index % KIT_ROW * 54;
            float y = -180 - index / KIT_ROW * 54;
            index++;
            String key = ZbsClient.moves().key(slot.id());
            long wait = state.cooldownLeft(slot.id());
            boolean off = slot.charges() == 0 || wait > 0;
            int tier = switch (card.tier()) {
                case SILVER -> Theme.SILVER;
                case GOLD -> Theme.SIGNAL;
                case PRISM -> Theme.VERMILION;
            };
            corner.image("hud-tile", x, y, 48, 48, Theme.CHARCOAL);
            corner.image("hud-tile-line", x, y, 48, 48, off ? Theme.alpha(tier, 0.4f) : tier);
            corner.image(slot.id(), x + 4, y + 7, 40, 34, off ? 0x50F4F4F0 : Theme.PAPER);
            if (wait > 0) {
                corner.write(PixelText.HEAVY, String.valueOf((wait + 999) / 1000), x + 24, y + 15, 24, 0.5f, Theme.PAPER);
            }
            if (!key.isEmpty()) {
                corner.fill(x + 30, y - 6, 18, 17, off ? Theme.SLATE : Theme.SIGNAL);
                corner.write(PixelText.HEAVY, key, x + 39, y - 3, 15, 0.5f, off ? Theme.STEEL : Theme.INK);
            }
            if (slot.charges() > 1) {
                corner.write(PixelText.HEAVY, "×" + slot.charges(), x + 5, y + 32, 15, 0, Theme.PAPER);
            }
        }
    }

    // ── 오른쪽 아래

    private static void ammo(GuiGraphicsExtractor g, GunControl control) {
        WeaponSpec spec = control.spec();
        Sheet corner = Sheet.at(g, 1, 1);
        int left = control.roundsLeft();
        double reload = control.reloadProgress();
        boolean low = left * 4 <= spec.magazine() && spec.magazine() > 1;
        int color = left == 0 || control.lastRound() ? Theme.VERMILION : low ? Theme.SIGNAL : Theme.PAPER;
        // 총이 바로 뒤를 지나가므로 다른 판보다 짙게 깔아 흰 총 위에서도 숫자가 읽히게 한다.
        corner.image("hud-ammo", -380, -140, 352, 112, 0xE4121417);
        corner.fill(-32, -140, 4, 84, left == 0 || control.lastRound() ? Theme.VERMILION : Theme.SIGNAL);
        corner.write(PixelText.HEAVY, String.valueOf(left), -358, -118, 64, 0, color);
        float wide = corner.width(PixelText.HEAVY, String.valueOf(left), 64);
        corner.write(PixelText.CARD, "/ " + spec.magazine(), -350 + wide, -90, 20, 0, Theme.STEEL);
        corner.image("gun-" + spec.id(), -212, -132, 168, 56, Theme.PAPER);
        boolean ask = left == 0 && reload == 0;
        corner.write(PixelText.CARD, ask ? ZbsClient.moves().reloadKey() + " 장전" : spec.name(), -44, -68, 17, 1,
                ask ? Theme.VERMILION : Theme.SILVER);
        if (reload > 0) {
            solid(g, corner, reload, Theme.SIGNAL);
        } else if (spec.magazine() > MOST_CELLS) {
            solid(g, corner, (double) left / spec.magazine(), color);
        } else {
            cells(corner, -358, -44, spec.magazine(), 300, 6, (double) left / spec.magazine(), color);
        }
    }

    /** 끊기지 않는 탄약 막대. */
    private static void solid(GuiGraphicsExtractor g, Sheet corner, double filled, int color) {
        corner.fill(-358, -44, 300, 6, Theme.HOLLOW);
        corner.push(-358, -44);
        g.pose().scale((float) Math.clamp(filled, 0, 1), 1);
        g.fill(0, 0, 300, 6, color);
        corner.pop();
    }

    // ── 나머지

    private static void watching(GuiGraphicsExtractor g, Minecraft minecraft, GameState state) {
        if (state.inLobby()) {
            return;
        }
        var target = minecraft.getCameraEntity();
        String line = target == null || target == minecraft.player ? "관전 중" : target.getName().getString() + " 관전 중";
        Sheet low = Sheet.at(g, 0.5f, 1);
        low.image("hud-watch", -210, -104, 420, 76, Theme.CHARCOAL);
        low.fill(-210, -88, 4, 60, Theme.SIGNAL);
        low.write(PixelText.HEAVY, line, 0, -90, 26, 0.5f, Theme.PAPER);
        low.write(PixelText.CARD, minecraft.options.keyShift.getTranslatedKeyMessage().getString() + "로 다음 사람", 0, -54,
                16, 0.5f, Theme.STEEL);
    }

    /** 내가 방금 쓰러뜨린 상대. 조준경을 가리지 않게 그 아래에 잠깐 뜬다. */
    private static void downed(GuiGraphicsExtractor g, GameState state) {
        GameState.Shown last = state.lastKill();
        long age = last == null ? DOWNED_MILLIS : System.nanoTime() / 1_000_000 - last.at();
        if (age >= DOWNED_MILLIS) {
            return;
        }
        float alpha = Math.min(1, (DOWNED_MILLIS - age) / 350f);
        // 나타날 때 살짝 내려앉는다.
        float drop = Math.max(0, 1 - age / 120f) * -10;
        Sheet middle = Sheet.at(g, 0.5f, 0.5f);
        String name = last.kill().victim();
        String count = state.streak() > 1 ? state.streak() + "명째" : last.kill().head() ? "머리" : "";
        float wide = middle.width(PixelText.HEAVY, name, 20) + 8;
        float done = middle.width(PixelText.CARD, "처치", 17);
        float tail = count.isEmpty() ? 0 : middle.width(PixelText.CARD, count, 17) + 14;
        float all = wide + done + tail;
        // 판은 20칸 간격으로 준비되어 있다.
        int plate = Math.clamp((int) Math.ceil((all + 40) / 20) * 20, 80, 640);
        float y = 236 + drop;
        float x = -all / 2;
        middle.image("hud-row-" + plate, -plate / 2f, y, plate, 30, Theme.alpha(Theme.CHARCOAL, alpha));
        middle.fill(-plate / 2f, y + 9, 3, 21, Theme.alpha(Theme.VERMILION, alpha));
        middle.write(PixelText.HEAVY, name, x, y + 8, 20, 0, Theme.alpha(Theme.color(last.kill().victimSide()), alpha));
        middle.write(PixelText.CARD, "처치", x + wide, y + 9, 17, 0, Theme.alpha(Theme.PAPER, alpha));
        if (!count.isEmpty()) {
            middle.write(PixelText.CARD, count, x + wide + done + 14, y + 9, 17, 0, Theme.alpha(Theme.SIGNAL, alpha));
        }
    }

    /** 나를 쓰러뜨린 상대. */
    private static void fallen(GuiGraphicsExtractor g, GameState state) {
        ModMessage.Death death = state.death(FALLEN_MILLIS);
        if (death == null) {
            return;
        }
        float alpha = Math.min(1, Math.min(state.deathAge() / 160f, (FALLEN_MILLIS - state.deathAge()) / 400f));
        Sheet low = Sheet.at(g, 0.5f, 1);
        int steel = Theme.alpha(Theme.STEEL, alpha);
        int paper = Theme.alpha(Theme.PAPER, alpha);
        if (death.killer().isEmpty()) {
            low.image("hud-note", -260, -176, 520, 56, Theme.alpha(Theme.CHARCOAL, alpha));
            low.fill(-260, -162, 4, 42, Theme.alpha(Theme.VERMILION, alpha));
            low.write(PixelText.HEAVY, death.cause().equals("자기장") ? "자기장에 쓰러졌습니다" : "쓰러졌습니다", 0, -159, 28,
                    0.5f, paper);
            return;
        }
        int y = -296;
        low.image("hud-fallen", -260, y, 520, 176, Theme.alpha(0xE4121417, alpha));
        low.fill(-260, y + 18, 4, 158, Theme.alpha(Theme.VERMILION, alpha));
        low.write(PixelText.CARD, "나를 쓰러뜨린 상대", -234, y + 20, 16, 0, steel);
        low.write(PixelText.HEAVY, death.killer(), -234, y + 44, 32, 0, Theme.alpha(Theme.color(death.side()), alpha));
        var gun = state.gun(death.gun());
        String how = (gun == null ? death.cause() : gun.name()) + " · " + death.distance() + "m"
                + (death.head() ? " · 머리" : "");
        low.write(PixelText.CARD, how, -234, y + 82, 17, 0, paper);
        if (gun != null) {
            low.image("gun-" + death.gun(), 68, y + 18, 168, 56, paper);
        }
        int index = 0;
        for (String id : death.augments()) {
            if (state.card(id) != null && index < 6) {
                low.image(id, 236 - 32 * ++index, y + 78, 28, 24, Theme.alpha(Theme.SILVER, alpha));
            }
        }
        low.fill(-234, y + 112, 470, 1, Theme.alpha(0x30F4F4F0, alpha));
        figure(low, "받은 피해", death.received(), -234, y, steel, paper);
        figure(low, "준 피해", death.given(), -70, y, steel, paper);
        figure(low, "상대에게 남은 체력", death.health(), 84, y, steel, Theme.alpha(Theme.VERMILION, alpha));
    }

    private static void figure(Sheet sheet, String label, int value, float x, int y, int dim, int color) {
        sheet.write(PixelText.CARD, label, x, y + 122, 16, 0, dim);
        sheet.write(PixelText.HEAVY, String.valueOf(value), x, y + 146, 26, 0, color);
    }

    /** 킬러 [총] 사망자. */
    private static void feed(GuiGraphicsExtractor g, GameState state) {
        Sheet corner = Sheet.at(g, 1, 0);
        float y = 20;
        long now = System.nanoTime() / 1_000_000;
        for (GameState.Shown shown : state.feed()) {
            float left = 1 - (now - shown.at()) / (float) FEED_MILLIS;
            if (left <= 0) {
                break;
            }
            float alpha = Math.min(1, left * 6);
            Kill kill = shown.kill();
            var gun = state.gun(kill.gun());
            String how = gun == null ? kill.cause() : "";
            float middle = gun == null ? corner.width(PixelText.CARD, how, 16) : 66;
            float victim = corner.width(PixelText.CARD, kill.victim(), 17);
            float killer = corner.width(PixelText.CARD, kill.killer(), 17);
            float need = victim + killer + middle + 66 + (kill.head() ? 22 : 0);
            // 판은 20칸 간격으로 준비되어 있다.
            int wide = Math.clamp((int) Math.ceil(need / 20) * 20, 180, 640);
            corner.image("hud-row-" + wide, -28 - wide, y, wide, 30, Theme.alpha(Theme.CHARCOAL, alpha));
            corner.fill(-31, y, 3, 21, Theme.alpha(kill.head() ? Theme.VERMILION : Theme.SIGNAL, alpha));
            float x = -44;
            corner.write(PixelText.CARD, kill.victim(), x, y + 9, 17, 1, Theme.alpha(Theme.color(kill.victimSide()), alpha));
            x -= victim + 14;
            if (kill.head()) {
                // 머리를 맞히면 붉은 X
                for (int turn = -45; turn <= 45; turn += 90) {
                    corner.spin("sight-stroke", x - 6, y + 15, 28, 8, turn, 0.62f, Theme.alpha(Theme.VERMILION, alpha));
                }
                x -= 22;
            }
            if (gun == null) {
                corner.write(PixelText.CARD, how, x, y + 9, 16, 1, Theme.alpha(Theme.SILVER, alpha));
            } else {
                corner.image("gun-" + kill.gun(), x - 66, y + 4, 66, 22, Theme.alpha(Theme.PAPER, alpha));
            }
            x -= middle + 14;
            corner.write(PixelText.CARD, kill.killer(), x, y + 9, 17, 1, Theme.alpha(Theme.color(kill.killerSide()), alpha));
            y += 34;
        }
    }

    private static void notice(GuiGraphicsExtractor g, GameState state) {
        var stage = state.stage();
        Sheet top = Sheet.at(g, 0.5f, 0);
        switch (stage.phase()) {
            case LOBBY -> waiting(g, state);
            case READY -> {
                note(top, stage.note(), Theme.SIGNAL);
                top.image("hud-count", -52, 176, 104, 88, Theme.CHARCOAL);
                top.write(PixelText.HEAVY, String.valueOf((state.stageLeft() + 999) / 1000), 0, 197, 64, 0.5f,
                        Theme.SIGNAL);
            }
            case ROUND_END -> note(top, stage.note(), Theme.SIGNAL);
            case GAS -> {
                double beyond = ZbsClient.barrier().beyond(Minecraft.getInstance().player.position());
                note(top, beyond > 0 ? "자기장 밖  안전 구역까지 %dm".formatted((int) Math.ceil(beyond)) : stage.note(),
                        Theme.VERMILION);
            }
            default -> {
            }
        }
    }

    /** 서버가 보낸 한 줄. 사격장에서는 방금 준 피해다. */
    public static void message(GuiGraphicsExtractor g, String text, float alpha) {
        Sheet low = Sheet.at(g, 0.5f, 1);
        int wide = Math.clamp((int) Math.ceil((low.width(PixelText.HEAVY, text, 20) + 44) / 20) * 20, 80, 640);
        low.image("hud-row-" + wide, -wide / 2f, -124, wide, 30, Theme.alpha(Theme.CHARCOAL, alpha));
        low.fill(-wide / 2f, -115, 3, 21, Theme.alpha(Theme.SIGNAL, alpha));
        low.write(PixelText.HEAVY, text, 0, -116, 20, 0.5f, Theme.alpha(Theme.PAPER, alpha));
    }

    private static void note(Sheet top, String text, int accent) {
        if (!text.isEmpty()) {
            top.image("hud-note", -260, 108, 520, 56, Theme.CHARCOAL);
            top.fill(-260, 122, 4, 42, accent);
            top.write(PixelText.HEAVY, text, 0, 125, 30, 0.5f, Theme.PAPER);
        }
    }

    /** TAB. 누가 어떤 증강을 가졌는지 본다. */
    private static void roster(GuiGraphicsExtractor g, GameState state) {
        g.nextStratum();
        Sheet top = Sheet.at(g, 0.5f, 0);
        int w = 860;
        int x = -w / 2;
        int y = 108;
        for (Side side : new Side[] {Side.OLIVE, Side.RUST, null}) {
            for (Member member : state.roster()) {
                if (member.side() != side) {
                    continue;
                }
                String augments = String.join(", ", member.augments().stream().map(state::card)
                        .filter(java.util.Objects::nonNull).map(Card::name).toList());
                int lines = Math.max(1, (int) Math.ceil(top.width(PixelText.CARD, augments, 16) / (w - 330)));
                int h = 22 + lines * 24;
                top.fill(x, y, w, h, Theme.CHARCOAL);
                top.fill(x, y, 4, h, Theme.color(side));
                top.write(PixelText.CARD, member.name(), x + 24, y + 16, 19, 0,
                        member.alive() ? Theme.WHITE : Theme.STEEL);
                for (var score : state.scores()) {
                    if (score.player().equals(member.name())) {
                        top.write(PixelText.CARD, score.wins() + "승", x + 218, y + 17, 17, 1, Theme.SIGNAL);
                    }
                }
                top.write(PixelText.CARD, member.kills() + " / " + member.deaths(), x + 284, y + 17, 17, 1, Theme.SILVER);
                top.paragraph(augments, x + 312, y + 17, w - 330, 16, lines + 1, 24, Theme.SILVER);
                y += h + 4;
            }
        }
    }
}
