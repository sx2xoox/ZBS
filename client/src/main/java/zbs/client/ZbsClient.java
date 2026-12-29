package zbs.client;

import java.io.IOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zbs.client.ui.CardScreen;
import zbs.client.ui.GunScreen;
import zbs.client.ui.LobbyScreen;
import zbs.client.ui.Overlays;
import zbs.client.ui.RankScreen;
import zbs.client.ui.SummaryScreen;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Phase;

/** 서버와 번호를 맞추고 나면 조작과 화면을 맡는다. 다른 서버에서는 아무것도 하지 않는다. */
public final class ZbsClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("zbs");

    private static final GameState state = new GameState();
    private static final GunControl control = new GunControl(state, ZbsClient::send);
    private static final Overlays overlays = new Overlays();
    private static final Bearers bearers = new Bearers(state);
    private static final Barrier barrier = new Barrier();
    /** 마지막으로 센 초. */
    private static int counted;
    private static Moves moves;
    private static boolean connected;

    public static GameState state() {
        return state;
    }

    public static GunControl control() {
        return control;
    }

    public static Moves moves() {
        return moves;
    }

    public static Overlays overlays() {
        return overlays;
    }

    public static Bearers bearers() {
        return bearers;
    }

    public static Barrier barrier() {
        return barrier;
    }

    public static boolean connected() {
        return connected;
    }

    @Override
    public void onInitializeClient() {
        moves = new Moves(state, ZbsClient::send);
        PayloadTypeRegistry.clientboundPlay().register(ModPayload.TYPE, ModPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ModPayload.TYPE, ModPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(ModPayload.TYPE, (payload, context) -> {
            try {
                receive(ModMessage.decode(payload.data()), context.client());
            } catch (IOException | IllegalArgumentException e) {
                LOGGER.warn("서버 메시지를 읽지 못함: {}", e.getMessage());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> disconnect());
        LevelRenderEvents.COLLECT_SUBMITS.register(barrier::submit);
        ClientTickEvents.START_CLIENT_TICK.register(ZbsClient::mute);
        ClientTickEvents.END_CLIENT_TICK.register(ZbsClient::tick);
    }

    private static void disconnect() {
        connected = false;
        state.reset();
        control.reset();
        overlays.reset();
        bearers.reset();
        barrier.clear();
    }

    private static void receive(ModMessage message, Minecraft minecraft) {
        switch (message) {
            case ModMessage.Hello hello -> greet(hello, minecraft);
            case ModMessage.Catalog catalog -> {
                state.catalog(catalog);
                if (!connected) {
                    connected = true;
                    send(new ModMessage.WatchPostures());
                    minecraft.gui.setScreen(new LobbyScreen());
                }
            }
            case ModMessage.Weapon weapon -> control.weapon(weapon);
            case ModMessage.Ammo ammo -> control.ammo(ammo.rounds());
            case ModMessage.Reloading reloading -> control.reloading(reloading.ticks());
            case ModMessage.Posture posture -> bearers.posture(posture);
            case ModMessage.Hit hit -> {
                Sounds.hit(hit.kind());
                overlays.hit(hit.kind());
            }
            case ModMessage.Kill kill -> state.kill(kill);
            case ModMessage.Ranking ranking -> state.ranking(ranking.ranks());
            case ModMessage.Struck struck -> overlays.struck(struck);
            case ModMessage.Death death -> state.death(death);
            case ModMessage.Stage stage -> stage(stage, minecraft);
            case ModMessage.Roster roster -> state.roster(roster.members());
            case ModMessage.Offer offer -> {
                if (!offer.cards().isEmpty()) {
                    minecraft.gui.setScreen(new CardScreen(offer.cards(), offer.millis()));
                    Sounds.play("zbs:fx.cards", 0.9f, 1);
                }
                // 고른 뒤에도 모두 고를 때까지 카드를 띄워 둔다. 단계가 바뀌면 닫힌다.
            }
            case ModMessage.Fill fill -> state.fill(fill);
            case ModMessage.Bots bots -> state.bots(bots);
            case ModMessage.Format format -> state.format(format);
            case ModMessage.Kit kit -> {
                state.kit(kit.slots());
                moves.kit(kit.slots());
            }
            case ModMessage.Zone zone -> barrier.start(zone);
            case ModMessage.Outline outline -> state.outline(outline);
            case ModMessage.Screen screen -> {
                overlays.start(screen);
                if (screen.effect() == ModMessage.Effect.SHAKE) {
                    control.shake(screen.strength());
                }
            }
            case ModMessage.Summary summary -> minecraft.gui.setScreen(new SummaryScreen(summary));
            default -> {
            }
        }
    }

    private static void greet(ModMessage.Hello hello, Minecraft minecraft) {
        if (hello.protocol() == ModMessage.PROTOCOL) {
            send(new ModMessage.Hello(ModMessage.PROTOCOL));
        } else if (minecraft.getConnection() != null) {
            minecraft.getConnection().getConnection().disconnect(Component.literal(
                    hello.protocol() > ModMessage.PROTOCOL ? "모드가 서버보다 오래됐습니다. 게임을 끄고 런처로 다시 켜세요."
                            : "서버가 모드보다 오래됐습니다. 서버 파일을 새로 받아야 합니다."));
        }
    }

    private static void stage(ModMessage.Stage stage, Minecraft minecraft) {
        ModMessage.Stage last = state.stage();
        Phase before = last.phase();
        state.stage(stage);
        if (stage.phase() != Phase.GAS) {
            barrier.clear();
        }
        if (stage.phase() == before) {
            return;
        }
        if (before == Phase.PICK && minecraft.gui.screen() instanceof CardScreen) {
            minecraft.gui.setScreen(null);
        }
        switch (stage.phase()) {
            case PICK -> {
                if (minecraft.gui.screen() instanceof LobbyScreen || minecraft.gui.screen() instanceof SummaryScreen
                        || minecraft.gui.screen() instanceof RankScreen || minecraft.gui.screen() instanceof GunScreen) {
                    minecraft.gui.setScreen(null);
                }
            }
            case FIGHT -> Sounds.play("zbs:fx.start", 0.7f, 1);
            case GAS -> Sounds.play("zbs:fx.alarm", 0.8f, 1);
            case ROUND_END -> ended(last, stage);
            default -> {
            }
        }
    }

    private static void ended(ModMessage.Stage last, ModMessage.Stage now) {
        boolean olive = now.olive() > last.olive();
        if (olive || now.rust() > last.rust()) {
            boolean lost = state.mySide() == (olive ? Side.RUST : Side.OLIVE);
            Sounds.play(lost ? "zbs:fx.lose" : "zbs:fx.win", 0.7f, 1);
        }
    }

    /** 싸움이 열리기 전 3, 2, 1. */
    private static void countDown() {
        int left = state.stage().phase() == Phase.READY ? (int) (state.stageLeft() + 999) / 1000 : 0;
        if (left != counted && left > 0 && left <= 3) {
            Sounds.play("zbs:fx.tick", 0.8f, 1);
        }
        counted = left;
    }

    /** 바닐라 단축키 가운데 이 게임에 없는 것을 막는다. */
    private static void mute(Minecraft minecraft) {
        if (!connected || minecraft.player == null || minecraft.player.isCreative()) {
            return;
        }
        var options = minecraft.options;
        for (KeyMapping key : new KeyMapping[] {options.keyInventory, options.keyDrop, options.keySwapOffhand, options.keyTogglePerspective,
            options.keyAdvancements, options.keySmoothCamera}) {
            while (key.consumeClick()) {
                // 버린다.
            }
        }
        if (!options.getCameraType().isFirstPerson()) {
            options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    private static void tick(Minecraft minecraft) {
        if (!connected || minecraft.player == null) {
            return;
        }
        bearers.tick(minecraft.level);
        control.tick(minecraft);
        barrier.tick(minecraft);
        countDown();
        moves.tick(minecraft.player);
        if (moves.lobbyPressed() && (state.stage().phase() == Phase.LOBBY || state.alone())) {
            minecraft.gui.setScreen(new LobbyScreen());
        }
    }

    public static void frame(double seconds) {
        if (connected) {
            control.frame(seconds);
        }
    }

    public static void send(ModMessage message) {
        ClientPlayNetworking.send(new ModPayload(ModMessage.encode(message)));
    }
}
