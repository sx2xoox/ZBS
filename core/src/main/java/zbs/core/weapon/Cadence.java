package zbs.core.weapon;

import zbs.core.weapon.WeaponSpec.FireMode;

/**
 * 다음 발을 쏠 수 있는 때를 정한다. 모드는 여유 없이, 서버는 네트워크 흔들림만큼 여유를 두고 쓴다.
 *
 * <p>일찍 받아 준 만큼 다음 발이 늦어지므로 평균 속도는 총의 한도를 넘지 못한다.
 */
public final class Cadence {

    /** 점사가 끊긴 것으로 보는 시간. */
    private static final double BURST_TIMEOUT = 8;

    private final double early;
    private double nextShot = Double.NEGATIVE_INFINITY;
    private double lastShot = Double.NEGATIVE_INFINITY;
    private int fired;

    /** @param early 이만큼 이른 발은 받아 준다(틱) */
    public Cadence(double early) {
        this.early = early;
    }

    public boolean ready(double now) {
        return now + early >= nextShot;
    }

    public boolean shoot(double now, FireMode mode, int burst, double interval, double burstGap) {
        if (!ready(now)) {
            return false;
        }
        if (now - lastShot > BURST_TIMEOUT) {
            fired = 0;
        }
        fired++;
        boolean inside = mode == FireMode.BURST && fired < burst;
        if (!inside) {
            fired = 0;
        }
        // 간격이 정수가 아니어도 연사 중에는 끝수를 이어서 센다.
        double from = now - nextShot < 1 ? nextShot : now;
        nextShot = from + (inside ? burstGap : interval);
        lastShot = now;
        return true;
    }

    /** 점사 도중이면 남은 발 수. */
    public int burstLeft(int burst) {
        return fired == 0 ? 0 : burst - fired;
    }

    /** 총을 바꾸거나 장전했을 때. 발사 간격은 그대로 지킨다. */
    public void endBurst() {
        fired = 0;
    }

    public void delay(double until) {
        nextShot = Math.max(nextShot, until);
    }
}
