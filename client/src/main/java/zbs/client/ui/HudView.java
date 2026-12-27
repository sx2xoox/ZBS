package zbs.client.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import zbs.client.GameState;
import zbs.client.GunControl;
import zbs.client.ZbsClient;
import zbs.client.ui.Theme.Face;
import zbs.core.match.Side;
import zbs.core.net.ModMessage.Card;
import zbs.core.net.ModMessage.Kill;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Slot;
import zbs.core.weapon.WeaponSpec;

/** 바닐라 화면 표시를 대신한다. */
public final class HudView {

    private static final int FEED_MILLIS = 6000;
    /** 바닐라 체력 1이 이 게임의 체력 5다. */
    private static final int HEALTH_SCALE = 5;
    private static final int LOW_HEALTH = 30;

    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private HudView() {
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof CardScreen) {
            return;
        }
        LocalPlayer player = minecraft.player;
        GameState state = ZbsClient.state();
        GunControl control = ZbsClient.control();
        boolean scoped = control.scoped();
        ZbsClient.overlays().under(g, scoped);
        g.nextStratum();
        if (control.active() && !scoped && control.aimProgress() < 0.5f) {
            crosshair(g, minecraft, control);
        }
        ZbsClient.overlays().hitMarker(g);
        if (!state.inLobby()) {
            scoreboard(g, state);
        }
        if (!player.isSpectator()) {
            health(g, player);
            if (control.active()) {
                ammo(g, control);
            }
            kit(g, state);
        } else {
            watching(g, minecraft, state);
        }
        feed(g, state);
        notice(g, state);
        if (minecraft.options.keyPlayerList.isDown()) {
            roster(g, state);
        }
    }

    private static void crosshair(GuiGraphicsExtractor g, Minecraft minecraft, GunControl control) {
        double half = Math.toRadians(minecraft.gameRenderer.mainCamera().getFov() / 2);
        double gap = Math.tan(Math.toRadians(control.spread())) / Math.tan(half) * g.guiHeight() / 2;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
        pose.scale(0.5f, 0.5f);
        int from = (int) Math.round(Math.max(1.5, gap) * 2);
        for (int i = 0; i < 4; i++) {
            g.fill(from - 1, -2, from + 11, 2, 0x70000000);
            g.fill(from, -1, from + 10, 1, 0xF0F2EFE4);
            pose.rotate((float) Math.PI / 2);
        }
        g.fill(-1, -1, 1, 1, 0xF0F2EFE4);
        pose.popMatrix();
    }

    private static void scoreboard(GuiGraphicsExtractor g, GameState state) {
        var stage = state.stage();
        int x = g.guiWidth() / 2;
        g.fill(x - 62, 4, x + 62, 30, Theme.alpha(Theme.IRON, 0.88f));
        g.fill(x - 62, 4, x - 36, 30, Theme.alpha(Theme.color(Side.OLIVE), 0.85f));
        g.fill(x + 36, 4, x + 62, 30, Theme.alpha(Theme.color(Side.RUST), 0.85f));
        Theme.centered(g, Face.TITLE, String.valueOf(stage.olive()), x - 49, 11, Theme.IRON);
        Theme.centered(g, Face.TITLE, String.valueOf(stage.rust()), x + 49, 11, Theme.IRON);
        boolean gas = stage.phase() == Phase.GAS;
        Theme.centered(g, Face.TITLE, state.stageLeft() == 0 ? "-" : Theme.clock(state.stageLeft()), x, 6,
                gas ? Theme.ORANGE : Theme.PAPER);
        Theme.centered(g, Face.UI, stage.round() + "라운드", x, 20, Theme.MUTED);
        pips(g, state, Side.OLIVE, x - 62, 1);
        pips(g, state, Side.RUST, x + 62, -1);
    }

    /** 살아 있는 사람 수. */
    private static void pips(GuiGraphicsExtractor g, GameState state, Side side, int x, int step) {
        int index = 0;
        for (Member member : state.roster()) {
            if (member.side() == side && !member.watching()) {
                int left = x + step * index++ * 9 - (step < 0 ? 7 : 0);
                g.fill(left, 32, left + 7, 35, member.alive() ? Theme.color(side) : 0x90262925);
            }
        }
    }

    private static void health(GuiGraphicsExtractor g, LocalPlayer player) {
        int health = (int) Math.ceil(player.getHealth() * HEALTH_SCALE - 0.01);
        int max = Math.round(player.getMaxHealth() * HEALTH_SCALE);
        int y = g.guiHeight() - 38;
        int color = health <= LOW_HEALTH ? 0xFFD9482B : Theme.PAPER;
        Theme.plate(g, 10, y, 104, 28, health <= LOW_HEALTH ? 0xFFD9482B : Theme.OLIVE);
        Theme.text(g, Face.NUMBER, String.valueOf(health), 18, y + 4, color);
        Theme.right(g, Face.UI, "체력", 108, y + 5, Theme.MUTED);
        g.fill(74, y + 18, 108, y + 21, Theme.IRON_LIGHT);
        g.fill(74, y + 18, 74 + Math.round(34f * health / Math.max(1, max)), y + 21, color);
    }

    private static void ammo(GuiGraphicsExtractor g, GunControl control) {
        WeaponSpec spec = control.spec();
        int right = g.guiWidth() - 10;
        int y = g.guiHeight() - 38;
        int left = control.roundsLeft();
        boolean low = left * 4 <= spec.magazine();
        String size = "/" + spec.magazine();
        int small = Theme.width(Face.UI, size);
        int w = Theme.width(Face.UI, spec.name()) + small + Theme.width(Face.NUMBER, String.valueOf(spec.magazine())) + 26;
        g.fill(right - w, y, right, y + 28, Theme.alpha(Theme.IRON, 0.88f));
        g.fill(right - 2, y, right, y + 28, Theme.OLIVE);
        Theme.right(g, Face.UI, size, right - 8, y + 17, Theme.MUTED);
        Theme.right(g, Face.NUMBER, String.valueOf(left), right - 10 - small, y + 4, low ? Theme.ORANGE : Theme.PAPER);
        Theme.text(g, Face.UI, spec.name(), right - w + 7, y + 5, Theme.PAPER);
        double reload = control.reloadProgress();
        if (reload > 0) {
            int x = g.guiWidth() / 2;
            int bar = g.guiHeight() / 2 + 22;
            g.fill(x - 24, bar, x + 24, bar + 2, 0xB0262925);
            g.fill(x - 24, bar, x - 24 + (int) (48 * reload), bar + 2, Theme.ORANGE);
        }
        Theme.text(g, Face.UI, reload > 0 ? "장전 중" : left == 0 ? "장전 "
                + ZbsClient.moves().reloadKey() : "",
                right - w + 7, y + 17, Theme.ORANGE);
    }

    /** 가진 증강. 누르는 것은 키와 남은 횟수를 함께 보인다. */
    private static void kit(GuiGraphicsExtractor g, GameState state) {
        int right = g.guiWidth() - 10;
        int y = g.guiHeight() - 54;
        for (Slot slot : state.kit()) {
            Card card = state.card(slot.id());
            if (card == null) {
                continue;
            }
            String key = ZbsClient.moves().key(slot.id());
            boolean spent = slot.charges() == 0;
            long wait = state.cooldownLeft(slot.id());
            int name = Theme.width(Face.UI, card.name());
            int color = spent || wait > 0 ? Theme.MUTED : key.isEmpty() ? 0xFFC4C5B8 : Theme.PAPER;
            g.fill(right - name - 12, y - 2, right, y + 10, Theme.alpha(Theme.IRON, 0.7f));
            g.fill(right - 2, y - 2, right, y + 10, Theme.color(card.tier()));
            Theme.right(g, Face.UI, card.name(), right - 6, y + 1, color);
            if (!key.isEmpty()) {
                String mark = wait > 0 ? (wait + 999) / 1000 + "초" : slot.charges() > 1 ? key + " ×" + slot.charges() : key;
                int w = Theme.width(Face.UI, mark) + 8;
                g.fill(right - name - 14 - w, y - 2, right - name - 14, y + 10,
                        spent || wait > 0 ? Theme.IRON_LIGHT : Theme.ORANGE);
                Theme.text(g, Face.UI, mark, right - name - 10 - w, y + 1, spent || wait > 0 ? Theme.MUTED : Theme.IRON);
            }
            y -= 14;
        }
    }

    private static void watching(GuiGraphicsExtractor g, Minecraft minecraft, GameState state) {
        if (state.inLobby()) {
            return;
        }
        var target = minecraft.getCameraEntity();
        String line = target == null || target == minecraft.player ? "관전 중" : target.getName().getString() + " 관전 중";
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() - 34;
        Theme.centered(g, Face.TITLE, line, x, y, Theme.PAPER);
        Theme.centered(g, Face.UI, minecraft.options.keyShift.getTranslatedKeyMessage().getString() + "로 다음 사람", x,
                y + 17, Theme.MUTED);
    }

    /** 킬러 [총] 사망자. */
    private static void feed(GuiGraphicsExtractor g, GameState state) {
        int y = 6;
        long now = System.nanoTime() / 1_000_000;
        for (GameState.Shown shown : state.feed()) {
            float left = 1 - (now - shown.at()) / (float) FEED_MILLIS;
            if (left <= 0) {
                break;
            }
            float alpha = Math.min(1, left * 6);
            Kill kill = shown.kill();
            var gun = state.gun(kill.gun());
            String how = (gun == null ? kill.cause() : gun.name()) + (kill.head() ? " 헤드샷" : "");
            int icon = gun == null ? 0 : 20;
            int killer = Theme.width(Face.UI, kill.killer());
            int middle = Theme.width(Face.UI, how) + icon;
            int victim = Theme.width(Face.UI, kill.victim());
            int x = g.guiWidth() - 10 - killer - middle - victim - 24;
            g.fill(x - 6, y, g.guiWidth() - 8, y + 15, Theme.alpha(Theme.IRON, 0.85f * alpha));
            Theme.text(g, Face.UI, kill.killer(), x, y + 4, Theme.alpha(Theme.color(kill.killerSide()), alpha));
            x += killer + 8;
            if (gun != null && alpha > 0.5f) {
                g.item(icon(kill.gun()), x, y - 1);
            }
            Theme.text(g, Face.UI, how, x + icon, y + 4, Theme.alpha(kill.head() ? Theme.ORANGE : Theme.PAPER, alpha));
            Theme.text(g, Face.UI, kill.victim(), x + middle + 8, y + 4,
                    Theme.alpha(Theme.color(kill.victimSide()), alpha));
            y += 17;
        }
    }

    private static ItemStack icon(String gun) {
        return ICONS.computeIfAbsent(gun, id -> {
            ItemStack stack = new ItemStack(Items.IRON_NUGGET);
            stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("zbs", id));
            return stack;
        });
    }

    private static void notice(GuiGraphicsExtractor g, GameState state) {
        var stage = state.stage();
        int x = g.guiWidth() / 2;
        switch (stage.phase()) {
            case LOBBY -> {
                String line = state.stageLeft() > 0 ? (state.stageLeft() + 999) / 1000 + "초 뒤 시작"
                        : ZbsClient.moves().lobbyKey() + " 팀 선택과 준비";
                Theme.centered(g, Face.UI, line, x, 12, Theme.PAPER);
            }
            case READY -> {
                Theme.centered(g, Face.TITLE, stage.note(), x, 44, Theme.PAPER);
                Theme.centered(g, Face.NUMBER, String.valueOf((state.stageLeft() + 999) / 1000), x, 62, Theme.ORANGE);
            }
            case ROUND_END, GAS -> Theme.centered(g, Face.TITLE, stage.note(), x, 44, Theme.PAPER);
            default -> {
            }
        }
    }

    /** TAB. 누가 어떤 증강을 가졌는지 본다. */
    private static void roster(GuiGraphicsExtractor g, GameState state) {
        int w = 380;
        int x = (g.guiWidth() - w) / 2;
        int y = 52;
        g.nextStratum();
        for (Side side : new Side[] {Side.OLIVE, Side.RUST, null}) {
            List<Member> members = state.roster().stream().filter(m -> m.side() == side).toList();
            for (Member member : members) {
                String augments = String.join(", ", member.augments().stream().map(state::card)
                        .filter(java.util.Objects::nonNull).map(Card::name).toList());
                int lines = Math.max(1, Minecraft.getInstance().font.split(net.minecraft.network.chat.Component
                        .literal(augments), w - 160).size());
                int h = 8 + lines * 12;
                g.fill(x, y, x + w, y + h, Theme.alpha(Theme.IRON, 0.94f));
                g.fill(x, y, x + 3, y + h, Theme.color(side));
                Theme.text(g, Face.UI, member.name(), x + 10, y + 6, member.alive() ? Theme.PAPER : Theme.MUTED);
                Theme.right(g, Face.UI, member.kills() + " / " + member.deaths(), x + 142, y + 6, Theme.MUTED);
                Theme.wrapped(g, augments, x + 152, y + 5, w - 160, 0xFFC4C5B8);
                y += h + 2;
            }
        }
    }
}
