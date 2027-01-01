package zbs.client;

import java.util.List;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import zbs.core.net.ModMessage.TimedCue;

/** 총의 부품과 손이 사격과 장전에 맞춰 있어야 할 자리. 내 총과 남의 총이 함께 쓴다. */
class GunMotion {

    /** 왼손이 하는 일. grab은 주먹을 쥐는지, seen은 화면에 있는지. */
    record Hand(Vector3f at, boolean grab, boolean seen) {
    }

    protected double clock;
    protected double shotAt = -10;
    /** 장전이 진행된 정도(0~1). 장전하지 않으면 0. */
    protected double reload;
    /** 마지막 발까지 쏴 노리쇠가 뒤에 걸려 있는지. */
    protected boolean empty;
    protected GunRig rig;
    protected List<TimedCue> cues = List.of();
    private String id = "";
    private double interval;

    /** @param interval 다음 발까지의 시간(틱) */
    final void take(String gun, List<TimedCue> reloadCues, double interval) {
        id = gun;
        rig = GunRig.of(gun);
        cues = reloadCues;
        this.interval = interval;
        shotAt = -10;
        reload = 0;
        empty = false;
    }

    /** 자료가 없으면 null. */
    final GunRig rig() {
        return rig;
    }

    final boolean muzzleLoader() {
        return id.startsWith("ml");
    }

    /** 장전하는 동안의 자세. 위로 드는 각도, 옆으로 트는 각도, 눕히는 각도. */
    final Vector3f reloadTilt() {
        if (muzzleLoader()) {
            return new Vector3f(34, 10, 14);
        }
        if (rig != null && rig.bolt == GunRig.Bolt.BREAK) {
            return new Vector3f(12, 10, 16);
        }
        if (cues.size() == 1) {
            // 총을 뒤집어 아래쪽 투입구를 보인다.
            return new Vector3f(16, 16, 40);
        }
        // 탄창을 빼고 나면 노리쇠 쪽으로 다시 돌린다.
        float turned = ease(progress(at(cues.size() - 2) + 0.06, at(cues.size() - 1) - 0.06));
        return new Vector3f(15 - 7 * turned, 12 - 2 * turned, 24 - 34 * turned);
    }

    private double at(int cue) {
        return cue < 0 || cue >= cues.size() ? 1 : cues.get(cue).at();
    }

    private float progress(double from, double to) {
        return (float) Math.clamp((reload - from) / Math.max(0.001, to - from), 0, 1);
    }

    static float ease(double t) {
        return (float) (t * t * (3 - 2 * t));
    }

    private static float pulse(double t) {
        return t <= 0 || t >= 1 ? 0 : (float) Math.sin(Math.PI * t);
    }

    /** 노리쇠가 뒤로 밀린 정도(0~1). */
    float bolt() {
        double since = clock - shotAt;
        if (rig.bolt == GunRig.Bolt.NONE || rig.bolt == GunRig.Bolt.BREAK) {
            return 0;
        }
        if (rig.bolt == GunRig.Bolt.HAMMER) {
            return since < 0.04 ? 0 : ease(Math.clamp((since - 0.10) / 0.18, 0, 1));
        }
        if (rig.rack > 0) {
            double t = since - rig.rack;
            return rig.bolt == GunRig.Bolt.PUMP
                    ? ease(Math.clamp(t / 0.07, 0, 1)) - ease(Math.clamp((t - 0.11) / 0.08, 0, 1))
                    : ease(Math.clamp((t - 0.08) / 0.10, 0, 1)) - ease(Math.clamp((t - 0.24) / 0.11, 0, 1));
        }
        if (reload > 0 && cues.size() >= 3) {
            double pull = at(cues.size() - 1);
            if (empty) {
                return 1;
            }
            double t = (reload - pull) / 0.10;
            if (t > -0.6 && t < 1) {
                return t < 0 ? ease((t + 0.6) / 0.6) : 1 - ease(t);
            }
        }
        double cycle = Math.min(0.105, interval * 0.05 * 0.85);
        double t = since / cycle;
        if (empty && t > 0.35 && cues.size() != 1) {
            return 1;
        }
        return t < 0 || t > 1 ? 0 : t < 0.35 ? ease(t / 0.35) : 1 - ease((t - 0.35) / 0.65);
    }

    /** 손으로 돌리는 노리쇠 손잡이가 들린 정도. */
    float handleUp() {
        double t = clock - shotAt - rig.rack;
        return rig.bolt != GunRig.Bolt.TURN ? 0
                : ease(Math.clamp(t / 0.08, 0, 1)) - ease(Math.clamp((t - 0.36) / 0.08, 0, 1));
    }

    /** 꺾이는 총열이 열린 정도. */
    float open() {
        if (reload <= 0 || rig.bolt != GunRig.Bolt.BREAK && rig.mag != GunRig.Mag.CYLINDER) {
            return 0;
        }
        double from = at(0);
        double to = at(cues.size() - 1);
        return ease(progress(from - 0.02, from + 0.07)) - ease(progress(to - 0.07, to));
    }

    /** 쏠 때마다 반 바퀴 도는 회전 탄창의 각도. */
    float cylinderTurn() {
        double t = (clock - shotAt - 0.10) / 0.16;
        return rig.mag == GunRig.Mag.CYLINDER && t > 0 && t < 1 ? 180 * ease(t) : 0;
    }

    /** 탄창이 빠진 거리. 0이면 끼워져 있고 1이면 화면 밖이다. */
    float magazineOut() {
        if (reload <= 0 || cues.size() < 2 || rig.mag != GunRig.Mag.BOX && rig.mag != GunRig.Mag.FREE) {
            return 0;
        }
        double from = at(0);
        double to = at(Math.max(1, cues.size() - 2));
        if (reload < from) {
            return 0;
        }
        float left = progress(from, from + 0.18);
        return reload < (from + to) / 2 ? left * left : 1 - ease(progress(to - 0.18, to));
    }

    /** 꽂을대. 앞으로 뽑힌 정도와 총열 속으로 들어간 정도. */
    float[] ramrod() {
        double first = cues.size() < 4 ? 0.5 : at(2);
        double second = cues.size() < 4 ? 0.65 : at(3);
        float out = ease(progress(first - 0.14, first - 0.05)) - ease(progress(second + 0.03, second + 0.16));
        float in = Math.max(pulse(progress(first - 0.05, first + 0.06)), pulse(progress(second - 0.06, second + 0.05)));
        return new float[] {out, in};
    }

    private static Vector3f mix(Vector3fc a, Vector3fc b, double t) {
        return new Vector3f(a).lerp(b, ease(Math.clamp(t, 0, 1)));
    }

    /** 왼손의 자리. */
    Hand leftHand() {
        Vector3f rest = new Vector3f(rig.left);
        if (rig.bolt == GunRig.Bolt.PUMP) {
            rest.z += rig.travel * bolt();
        }
        if (reload <= 0 || cues.isEmpty()) {
            return new Hand(rest, rig.fist, true);
        }
        Vector3f belt = new Vector3f(rig.left).add(-7, -17, 12);
        int last = cues.size() - 1;
        if (cues.size() == 1) {
            // 한 발씩. 허리춤에서 꺼내 밑으로 밀어 넣는다.
            Vector3f port = new Vector3f(8, 7.0f, rig.right.z() - 8);
            double in = at(0);
            Vector3f at = reload < in ? mix(belt, port, progress(0.02, in)) : mix(port, belt, progress(in + 0.12, 0.95));
            return new Hand(at, true, true);
        }
        if (muzzleLoader()) {
            Vector3f mouth = new Vector3f(rig.muzzle).add(0, 0.5f, -1.5f);
            if (reload < at(0) + 0.12) {
                return new Hand(mix(rest, mouth, progress(0, at(0) + 0.04)), true, true);
            }
            if (reload < at(last) - 0.12) {
                float[] rod = ramrod();
                Vector3f at = mix(mouth, new Vector3f(mouth).add(0, 0, -8), rod[0]).add(0, 0, 8 * rod[1]);
                return new Hand(at, true, true);
            }
            Vector3f flint = new Vector3f(9.5f, 11.5f, rig.right.z() - 5);
            return new Hand(reload < at(last) ? mix(mouth, flint, progress(at(last) - 0.12, at(last)))
                    : mix(flint, rest, progress(at(last) + 0.02, 1)), true, true);
        }
        if (rig.bolt == GunRig.Bolt.BREAK || rig.mag == GunRig.Mag.CYLINDER) {
            Vector3f breech = rig.bolt == GunRig.Bolt.BREAK ? new Vector3f(rig.hinge).add(0, 3, 1)
                    : new Vector3f(rig.hold).add(rig.out).add(0, 1.5f, 3.5f);
            double fill = at(2);
            if (reload < at(1)) {
                return new Hand(rest, rig.fist, true);
            }
            if (reload < fill) {
                float down = progress(at(1), (at(1) + fill) / 2);
                return new Hand(down < 1 ? mix(rest, belt, down) : mix(belt, breech, progress((at(1) + fill) / 2, fill)),
                        true, true);
            }
            double closing = at(last);
            return new Hand(reload < closing - 0.1 ? breech : mix(breech, rest, progress(closing - 0.1, closing)),
                    reload < closing - 0.05 || rig.fist, true);
        }
        Vector3f grab = rig.mag == GunRig.Mag.NONE ? new Vector3f(rig.muzzle) : new Vector3f(rig.hold);
        double from = at(0);
        double in = at(Math.max(1, last - 1));
        if (reload < from) {
            return new Hand(mix(rest, grab, progress(0, from)), true, true);
        }
        if (reload <= in + 0.02) {
            float out = magazineOut();
            return new Hand(new Vector3f(rig.out).mul(out).add(grab), true, out < 0.98f);
        }
        if (cues.size() < 3) {
            return new Hand(mix(grab, rest, progress(in + 0.02, 0.98)), rig.fist, true);
        }
        double pull = at(last);
        Vector3f handle = new Vector3f(rig.handle).add(id.startsWith("p9") ? 0 : 0.6f, 0.4f, 0);
        handle.z += rig.travel * bolt();
        return new Hand(reload < pull + 0.03 ? mix(grab, handle, progress(in + 0.04, pull - 0.07))
                : mix(handle, rest, progress(pull + 0.03, 0.99)), reload < pull + 0.08 || rig.fist, true);
    }

    /** 오른손의 자리. 노리쇠를 손으로 당기는 총만 손잡이를 떠난다. */
    Vector3f rightHand() {
        Vector3f rest = new Vector3f(rig.right);
        if (rig.bolt != GunRig.Bolt.TURN || clock - shotAt > 2) {
            return rest;
        }
        double t = clock - shotAt - rig.rack;
        Vector3f knob = new Vector3f(rig.handle).add(0.8f, 0.3f + 2.2f * handleUp(), rig.travel * bolt());
        return mix(rest, knob, Math.min((t + 0.16) / 0.16, (0.62 - t) / 0.16));
    }
}
