package zbs.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import zbs.core.net.ModMessage.Gun;
import zbs.core.net.ModMessage.Posture;

/** 화면에 보이는, 총을 든 사람들. 서버가 보낸 조준, 장전, 사격을 부드러운 움직임으로 바꾼다. */
public final class Bearers {

    /** 자세가 있으면 바닐라 대신 이것으로 팔과 총을 그린다. */
    public static final RenderStateDataKey<Stance> STANCE = RenderStateDataKey.create(() -> "zbs stance");

    private static final double AIM_SECONDS = 0.16;
    private static final double FLASH_SECONDS = 0.055;
    private static final double CASING_SECONDS = 0.7;
    /** 다리가 시선과 벌어질 수 있는 각도(도). */
    private static final float TWIST = 28;

    private static final class Bearer {
        private final GunMotion motion = new GunMotion();
        private final Spring back = new Spring(24, 0.7);
        private final Spring rise = new Spring(17, 0.6);
        private final Spring lowered = new Spring(16, 0.85);
        private String gun = "";
        private Posture posture;
        private long seen = System.nanoTime();
        private double aim;
        private double reloadSince;
        private double flashUntil;
        private float flashAngle;
        private boolean casings;
        /** 탄피가 나오는 때들. */
        private final Deque<Double> ejected = new ArrayDeque<>();

        private boolean reloading() {
            return posture != null && posture.reloadTicks() > 0;
        }
    }

    private final GameState state;
    private final Map<Integer, Bearer> bearers = new HashMap<>();

    Bearers(GameState state) {
        this.state = state;
    }

    void reset() {
        bearers.clear();
    }

    void posture(Posture next) {
        Bearer bearer = bearers.computeIfAbsent(next.entity(), id -> new Bearer());
        Posture before = bearer.posture;
        bearer.posture = next;
        step(bearer);
        if (next.reloadTicks() > 0 && (before == null || before.reloadTicks() == 0
                || before.reloadAt() != next.reloadAt())) {
            bearer.reloadSince = bearer.motion.clock;
        }
        // 처음 받은 것은 예전에 쏜 때이므로 반응하지 않는다.
        if (before != null && before.shotAt() != next.shotAt()) {
            shoot(bearer);
        }
    }

    private static void shoot(Bearer bearer) {
        double weight = Math.pow(bearer.posture.kick(), 0.6);
        bearer.back.hit(0.9 * weight);
        bearer.rise.hit(3.6 * weight * Stance.Carry.of(bearer.gun).rise);
        bearer.motion.shotAt = bearer.motion.clock;
        if (bearer.casings) {
            GunRig rig = bearer.motion.rig();
            bearer.ejected.add(bearer.motion.clock + (rig.rack > 0 ? rig.rack + 0.05 : 0.02));
        }
        if (!bearer.posture.quiet()) {
            bearer.flashUntil = bearer.motion.clock + FLASH_SECONDS;
            bearer.flashAngle = ThreadLocalRandom.current().nextFloat() * Mth.TWO_PI;
        }
    }

    /** 떠난 사람을 잊는다. 멀어져 보이지 않는 사람의 상태는 다시 올 때까지 서버가 보낸 대로 남긴다. */
    void tick(Level level) {
        bearers.entrySet().removeIf(entry -> entry.getValue().posture == null
                && (level == null || level.getEntity(entry.getKey()) == null));
    }

    private static void step(Bearer bearer) {
        long now = System.nanoTime();
        double seconds = (now - bearer.seen) / 1e9;
        bearer.seen = now;
        GunMotion motion = bearer.motion;
        motion.clock += seconds;
        boolean reloading = bearer.reloading();
        motion.reload = reloading ? Math.clamp((motion.clock - bearer.reloadSince) * 20
                / bearer.posture.reloadTicks(), 0.001, 1) : 0;
        double goal = bearer.posture != null && bearer.posture.aiming() && !reloading ? 1 : 0;
        bearer.aim += Math.clamp(goal - bearer.aim, -seconds / AIM_SECONDS, seconds / AIM_SECONDS);
        // 한동안 보이지 않던 사람은 흔들리던 것이 이미 멎었다.
        double swing = Math.min(seconds, 0.25);
        bearer.back.step(0, swing);
        bearer.rise.step(0, swing);
        bearer.lowered.step(reloading ? 1 : 0, swing);
    }

    /** 총을 든 사람이면 이번 프레임의 자세를 정한다. */
    public void extract(Avatar entity, AvatarRenderState render) {
        String gun = gun(entity);
        if (gun == null || GunRig.of(gun) == null || render.isBaby || render.isSpectator || render.swimAmount > 0
                || render.isFallFlying || render.deathTime > 0 || render.hasPose(Pose.SLEEPING)) {
            render.setData(STANCE, null);
            return;
        }
        Bearer bearer = bearers.computeIfAbsent(entity.getId(), id -> new Bearer());
        step(bearer);
        GunMotion motion = bearer.motion;
        if (!bearer.gun.equals(gun)) {
            bearer.gun = gun;
            Gun known = state.gun(gun);
            motion.take(gun, known == null ? List.of() : known.reload(), 2);
            bearer.casings = known != null && !known.casing().isEmpty();
            bearer.ejected.clear();
        }

        // 다리도 겨누는 쪽으로 따라 돌아 허리가 꺾이지 않는다.
        float twist = Math.clamp(render.yRot, -TWIST, TWIST);
        render.bodyRot += render.yRot - twist;
        render.yRot = twist;

        float aim = (float) (bearer.aim * bearer.aim * (3 - 2 * bearer.aim));
        float low = bearer.lowered.get();
        float step = Math.min(1, render.walkAnimationSpeed);
        float bounce = (float) Math.abs(Math.cos(render.walkAnimationPos * 0.6662f)) * step * 0.7f * (1 - 0.7f * aim);
        float breath = (float) Math.sin(render.ageInTicks * 0.085f) * 0.12f;
        Vector3f shift = new Vector3f(-0.4f * low, bounce + breath - 0.6f * low, bearer.back.get() - 0.4f * low);
        Vector3f tilt = motion.reloadTilt().mul(low).add(bearer.rise.get(), 0, 0);
        bearer.ejected.removeIf(at -> motion.clock - at > CASING_SECONDS);
        List<Double> flying = bearer.ejected.stream().map(at -> motion.clock - at).filter(age -> age > 0).toList();
        boolean flash = motion.clock < bearer.flashUntil;
        render.setData(STANCE, Stance.of(gun, motion, new Stance.Look((float) Math.toRadians(render.xRot),
                (float) Math.toRadians(render.yRot), render.isCrouching ? 4.2f : 0, render.isCrouching), aim, shift,
                tilt, flash ? 1 : 0, bearer.flashAngle, flying));
    }

    /** 총이 아니면 null. */
    private static String gun(Avatar entity) {
        var model = entity.getMainHandItem().get(DataComponents.ITEM_MODEL);
        return model != null && model.getNamespace().equals("zbs") ? model.getPath() : null;
    }
}
