package zbs.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;

/** 누르는 증강의 단축키와, 서버를 기다리면 늦는 움직임(대시, 2단 점프, 벽 타기). */
public final class Moves {

    /** 한 번 뛰어서 벽을 찰 수 있는 횟수. 끝없이 오르지 못하게 한다. */
    private static final int WALL_KICKS = 3;
    private static final double WALL_REACH = 0.35;

    private final GameState state;
    private final Consumer<ModMessage> server;
    private final Map<String, KeyMapping> keys = new LinkedHashMap<>();
    private final KeyMapping lobby;

    private boolean jumpHeld;
    private int airTicks;
    private boolean doubleJumped;
    private int wallKicks;

    Moves(GameState state, Consumer<ModMessage> server) {
        this.state = state;
        this.server = server;
        var category = KeyMapping.Category.register(Identifier.parse("zbs:game"));
        bind("dash", InputConstants.KEY_Q, category);
        bind("barricade", InputConstants.KEY_C, category);
        bind("decoy", InputConstants.KEY_X, category);
        bind("jump-pad", InputConstants.KEY_Z, category);
        bind("smoke", InputConstants.KEY_G, category);
        bind("flashbang", InputConstants.KEY_V, category);
        lobby = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.zbs.lobby", InputConstants.KEY_M, category));
    }

    private void bind(String augment, int key, KeyMapping.Category category) {
        keys.put(augment, KeyMappingHelper.registerKeyMapping(new KeyMapping("key.zbs." + augment, key, category)));
    }

    /** 이 증강을 쓰는 키의 이름. 누르는 증강이 아니면 빈 문자열. */
    public String key(String augment) {
        KeyMapping key = keys.get(augment);
        return key == null ? "" : key.getTranslatedKeyMessage().getString();
    }

    public String lobbyKey() {
        return lobby.getTranslatedKeyMessage().getString();
    }

    boolean lobbyPressed() {
        return lobby.consumeClick();
    }

    void tick(LocalPlayer player) {
        boolean able = !player.isSpectator() && Minecraft.getInstance().gui.screen() == null && moving();
        keys.forEach((augment, key) -> {
            while (key.consumeClick()) {
                if (able && state.has(augment)) {
                    use(player, augment);
                }
            }
        });
        airTicks = player.onGround() ? 0 : airTicks + 1;
        if (player.onGround()) {
            doubleJumped = false;
            wallKicks = 0;
        }
        boolean jump = Minecraft.getInstance().options.keyJump.isDown();
        if (able && jump && !jumpHeld && airTicks > 2 && !player.getAbilities().flying) {
            leap(player);
        }
        jumpHeld = jump;
    }

    private boolean moving() {
        return switch (state.stage().phase()) {
            case PICK, READY -> false;
            default -> true;
        };
    }

    private void use(LocalPlayer player, String augment) {
        if (state.cooldownLeft(augment) > 0) {
            Sounds.play("minecraft:block.tripwire.click_off", 0.5f, 1.2f);
            return;
        }
        if (augment.equals("dash")) {
            Card card = state.card(augment);
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            player.setDeltaMovement(look.x * card.power(), 0.22, look.z * card.power());
            state.coolDown(augment, card.cooldownMillis());
            Sounds.play("minecraft:entity.breeze.slide", 0.8f, 1.5f);
        }
        server.accept(new ModMessage.UseAbility(augment));
    }

    private void leap(LocalPlayer player) {
        Vec3 wall = state.has("wall-kick") && wallKicks < WALL_KICKS ? awayFromWall(player) : null;
        if (wall != null) {
            wallKicks++;
            jump(player, "wall-kick", wall.scale(0.32), "minecraft:block.stone.step");
        } else if (state.has("double-jump") && !doubleJumped) {
            doubleJumped = true;
            jump(player, "double-jump", player.getDeltaMovement(), "minecraft:entity.breeze.jump");
        }
    }

    private void jump(LocalPlayer player, String augment, Vec3 sideways, String sound) {
        player.setDeltaMovement(sideways.x, state.card(augment).power(), sideways.z);
        Sounds.play(sound, 0.8f, 1.4f);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            player.level().addParticle(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(),
                    Math.cos(angle) * 0.12, -0.02, Math.sin(angle) * 0.12);
        }
    }

    /** 손 닿는 벽에서 멀어지는 방향. 벽이 없으면 null. */
    private static Vec3 awayFromWall(LocalPlayer player) {
        AABB body = player.getBoundingBox().deflate(0, 0.2, 0);
        Vec3 away = Vec3.ZERO;
        for (Vec3 side : new Vec3[] {new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)}) {
            if (!player.level().noCollision(player, body.expandTowards(side.scale(WALL_REACH)))) {
                away = away.subtract(side);
            }
        }
        return away.lengthSqr() < 0.1 ? null : away.normalize();
    }
}
