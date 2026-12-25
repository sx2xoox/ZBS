package zbs.core.weapon;

import zbs.core.weapon.WeaponSpec.FireMode;

/**
 * 우클릭 신호를 방아쇠로 바꾼다.
 *
 * <p>클라이언트는 우클릭을 누르고 있으면 4틱마다 신호를 보낼 뿐, 떼는 순간을 알려주지 않는다.
 * 그래서 자동 화기는 신호가 연달아 두 번 오면 누르고 있다고 보고 다음 신호 예정 시각까지 연사한다.
 * 한 번만 클릭하면 한 발만 나간다.
 */
public final class Trigger {

    private static final int REPEAT_WINDOW = 6;
    private static final int HOLD_TICKS = 5;

    private long lastSignal = Long.MIN_VALUE / 2;
    private long holdUntil = Long.MIN_VALUE / 2;
    private long nextShot = Long.MIN_VALUE / 2;
    private boolean pending;

    public void signal(long now) {
        if (now == lastSignal) {
            return;
        }
        if (now - lastSignal <= REPEAT_WINDOW) {
            holdUntil = now + HOLD_TICKS;
        }
        lastSignal = now;
        pending = true;
    }

    /** 이번 틱에 쏴야 하면 true를 돌려주고 발사 간격을 시작한다. */
    public boolean poll(WeaponSpec spec, long now) {
        boolean pulled = pending || (spec.fireMode() == FireMode.AUTO && now <= holdUntil);
        if (!pulled || now < nextShot) {
            // 반자동 연타는 발사 간격이 끝날 때까지 한 발만 예약해 둔다.
            if (pending && now - lastSignal > REPEAT_WINDOW) {
                pending = false;
            }
            return false;
        }
        pending = false;
        nextShot = now + spec.fireIntervalTicks();
        return true;
    }

    public void release() {
        pending = false;
        holdUntil = Long.MIN_VALUE / 2;
    }
}
