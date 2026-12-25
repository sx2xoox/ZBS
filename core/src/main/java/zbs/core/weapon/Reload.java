package zbs.core.weapon;

import zbs.core.weapon.WeaponSpec.ReloadStyle;

/** 진행 중인 재장전 하나. */
public final class Reload {

    private final WeaponSpec spec;
    private long stepStart;

    public Reload(WeaponSpec spec, long now) {
        this.spec = spec;
        this.stepStart = now;
    }

    public WeaponSpec spec() {
        return spec;
    }

    public double progress(long now) {
        return Math.clamp((now - stepStart) / (double) spec.reloadTicks(), 0.0, 1.0);
    }

    public Step tick(long now, int loaded, int reserve) {
        if (loaded >= spec.magazineSize() || reserve <= 0) {
            return new Step(0, true);
        }
        if (now - stepStart < spec.reloadTicks()) {
            return Step.WAIT;
        }
        int missing = spec.magazineSize() - loaded;
        if (spec.reloadStyle() == ReloadStyle.MAGAZINE) {
            return new Step(Math.min(missing, reserve), true);
        }
        stepStart = now;
        return new Step(1, missing == 1 || reserve == 1);
    }

    /** @param rounds 이번 틱에 예비탄에서 탄창으로 옮길 수 */
    public record Step(int rounds, boolean done) {
        static final Step WAIT = new Step(0, false);
    }
}
