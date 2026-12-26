package zbs.core.weapon;

/**
 * 모드가 보낸 발사 요청이 총의 연사 속도 안에 있는지 확인한다.
 *
 * <p>네트워크 사정으로 요청이 몰려 올 수 있어 조금 이른 것은 받아 주되, 이른 만큼 다음 발을 늦춰
 * 평균 속도가 총의 한도를 넘지 못하게 한다.
 */
public final class Cadence {

    private static final int EARLY_TICKS = 3;

    private long nextShot = Long.MIN_VALUE / 2;

    public boolean allow(long now, int intervalTicks) {
        if (now + EARLY_TICKS < nextShot) {
            return false;
        }
        nextShot = Math.max(nextShot, now) + intervalTicks;
        return true;
    }
}
