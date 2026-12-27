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
        if (minecraft.gui.screen() instanceof Panel) {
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
            g.fill(from, -1, from + 10, 1, 0xF0EDEDEF);
            pose.rotate((float) Math.PI / 2);
        }
        g.fill(-1, -1, 1, 1, 0xF0EDEDEF);
        pose.popMatrix();
    }

    private static void scoreboard(GuiGraphicsExtractor g, GameState state) {
        var stage = state.stage();
        Sheet top = Sheet.at(g, 0.5f, 0);
        boolean gas = stage.phase() == Phase.GAS;
        top.bare(PixelText.HEAVY, state.stageLeft() == 0 ? "-" : Theme.clock(state.stageLeft()), 0, 24, 32, 0.5f,
                gas ? Theme.RED : Theme.WHITE);
        top.bare(PixelText.CARD, "ROUND %02d".formatted(stage.round()), 0, 58, 14, 0.5f, Theme.SILVER);
        team(top, state, Side.OLIVE, stage.olive(), -1);
        team(top, state, Side.RUST, stage.rust(), 1);
    }

    /** 점수와 살아 있는 사람 수. */
    private static void team(Sheet top, GameState state, Side side, int score, int way) {
        int color = Theme.color(side);
        top.bare(PixelText.HEAVY, String.valueOf(score), way * 92, 22, 38, 0.5f, color);
        int index = 0;
        for (Member member : state.roster()) {
            if (member.side() == side && !member.watching()) {
                float x = way * (128 + 22 * index++) - 11;
                top.image("slash", x, 34, 22, 9, member.alive() ? color : 0x66101013);
            }
        }
    }

    private static void health(GuiGraphicsExtractor g, LocalPlayer player) {
        int health = (int) Math.ceil(player.getHealth() * HEALTH_SCALE - 0.01);
        int max = Math.round(player.getMaxHealth() * HEALTH_SCALE);
        boolean low = health <= LOW_HEALTH;
        int color = low ? Theme.RED : Theme.WHITE;
        Sheet corner = Sheet.at(g, 0, 1);
        // 십자
        corner.fill(45, -83, 6, 18, 0x80000000);
        corner.fill(39, -77, 18, 6, 0x80000000);
        corner.fill(44, -84, 6, 18, color);
        corner.fill(38, -78, 18, 6, color);
        corner.bare(PixelText.HEAVY, String.valueOf(health), 68, -94, 52, 0, color);
        corner.cells(36, -43, 10, 21, 24, 9, (double) health / Math.max(1, max), color, 0x58101013);
    }

    private static void ammo(GuiGraphicsExtractor g, GunControl control) {
        WeaponSpec spec = control.spec();
        Sheet corner = Sheet.at(g, 1, 1);
        int left = control.roundsLeft();
        double reload = control.reloadProgress();
        boolean low = left * 4 <= spec.magazine();
        String size = "/ " + spec.magazine();
        float small = corner.width(PixelText.CARD, size, 22);
        corner.bare(PixelText.CARD, spec.name(), -38, -122, 20, 1, Theme.WHITE);
        corner.bare(PixelText.CARD, size, -38, -72, 22, 1, Theme.SILVER);
        corner.bare(PixelText.HEAVY, String.valueOf(left), -48 - small, -94, 52, 1, low ? Theme.YELLOW : Theme.WHITE);
        double filled = reload > 0 ? reload : (double) left / spec.magazine();
        corner.cells(-249, -43, 10, 21, 24, 9, filled, reload > 0 || low ? Theme.YELLOW : Theme.WHITE, 0x58101013);
        if (reload > 0 || left == 0) {
            Sheet middle = Sheet.at(g, 0.5f, 0.5f);
            middle.bare(PixelText.CARD, reload > 0 ? "장전 중" : ZbsClient.moves().reloadKey() + " 장전", 0, 50, 18, 0.5f,
                    Theme.YELLOW);
            if (reload > 0) {
                middle.cells(-54, 74, 6, 17, 20, 7, reload, Theme.YELLOW, 0x58101013);
            }
        }
    }

    /** 가진 증강. 누르는 것은 키와 남은 횟수를 함께 보인다. */
    private static void kit(GuiGraphicsExtractor g, GameState state) {
        Sheet corner = Sheet.at(g, 1, 1);
        int y = -164;
        for (Slot slot : state.kit()) {
            Card card = state.card(slot.id());
            if (card == null) {
                continue;
            }
            String key = ZbsClient.moves().key(slot.id());
            long wait = state.cooldownLeft(slot.id());
            boolean off = slot.charges() == 0 || wait > 0;
            corner.fill(-41, y - 3, 3, 20, Theme.color(card.tier()));
            corner.bare(PixelText.CARD, card.name(), -50, y, 17, 1, off ? 0xA0CFD4D7 : Theme.WHITE);
            if (!key.isEmpty()) {
                float x = -62 - corner.width(PixelText.CARD, card.name(), 17) - 30;
                corner.image("plate-30x24", x, y - 5, 30, 24, off ? 0x80101013 : Theme.YELLOW);
                corner.write(PixelText.HEAVY, wait > 0 ? String.valueOf((wait + 999) / 1000) : key, x + 15, y + 1, 16,
                        0.5f, off ? Theme.STEEL : Theme.INK);
                if (slot.charges() > 1) {
                    corner.bare(PixelText.CARD, "×" + slot.charges(), x - 6, y, 16, 1, Theme.WHITE);
                }
            }
            y -= 30;
        }
    }

    private static void watching(GuiGraphicsExtractor g, Minecraft minecraft, GameState state) {
        if (state.inLobby()) {
            return;
        }
        var target = minecraft.getCameraEntity();
        String line = target == null || target == minecraft.player ? "관전 중" : target.getName().getString() + " 관전 중";
        Sheet low = Sheet.at(g, 0.5f, 1);
        low.bare(PixelText.HEAVY, line, 0, -78, 26, 0.5f, Theme.WHITE);
        low.bare(PixelText.CARD, minecraft.options.keyShift.getTranslatedKeyMessage().getString() + "로 다음 사람", 0, -44,
                16, 0.5f, Theme.SILVER);
    }

    /** 킬러 [총] 사망자. */
    private static void feed(GuiGraphicsExtractor g, GameState state) {
        Sheet corner = Sheet.at(g, 1, 0);
        float y = 34;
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
            float x = -38;
            corner.bare(PixelText.CARD, kill.victim(), x, y, 18, 1, Theme.alpha(Theme.color(kill.victimSide()), alpha));
            x -= corner.width(PixelText.CARD, kill.victim(), 18) + 14;
            corner.bare(PixelText.CARD, how, x, y + 1, 16, 1, Theme.alpha(kill.head() ? Theme.YELLOW : Theme.SILVER,
                    alpha));
            x -= corner.width(PixelText.CARD, how, 16) + 8;
            if (gun != null && alpha > 0.5f) {
                corner.push(x - 32, y - 10);
                g.pose().scale(2, 2);
                g.item(icon(kill.gun()), 0, 0);
                corner.pop();
                x -= 40;
            }
            corner.bare(PixelText.CARD, kill.killer(), x, y, 18, 1, Theme.alpha(Theme.color(kill.killerSide()), alpha));
            y += 30;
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
        Sheet top = Sheet.at(g, 0.5f, 0);
        switch (stage.phase()) {
            case LOBBY -> top.bare(PixelText.CARD, state.stageLeft() > 0
                    ? (state.stageLeft() + 999) / 1000 + "초 뒤 시작" : ZbsClient.moves().lobbyKey() + " 대기실", 0, 30, 18,
                    0.5f, Theme.WHITE);
            case READY -> {
                top.bare(PixelText.HEAVY, stage.note(), 0, 112, 32, 0.5f, Theme.WHITE);
                top.bare(PixelText.HEAVY, String.valueOf((state.stageLeft() + 999) / 1000), 0, 158, 64, 0.5f,
                        Theme.YELLOW);
            }
            case ROUND_END, GAS -> top.bare(PixelText.HEAVY, stage.note(), 0, 112, 32, 0.5f, Theme.WHITE);
            default -> {
            }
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
                top.fill(x, y, w, h, Theme.alpha(Theme.INK, 0.9f));
                top.fill(x, y, 5, h, Theme.color(side));
                top.write(PixelText.CARD, member.name(), x + 24, y + 16, 19, 0,
                        member.alive() ? Theme.WHITE : Theme.STEEL);
                top.write(PixelText.CARD, member.kills() + " / " + member.deaths(), x + 284, y + 17, 17, 1, Theme.SILVER);
                top.paragraph(augments, x + 312, y + 17, w - 330, 16, lines + 1, 24, Theme.SILVER);
                y += h + 4;
            }
        }
    }
}
