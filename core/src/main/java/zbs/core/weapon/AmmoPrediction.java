package zbs.core.weapon;

/** 서버가 줄인 장전 수가 도착하기 전까지, 모드가 이미 쏜 발을 빼고 센다. */
public final class AmmoPrediction {

    private static final int EXPIRE_TICKS = 20;

    private int known;
    private int unconfirmed;
    private long lastChange;

    /** 매 틱 아이템에 적힌 장전 수를 알려준다. */
    public void sync(int rounds, long now) {
        if (rounds != known) {
            unconfirmed = rounds < known ? Math.max(0, unconfirmed - (known - rounds)) : 0;
            known = rounds;
            lastChange = now;
        } else if (now - lastChange > EXPIRE_TICKS) {
            unconfirmed = 0;
        }
    }

    /** 총을 바꿔 들었을 때. */
    public void reset(int rounds, long now) {
        known = rounds;
        unconfirmed = 0;
        lastChange = now;
    }

    public void shot(long now) {
        unconfirmed++;
        lastChange = now;
    }

    public int left() {
        return known - unconfirmed;
    }
}
