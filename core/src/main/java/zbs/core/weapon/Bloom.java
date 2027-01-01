package zbs.core.weapon;

/** 연사하면 벌어지고 쉬면 모이는 탄 퍼짐(도). 서버 판정과 모드의 십자선이 같은 계산을 쓴다. */
public final class Bloom {

    private static final double HALF_LIFE_TICKS = 3;

    private double value;
    private double at;

    public double value(double now) {
        value *= Math.pow(0.5, Math.max(0, now - at) / HALF_LIFE_TICKS);
        at = now;
        return value;
    }

    /** 반동이 큰 총일수록 많이 벌어진다. */
    public void shot(double now, WeaponSpec spec) {
        double limit = spec.spreadHip() * 0.9 + 0.8;
        value = Math.min(limit, value(now) + 0.12 + spec.recoil().pitchDegrees() * 0.22);
    }

    public void clear() {
        value = 0;
    }
}
