package zbs.client;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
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
import zbs.core.weapon.WeaponSpec.ReloadStyle;

/** 총을 든 동안 좌클릭 사격, 우클릭 조준. 맞았는지와 탄약은 서버가 정하고, 느낌은 여기서 바로 낸다. */
public final class GunControl {

    /** 조준 자세로 옮겨 가는 데 걸리는 시간(초). */
    private static final double AIM_SECONDS = 0.13;
    private static final double DRAW_SECONDS = 0.4;
    /** 발사 간격 중에 누른 클릭을 기억하는 시간(틱). */
    private static final double CLICK_BUFFER_TICKS = 4;
    /** 총이 뒤로 밀렸다가 돌아오는 시간(초). */
    private static final double PUSH_SECONDS = 0.06;
    private static final double FLASH_TICKS = 0.8;

    private final Consumer<ModMessage> server;
    private final GameState state;
    private final SmoothRecoil recoil = new SmoothRecoil();
    private final AmmoPrediction ammo = new AmmoPrediction();
    private final Bloom bloom = new Bloom();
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
    private double push;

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
            Sounds.play("minecraft:item.armor.equip_chain", 0.5f, 1.2f);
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
            return;
        }
        reloadTicks = 0;
        cadence.shoot(now, spec.mode(), spec.burst(), spec.interval(), spec.burstGap());
        ammo.shot(tick());
        bloom.shot(now, spec);
        recoil.kick(spec.recoil(), aiming, player.isCrouching() ? crouchRecoil : 1,
                ThreadLocalRandom.current().nextDouble(-1, 1));
        push = 1;
        flashUntil = now + FLASH_TICKS;
        Gun gun = state.gun(spec.id());
        if (gun != null) {
            gun.fire().forEach(Sounds::play);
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
        push *= Math.exp(-step / PUSH_SECONDS);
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
        }
        SmoothRecoil.Delta delta = recoil.step(step);
        // turn은 마우스 이동량을 받아 0.15를 곱한다.
        player.turn(delta.yaw() / 0.15, delta.pitch() / 0.15);
    }

    private void soundReload() {
        Gun gun = state.gun(spec.id());
        if (reloadTicks == 0 || gun == null) {
            return;
        }
        while (nextReloadCue < gun.reload().size() && reloadProgress() >= gun.reload().get(nextReloadCue).at()) {
            Sounds.play(gun.reload().get(nextReloadCue++).cue());
        }
    }

    /** 폭발이나 총성에 화면이 흔들린다. */
    void shake(float strength) {
        recoil.kick(new RecoilSpec(3 * strength, 3 * strength, 6, 1, 1), false, 1,
                ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
    }

    // ── 화면에서 읽는 것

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

    /** 총을 내린 정도. 장전하거나 막 꺼냈을 때 0보다 크다. */
    public float lowered() {
        double reload = 0;
        if (reloadTicks > 0) {
            double p = reloadProgress();
            // 한 발씩 넣는 총은 끝까지 내리고 있는다.
            reload = spec.reloadStyle() == ReloadStyle.SINGLE ? 0.75 + 0.25 * Math.sin(Math.PI * p)
                    : Math.min(1, Math.min(p / 0.14, (1 - p) / 0.12));
        }
        return smooth(Math.max(reload, 1 - draw));
    }

    /** 0이면 허리, 1이면 조준. 처음과 끝이 부드럽다. */
    public float aimProgress() {
        return smooth(aimProgress);
    }

    private static float smooth(double t) {
        return (float) (t * t * (3 - 2 * t));
    }

    public float push() {
        return (float) push;
    }

    public boolean flashing() {
        return now() < flashUntil && spec != null && !spec.quiet();
    }

    /** 조준경 화면을 띄울 때인지. */
    public boolean scoped() {
        return active() && spec.scope() && aimProgress > 0.85;
    }

    /** 시야 배율. */
    public float fieldOfView() {
        return active() ? (float) (1 + (1 / spec.zoom() - 1) * aimProgress()) : 1;
    }

    /** 지금 탄이 퍼지는 각도. */
    public double spread() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean moving = player != null && player.getDeltaMovement().horizontalDistance() > 0.03;
        return Ballistics.spreadDegrees(spec, aiming, moving, bloom.value(now()));
    }
}
