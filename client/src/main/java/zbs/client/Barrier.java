package zbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import zbs.core.net.ModMessage.Zone;

/** 좁혀 오는 자기장의 벽. 푸르고 반투명한 원통에 전류가 타고 오른다. */
public final class Barrier {

    private static final Identifier FIELD = Identifier.parse("zbs:textures/misc/barrier.png");
    private static final Identifier ARCS = Identifier.parse("zbs:textures/misc/barrier_arcs.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    /** 그림 한 장이 덮는 폭과 높이(블록). */
    private static final float TILE = 8;
    /** 맵 바닥(y=64)을 기준으로 한 벽의 아래, 가장 짙은 곳의 끝, 위. */
    private static final float[] LEVELS = {44, 72, 96, 128};
    private static final float[] SOLID = {1, 1, 0.55f, 0};

    /** 벽의 소리가 들리기 시작하는 거리. */
    private static final double HEARD_FROM = 24;

    private Zone zone;
    private long startedAt;
    private Hum hum;

    void start(Zone next) {
        zone = next;
        startedAt = now() - next.elapsed();
    }

    void clear() {
        zone = null;
    }

    /** 벽에 다가가면 웅웅거린다. */
    void tick(Minecraft minecraft) {
        if (zone != null && (hum == null || hum.isStopped())) {
            hum = new Hum();
            minecraft.getSoundManager().play(hum);
        }
    }

    /** 나에게서 가장 가까운 벽에서 나는 소리. 벽이 사라지면 그친다. */
    private final class Hum extends AbstractTickableSoundInstance {

        private Hum() {
            super(SoundEvent.createVariableRangeEvent(Identifier.parse("zbs:fx.hum")), SoundSource.PLAYERS,
                    RandomSource.create());
            looping = true;
            attenuation = Attenuation.NONE;
            place();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (zone == null || hum != this) {
                stop();
                return;
            }
            place();
        }

        private void place() {
            var player = Minecraft.getInstance().player;
            if (player == null) {
                stop();
                return;
            }
            double dx = player.getX() - zone.x();
            double dz = player.getZ() - zone.z();
            double from = Math.max(0.01, Math.hypot(dx, dz));
            double radius = radius();
            // 밖에서는 온몸을 감싼다.
            double out = Math.max(from, radius);
            x = zone.x() + dx / from * out;
            y = player.getEyeY();
            z = zone.z() + dz / from * out;
            volume = (float) (0.8 * Math.pow(Math.clamp(1 - (radius - from) / HEARD_FROM, 0, 1), 2));
        }
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    private double radius() {
        double done = Math.clamp((now() - startedAt) / (double) zone.millis(), 0, 1);
        return zone.from() + (zone.to() - zone.from()) * done;
    }

    /** 벽 밖으로 나가 있는 거리. 안쪽이거나 자기장이 없으면 0. */
    public double beyond(Vec3 at) {
        return zone == null ? 0 : Math.max(0, Math.hypot(at.x - zone.x(), at.z - zone.z()) - radius());
    }

    void submit(LevelSubmitContext context) {
        if (zone == null) {
            return;
        }
        float radius = (float) radius();
        if (radius < 0.3f) {
            return;
        }
        Vec3 eye = context.levelState().cameraRenderState.pos;
        PoseStack stack = context.poseStack();
        stack.pushPose();
        stack.translate(zone.x() - eye.x, -eye.y, zone.z() - eye.z);
        float seconds = (now() - startedAt) / 1000f;
        var out = context.submitNodeCollector();
        out.submitCustomGeometry(stack, RenderTypes.beaconBeam(FIELD, true),
                (pose, buffer) -> wall(pose, buffer, radius, seconds * 0.05f, 0x2C7CCB, 0.9f));
        // 전류는 조금 안쪽에서 다른 빠르기로 흐르며 깜박인다.
        float flicker = 0.8f + 0.2f * (float) Math.sin(seconds * 9) * (float) Math.sin(seconds * 3.7);
        out.submitCustomGeometry(stack, RenderTypes.beaconBeam(ARCS, true),
                (pose, buffer) -> wall(pose, buffer, radius - 0.06f, seconds * 0.22f, 0xD6EEFF, flicker));
        stack.popPose();
    }

    /** @param rise 그림이 위로 흐른 만큼 */
    private static void wall(PoseStack.Pose pose, VertexConsumer out, float radius, float rise, int rgb, float alpha) {
        int parts = Math.clamp((int) (radius * 2), 24, 160);
        float laps = (float) (2 * Math.PI * radius / TILE);
        for (int i = 0; i < parts; i++) {
            double a = 2 * Math.PI * i / parts;
            double b = 2 * Math.PI * (i + 1) / parts;
            float ax = (float) Math.cos(a) * radius;
            float az = (float) Math.sin(a) * radius;
            float bx = (float) Math.cos(b) * radius;
            float bz = (float) Math.sin(b) * radius;
            float u = laps * i / parts;
            float v = laps * (i + 1) / parts;
            for (int level = 0; level + 1 < LEVELS.length; level++) {
                float low = LEVELS[level];
                float high = LEVELS[level + 1];
                int near = color(rgb, alpha * SOLID[level]);
                int far = color(rgb, alpha * SOLID[level + 1]);
                vertex(pose, out, ax, low, az, near, u, low / TILE + rise);
                vertex(pose, out, bx, low, bz, near, v, low / TILE + rise);
                vertex(pose, out, bx, high, bz, far, v, high / TILE + rise);
                vertex(pose, out, ax, high, az, far, u, high / TILE + rise);
            }
        }
    }

    private static int color(int rgb, float alpha) {
        return Math.round(255 * alpha) << 24 | rgb;
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int color, float u,
                               float v) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
