package zbs.client;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Gun;
import zbs.core.weapon.AmmoPrediction;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.Bloom;
import zbs.core.weapon.Cadence;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.SmoothRecoil;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;

/** 총을 든 동안 좌클릭 사격, 우클릭 조준. 맞았는지와 탄약은 서버가 정하고, 느낌은 여기서 바로 낸다. */
public final class GunControl {

    /** 조준 자세로 옮겨 가는 데 걸리는 시간(초). */
    private static final double AIM_SECONDS = 0.13;
    private static final double DRAW_SECONDS = 0.4;
    /** 발사 간격 중에 누른 클릭을 기억하는 시간(틱). */
    private static final double CLICK_BUFFER_TICKS = 4;
    private static final double FLASH_TICKS = 0.8;
    /** 배율이 높은 총을 겨눌 때 숨에 흔들리는 각도. */
    private static final double SWAY_PITCH = 0.13;
    private static final double SWAY_YAW = 0.10;
    private static final double SIGHT_RANGE = 300;
    private static final String LAST_ROUND = "last-round";

    private final Consumer<ModMessage> server;
    private final GameState state;
    private final SmoothRecoil recoil = new SmoothRecoil();
    private final AmmoPrediction ammo = new AmmoPrediction();
    private final Bloom bloom = new Bloom();
    private final GunView view = new GunView();
    private Cadence cadence = new Cadence(0);

    private WeaponSpec spec;
    private double crouchRecoil = 1;
    private int rounds;

    private double reloadStart;
    /** 0이면 장전 중이 아니다. */
    private int reloadTicks;
    private int nextReloadCue;

    private double clickedAt = Double.NEGATIVE_INFINITY;
    private double flashUntil;
    private boolean aiming;
    private double aimProgress;
    private double draw;
    private double swayYaw;
    private double swayPitch;
    private boolean onTarget;
    private int distance = -1;

    GunControl(GameState state, Consumer<ModMessage> server) {
        this.state = state;
        this.server = server;
    }

    void reset() {
        spec = null;
        aiming = false;
        reloadTicks = 0;
    }

    // ── 서버가 알려 준 것

    void weapon(ModMessage.Weapon weapon) {
        if (spec == null || !spec.id().equals(weapon.spec().id())) {
            cadence = new Cadence(0);
            bloom.clear();
            clickedAt = Double.NEGATIVE_INFINITY;
            draw = 0;
            Gun gun = state.gun(weapon.spec().id());
            view.draw(weapon.spec(), gun == null ? "" : gun.casing(), gun == null ? List.of() : gun.reload());
            Sounds.play("zbs:part.gear", 0.5f, 1);
        }
        spec = weapon.spec();
        crouchRecoil = weapon.crouchRecoil();
    }

    void ammo(int left) {
        rounds = left;
        if (reloadTicks == 0 && left == (spec == null ? 0 : spec.magazine())) {
            ammo.reset(left, tick());
        } else {
            ammo.sync(left, tick());
        }
    }

    void reloading(int ticks) {
        reloadTicks = ticks;
        reloadStart = now();
        nextReloadCue = 0;
        cadence.endBurst();
        if (ticks == 0) {
            ammo.reset(rounds, tick());
        }
    }

    // ── 입력

    private static double now() {
        return System.nanoTime() / 5e7;
    }

    private static long tick() {
        return (long) now();
    }

    /** 지금 마우스 입력을 이 모드가 맡아야 하는지. */
    public boolean active() {
        LocalPlayer player = Minecraft.getInstance().player;
        return spec != null && player != null && !player.isSpectator() && holds(player.getMainHandItem());
    }

    /** 내가 쥔 총 아이템인지. */
    public boolean holds(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return spec != null && custom != null && custom.copyTag().getCompoundOrEmpty("PublicBukkitValues")
                .getStringOr("zbs:gun", "").equals(spec.id());
    }

    public void clickFire() {
        clickedAt = now();
    }

    void tick(Minecraft minecraft) {
        ammo.sync(rounds, tick());
        boolean use = active() && free(minecraft) && minecraft.options.keyUse.isDown();
        if (use != aiming) {
            aiming = use;
            server.accept(new ModMessage.Aim(use));
        }
        if (active()) {
            look(minecraft.player);
        }
    }

    /** 조준선이 닿은 거리와, 거기에 적이 있는지. */
    private void look(LocalPlayer player) {
        Vec3 from = player.getEyePosition();
        Vec3 way = player.getViewVector(1);
        Vec3 end = from.add(way.scale(SIGHT_RANGE));
        HitResult wall = player.level().clip(new ClipContext(from, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, from, end,
                player.getBoundingBox().expandTowards(end.subtract(from)).inflate(1), this::enemy, SIGHT_RANGE * SIGHT_RANGE);
        double length = (hit == null ? end : hit.getLocation()).distanceTo(from);
        distance = hit == null && wall.getType() == HitResult.Type.MISS ? -1 : (int) Math.round(length);
        onTarget = hit != null && length <= spec.range();
    }

    private boolean enemy(Entity entity) {
        if (entity instanceof Mannequin) {
            return entity.isAlive() && state.roster().stream().noneMatch(member -> member.entity() == entity.getId()
                    && member.side() == state.mySide());
        }
        // 은신한 사람은 조준선으로 들키지 않는다.
        return entity instanceof Player && entity != Minecraft.getInstance().player && !entity.isSpectator()
                && !entity.isInvisible() && state.roster().stream().anyMatch(member -> member.entity() == entity.getId()
                        && member.alive() && member.side() != state.mySide());
    }

    private static boolean free(Minecraft minecraft) {
        return minecraft.gui.screen() == null && minecraft.mouseHandler.isMouseGrabbed();
    }

    private void fire(Minecraft minecraft, LocalPlayer player, double now) {
        boolean clicked = now - clickedAt <= CLICK_BUFFER_TICKS;
        boolean burst = spec.mode() == FireMode.BURST && cadence.burstLeft(spec.burst()) > 0;
        boolean held = spec.mode() == FireMode.AUTO && ammo.left() > 0 && reloadTicks == 0
                && minecraft.options.keyAttack.isDown();
        if (!clicked && !burst && !held || !cadence.ready(now)) {
            return;
        }
        boolean loaded = ammo.left() > 0;
        if (reloadTicks > 0 && !loaded || state.me() != null && !mayShoot()) {
            return;
        }
        clickedAt = Double.NEGATIVE_INFINITY;
        // 빈 총이면 서버가 빈 소리를 내고 재장전을 시작한다.
        server.accept(new ModMessage.Shot(player.getYRot(), player.getXRot()));
        if (!loaded) {
            cadence.endBurst();
            cadence.delay(now + 6);
            view.dry();
            return;
        }
        reloadTicks = 0;
        cadence.shoot(now, spec.mode(), spec.burst(), spec.interval(), spec.burstGap());
        ammo.shot(tick());
        bloom.shot(now, spec);
        recoil.kick(spec.recoil(), aiming, player.isCrouching() ? crouchRecoil : 1,
                ThreadLocalRandom.current().nextDouble(-1, 1));
        view.shot(aiming, ammo.left());
        flashUntil = now + FLASH_TICKS;
        Gun gun = state.gun(spec.id());
        if (gun != null) {
            gun.fire().forEach(Sounds::play);
        }
        if (spec.magazine() >= 10 && ammo.left() <= 4 && ammo.left() > 0) {
            // 탄창이 비어 갈수록 쇳소리가 높아진다.
            Sounds.play("zbs:part.last", 0.35f, 1.5f - 0.12f * ammo.left());
        }
    }

    private boolean mayShoot() {
        return switch (state.stage().phase()) {
            case PICK, READY, ROUND_END -> false;
            default -> true;
        };
    }

    /** 화면 프레임마다 부른다. */
    void frame(double seconds) {
        double step = Math.min(seconds, 0.1);
        double now = now();
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        draw = Math.min(1, draw + step / DRAW_SECONDS);
        double goal = aiming && reloadTicks == 0 && draw >= 1 ? 1 : 0;
        aimProgress += Math.clamp(goal - aimProgress, -step / AIM_SECONDS, step / AIM_SECONDS);
        if (player == null) {
            return;
        }
        if (active()) {
            if (free(minecraft)) {
                fire(minecraft, player, now);
            }
            soundReload();
            view.frame(step, player, this);
        }
        breathe(player);
        SmoothRecoil.Delta delta = recoil.step(step);
        // turn은 마우스 이동량을 받아 0.15를 곱한다.
        player.turn(delta.yaw() / 0.15, delta.pitch() / 0.15);
    }

    /** 배율이 높은 총은 숨을 쉴 때마다 조준점이 떠다닌다. 숨을 참으면 처음 자리로 돌아와 멎는다. */
    private void breathe(LocalPlayer player) {
        double amount = active() && spec.scope() ? aimProgress() : 0;
        double yaw = view.breathX() * SWAY_YAW * amount;
        double pitch = view.breathY() * SWAY_PITCH * amount;
        player.turn((yaw - swayYaw) / 0.15, (pitch - swayPitch) / 0.15);
        swayYaw = yaw;
        swayPitch = pitch;
    }

    private void soundReload() {
        Gun gun = state.gun(spec.id());
        if (reloadTicks == 0 || gun == null) {
            return;
        }
        while (nextReloadCue < gun.reload().size() && reloadProgress() >= gun.reload().get(nextReloadCue).at()) {
            var cue = gun.reload().get(nextReloadCue++).cue();
            Sounds.play(cue);
            view.cue(cue.sound());
        }
    }

    /** 폭발이나 총성에 화면이 흔들린다. */
    void shake(float strength) {
        view.shake(strength);
        recoil.kick(new RecoilSpec(3 * strength, 3 * strength, 6, 1, 1), false, 1,
                ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
    }

    // ── 화면에서 읽는 것

    public GunView view() {
        return view;
    }

    /** 총이 없으면 null. */
    public WeaponSpec spec() {
        return spec;
    }

    public int roundsLeft() {
        return Math.max(0, ammo.left());
    }

    /** 장전 중이 아니면 0. */
    public double reloadProgress() {
        return reloadTicks == 0 ? 0 : Math.min(1, (now() - reloadStart) / reloadTicks);
    }

    /** 0이면 허리, 1이면 조준. 처음과 끝이 부드럽다. */
    public float aimProgress() {
        return smooth(aimProgress);
    }

    private static float smooth(double t) {
        return (float) (t * t * (3 - 2 * t));
    }

    public boolean flashing() {
        return now() < flashUntil && spec != null && !spec.quiet();
    }

    /** 조준한 채 앉기 키를 눌러 숨을 참고 있는지. */
    boolean holdingBreath() {
        return aiming && Minecraft.getInstance().options.keyShift.isDown();
    }

    /** 조준선이 적의 몸에 걸려 있는지. */
    public boolean onTarget() {
        return onTarget;
    }

    /** 조준선이 닿은 곳까지의 거리(m). 너무 멀면 -1. */
    public int distance() {
        return distance;
    }

    /** 마지막 한 발에 증강이 실려 있는지. */
    public boolean lastRound() {
        return ammo.left() == 1 && reloadTicks == 0 && state.has(LAST_ROUND);
    }

    /** 시야 배율. */
    public float fieldOfView() {
        return active() ? (float) (1 + (1 / spec.zoom() - 1) * aimProgress()) * view.punch() : 1;
    }

    /** 지금 탄이 퍼지는 각도. */
    public double spread() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean moving = player != null && player.getDeltaMovement().horizontalDistance() > 0.03;
        return Ballistics.spreadDegrees(spec, aiming, moving, bloom.value(now()));
    }
}
