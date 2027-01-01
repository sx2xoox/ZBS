package zbs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import zbs.core.net.ModMessage.TimedCue;
import zbs.core.weapon.WeaponSpec;

/** 손에 든 총의 움직임. 보이는 것만 바꾸고 탄이 나가는 방향은 건드리지 않는다. */
public final class GunView extends GunMotion {

    /** 총에서 튀어나온 탄피나 총구 연기. 자리는 눈 기준(블록)이다. */
    static final class Bit {
        final String model;
        final Vector3f at;
        final Vector3f speed;
        final Vector3f turn;
        final Quaternionf facing;
        final double life;
        double age;

        Bit(String model, Vector3f at, Vector3f speed, Vector3f turn, double life) {
            this.model = model;
            this.at = at;
            this.speed = speed;
            this.turn = turn;
            this.life = life;
            facing = new Quaternionf().rotateY(random(-0.3, 0.3)).rotateX(random(-0.3, 0.3));
        }
    }

    private final Spring back = new Spring(24, 0.62);
    private final Spring rise = new Spring(20, 0.55);
    private final Spring side = new Spring(19, 0.5);
    private final Spring pitch = new Spring(21, 0.5);
    private final Spring yaw = new Spring(18, 0.5);
    private final Spring roll = new Spring(17, 0.42);
    private final Spring lagYaw = new Spring(13, 0.75);
    private final Spring lagPitch = new Spring(13, 0.75);
    private final Spring strafe = new Spring(10, 0.8);
    private final Spring fall = new Spring(12, 0.5);
    private final Spring sprint = new Spring(11, 0.85);
    private final Spring lowered = new Spring(16, 0.8);
    private final Spring punch = new Spring(26, 0.8);
    private final Spring lean = new Spring(22, 0.45);

    private final List<Bit> bits = new ArrayList<>();
    private final List<Bit> born = new ArrayList<>();

    /** 호흡으로 흔들리는 폭. 숨을 참으면 0으로 간다. */
    private final Spring calm = new Spring(14, 1);

    private double walk;
    private double stride;
    private float lastYaw;
    private float lastPitch;
    private double heat;
    private int shots;
    private boolean ejected = true;
    private boolean wasGrounded = true;
    private double fallSpeed;
    private double clinkAt = Double.MAX_VALUE;
    private String clink = "";
    private double wispAt;

    private float flashAngle;
    private float flashSize = 1;

    private WeaponSpec spec;
    private boolean shells;
    private boolean casings;

    private static float random(double from, double to) {
        return (float) ThreadLocalRandom.current().nextDouble(from, to);
    }

    /** @param kind 서버가 알려 준 탄피. 없으면 빈 문자열 */
    void draw(WeaponSpec gun, String kind, List<TimedCue> reloadCues) {
        spec = gun;
        take(gun.id(), reloadCues, gun.interval());
        casings = !kind.isEmpty();
        shells = gun.id().startsWith("s12");
        ejected = true;
        shots = 0;
        heat = 0;
        bits.clear();
        born.clear();
        pitch.set(-32);
        roll.set(14);
        rise.set(-0.22);
    }

    /** @param left 이번 발을 쏘고 남은 탄 */
    void shot(boolean aiming, int left) {
        double weight = Math.pow(spec.recoil().pitchDegrees(), 0.6);
        double ease = aiming ? 0.42 : 1;
        // 첫 발은 자세가 풀린 채 맞아 더 크게 튄다.
        double fresh = clock - shotAt > 0.35 ? 1.25 : 1;
        back.hit(0.056 * weight * (aiming ? 0.6 : 1) * fresh);
        rise.hit(0.009 * weight * ease * fresh);
        side.hit(random(-0.004, 0.004) * weight * ease);
        pitch.hit(3.2 * weight * ease * fresh);
        yaw.hit(random(-0.9, 0.9) * weight * ease);
        roll.hit(random(-1.9, 1.9) * weight * ease);
        punch.hit(0.010 * weight);
        lean.hit(random(-0.28, 0.28) * Math.min(weight, 2.5));
        shotAt = clock;
        shots++;
        heat = Math.min(1, heat + 0.09 * weight);
        ejected = false;
        empty = left <= 0;
        flashAngle = random(0, Math.PI * 2);
        flashSize = random(0.75, 1.25);
        if (!spec.quiet() || shots % 3 == 0) {
            int puffs = spec.smoke() ? 0 : weight > 1.6 ? 3 : 1;
            for (int i = 0; i < puffs; i++) {
                born.add(new Bit("smoke", new Vector3f(random(-0.01, 0.01), random(-0.01, 0.01), random(-0.03, 0)),
                        new Vector3f(random(-0.09, 0.09), random(0.05, 0.16), random(-0.9, -0.35)), new Vector3f(),
                        random(0.28, 0.5)));
            }
        }
    }

    /** 빈 총의 방아쇠를 당겼다. */
    void dry() {
        pitch.hit(-0.7);
        rise.hit(-0.004);
        roll.hit(0.8);
    }

    /** 폭발에 총도 흔들린다. */
    void shake(float strength) {
        pitch.hit(random(-3, 3) * strength);
        roll.hit(random(-7, 7) * strength);
        rise.hit(-0.05 * strength);
        lean.hit(random(-1.5, 1.5) * strength);
    }

    /** 재장전 소리가 난 순간 총이 그 힘을 받는다. */
    void cue(String sound) {
        switch (sound.substring(sound.indexOf('.') + 1)) {
            case "mag_out" -> kick(-1.6, 2.6, -0.010, 0);
            case "mag_in" -> kick(2.6, -3.4, 0.022, 0);
            case "slide", "bolt" -> {
                kick(1.6, -2.4, 0.002, 0.028);
                empty = false;
            }
            case "shell_in" -> kick(1.5, -2.2, 0.010, -0.010);
            case "cylinder_open", "break_open" -> kick(-3.0, 3.6, -0.008, 0);
            case "cylinder_close", "break_close" -> kick(3.8, -4.2, 0.014, 0);
            case "shells_drop" -> {
                kick(1.0, 2.0, 0.008, 0);
                for (int i = 0; i < Math.min(shots, spec.magazine()); i++) {
                    born.add(casing(true));
                }
                clinkAt = clock + 0.38;
                clink = shells ? "casing_shell" : "casing";
            }
            case "ram" -> kick(-1.8, 1.0, -0.014, 0.012);
            case "cock" -> kick(1.6, -1.8, 0.004, 0.010);
            case "stuff", "powder", "snap" -> kick(1.0, -1.2, 0.006, 0);
            default -> {
            }
        }
        if (sound.endsWith("mag_in") || sound.endsWith("rounds_in") || sound.endsWith("close")) {
            shots = 0;
        }
    }

    private void kick(double up, double twist, double lift, double pull) {
        pitch.hit(up);
        roll.hit(twist);
        rise.hit(lift);
        back.hit(pull);
    }

    private Bit casing(boolean dropped) {
        String model = shells ? "casing_shell" : "casing_brass";
        Vector3f spin = new Vector3f(random(-18, 18), random(-14, 14), random(-22, 22));
        return dropped
                ? new Bit(model, new Vector3f(random(-0.04, 0.04), random(-0.05, 0), random(-0.03, 0.03)),
                        new Vector3f(random(-0.25, 0.1), random(-0.4, 0.1), random(-0.1, 0.25)), spin, 0.6)
                : new Bit(model, new Vector3f(), new Vector3f(random(0.95, 1.5), random(0.75, 1.25),
                        random(0.05, 0.45)), spin, 0.75);
    }

    /** 새로 생긴 것을 총에 맞는 자리에 놓는다. 자리는 모두 눈 기준이다. */
    void place(Vector3fc muzzle, Vector3fc port, Vector3fc belly) {
        for (Bit bit : born) {
            bit.at.add(bit.model.equals("smoke") ? muzzle : bit.life < 0.7 ? belly : port);
            bits.add(bit);
        }
        born.clear();
    }

    List<Bit> bits() {
        return bits;
    }

    void frame(double seconds, LocalPlayer player, GunControl control) {
        clock += seconds;
        reload = control.reloadProgress();
        double aim = control.aimProgress();
        boolean firing = clock - shotAt < 0.45;

        float turnYaw = Mth.wrapDegrees(player.getYRot() - lastYaw);
        float turnPitch = player.getXRot() - lastPitch;
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        double pace = seconds > 0 ? 1 / seconds : 0;
        double follow = 0.016 * (1 - 0.72 * aim);
        lagYaw.step(Math.clamp(turnYaw * pace * follow, -7, 7), seconds);
        lagPitch.step(Math.clamp(turnPitch * pace * follow, -5, 5), seconds);

        var moved = player.getDeltaMovement();
        double facing = Math.toRadians(player.getYRot());
        double sideways = moved.x * Math.cos(facing) + moved.z * Math.sin(facing);
        strafe.step(Math.clamp(sideways * -26, -5, 5) * (1 - 0.6 * aim), seconds);
        boolean grounded = player.onGround();
        if (grounded && !wasGrounded) {
            // 떨어진 속도만큼 총이 처졌다가 올라온다.
            fall.hit(Math.clamp(fallSpeed * 0.16, -0.11, 0) * (1 - 0.5 * aim));
            pitch.hit(Math.clamp(fallSpeed * 5, -4, 0));
        } else if (!grounded && wasGrounded && moved.y > 0.2) {
            fall.hit(0.022);
        }
        wasGrounded = grounded;
        fallSpeed = moved.y;
        fall.step(grounded ? 0 : Math.clamp(-moved.y * 0.05, -0.03, 0.04), seconds);

        double speed = grounded ? moved.horizontalDistance() : 0;
        stride += (Math.min(speed / 0.2, 1.4) - stride) * Math.min(1, seconds * 9);
        walk += seconds * (5.2 + 6.4 * Math.min(speed / 0.2, 1.4));
        sprint.step(player.isSprinting() && speed > 0.05 && !firing && reload == 0 && aim < 0.05 ? 1 : 0, seconds);
        lowered.step(reload > 0 ? 1 : 0, seconds);
        calm.step(control.holdingBreath() ? 0 : 1, seconds);

        for (Spring spring : new Spring[] {back, rise, side, pitch, yaw, roll, punch, lean}) {
            spring.step(0, seconds);
        }
        eject();
        smoulder(control, seconds);
        drift(seconds);
        if (clock > clinkAt) {
            clinkAt = Double.MAX_VALUE;
            Sounds.play("zbs:part." + clink, random(0.16, 0.26), random(0.92, 1.1));
        }
    }

    /** 약실이 열리는 순간 탄피를 내보낸다. */
    private void eject() {
        double wait = rig != null && rig.rack > 0 ? rig.rack + 0.05 : 0.02;
        if (!ejected && casings && clock - shotAt >= wait) {
            ejected = true;
            born.add(casing(false));
            // 연사할 때는 소리가 뭉치지 않게 앞의 것이 떨어진 뒤에만 새로 센다.
            if (clinkAt == Double.MAX_VALUE) {
                clinkAt = clock + random(0.42, 0.55);
                clink = shells ? "casing_shell" : "casing";
            }
        }
    }

    /** 오래 쏜 총구에서 연기가 가늘게 오른다. */
    private void smoulder(GunControl control, double seconds) {
        heat = Math.max(0, heat - seconds * 0.35);
        if (heat > 0.25 && clock - shotAt > 0.12 && clock > wispAt && reload == 0) {
            wispAt = clock + 0.055;
            born.add(new Bit("smoke", new Vector3f(), new Vector3f(random(-0.03, 0.03), random(0.16, 0.26), 0),
                    new Vector3f(), 0.35 + 0.45 * heat));
        }
    }

    private void drift(double seconds) {
        for (Iterator<Bit> each = bits.iterator(); each.hasNext();) {
            Bit bit = each.next();
            bit.age += seconds;
            if (bit.age > bit.life) {
                each.remove();
                continue;
            }
            if (bit.model.equals("smoke")) {
                bit.speed.mul((float) Math.exp(-seconds * 5), (float) Math.exp(-seconds * 1.5),
                        (float) Math.exp(-seconds * 5));
            } else {
                bit.speed.y -= (float) (6.5 * seconds);
                bit.facing.rotateXYZ((float) (bit.turn.x * seconds), (float) (bit.turn.y * seconds),
                        (float) (bit.turn.z * seconds));
            }
            bit.at.fma((float) seconds, bit.speed);
        }
    }

    // ── 그릴 때 읽는 것

    /** 손 자세에 곱할 움직임. pivot은 돌리는 중심(총 손잡이)이다. */
    Matrix4f motion(Vector3fc pivot, float aim, boolean rightArm) {
        float hand = rightArm ? 1 : -1;
        float free = 1 - 0.86f * aim;
        float breath = breathY() * 0.0034f;
        float step = (float) stride;
        float swing = (float) Math.sin(walk) * step;
        float bounce = (float) -Math.abs(Math.cos(walk)) * step;
        float run = sprint.get();
        float low = lowered.get();
        Vector3f tilt = reloadTilt();

        float x = side.get() + lagYaw.get() * 0.0045f + swing * 0.007f * free;
        float y = rise.get() + fall.get() + breath * free + bounce * 0.006f * free - lagPitch.get() * 0.0035f;
        float z = back.get();
        x += hand * (-0.05f * run + reloadShift().x * low);
        y += -0.07f * run + reloadShift().y * low + bounce * 0.018f * run;
        z += 0.03f * run + reloadShift().z * low;

        float up = pitch.get() - lagPitch.get() * 0.55f + breath * 90 * free + bounce * 0.5f * free;
        float across = yaw.get() - lagYaw.get() * 0.6f + swing * 0.7f * free;
        float over = roll.get() + strafe.get() + lagYaw.get() * 0.5f * free + swing * 0.9f * free;
        up += -11 * run + tilt.x * low;
        across += hand * (24 * run + swing * 4 * run + tilt.y * low);
        over += hand * (9 * run + tilt.z * low);

        return new Matrix4f().translate(x, y, z).translate(pivot.x(), pivot.y(), pivot.z())
                .rotateY((float) Math.toRadians(across)).rotateX((float) Math.toRadians(up))
                .rotateZ((float) Math.toRadians(over)).translate(-pivot.x(), -pivot.y(), -pivot.z());
    }

    private Vector3f reloadShift() {
        return muzzleLoader() ? new Vector3f(-0.16f, -0.16f, 0.16f)
                : spec.id().startsWith("p9") ? new Vector3f(-0.24f, 0.19f, -0.10f) : new Vector3f(-0.16f, 0.09f, -0.02f);
    }

    /** 숨에 따라 위아래로 오르내리는 값(-1~1). */
    float breathY() {
        return calm.get() * (float) (Math.sin(clock * 1.7) * 0.62 + Math.sin(clock * 0.83) * 0.38);
    }

    float breathX() {
        return calm.get() * (float) (Math.sin(clock * 0.97 + 1.3) * 0.65 + Math.sin(clock * 0.41) * 0.35);
    }

    /** 총이 튀면서 화면 조준기의 틀이 밀리는 거리. 조준점 자체는 움직이지 않는다. 시안 좌표다. */
    public float frameX() {
        return yaw.get() * 9 - lagYaw.get() * 3.2f + breathX() * 2.4f + (float) Math.sin(walk) * (float) stride * 2.2f;
    }

    public float frameY() {
        return pitch.get() * -9 + lagPitch.get() * 3.2f + breathY() * 3
                + (float) Math.abs(Math.cos(walk)) * (float) stride * 2.2f;
    }

    float flashAngle() {
        return flashAngle;
    }

    float flashSize() {
        return flashSize;
    }

    /** 쏘는 순간 시야가 살짝 벌어지는 배율. */
    float punch() {
        return 1 + punch.get();
    }

    /** 화면을 기울이는 각도(도). */
    public float lean() {
        return lean.get();
    }

    /** 쏜 직후 1에서 0으로 줄어든다. */
    public float fresh() {
        return (float) Math.clamp(1 - (clock - shotAt) / 0.1, 0, 1);
    }
}
