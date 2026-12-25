package zbs.core.loot;

/** 상자 하나의 리젠 시각. 여는 순간에만 확인하므로 틱 비용이 없다. */
public final class RefillClock {

    private long readyAtMillis;

    public RefillClock(long readyAtMillis) {
        this.readyAtMillis = readyAtMillis;
    }

    public long readyAtMillis() {
        return readyAtMillis;
    }

    /** 채울 때가 됐으면 다음 시각을 예약하고 true를 돌려준다. */
    public boolean claim(long nowMillis, long intervalMillis) {
        if (nowMillis < readyAtMillis) {
            return false;
        }
        readyAtMillis = nowMillis + intervalMillis;
        return true;
    }
}
