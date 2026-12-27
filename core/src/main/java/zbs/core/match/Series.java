package zbs.core.match;

/** 먼저 정해진 수를 이기면 끝나는 승부. */
public final class Series {

    private final int target;
    private final int[] wins = new int[Side.values().length];
    private int round;
    private Side lastWinner;

    public Series(int target) {
        this.target = target;
    }

    public int startRound() {
        return ++round;
    }

    /** @param winner 무승부면 null */
    public void endRound(Side winner) {
        lastWinner = winner;
        if (winner != null) {
            wins[winner.ordinal()]++;
        }
    }

    public int round() {
        return round;
    }

    public int wins(Side side) {
        return wins[side.ordinal()];
    }

    /** 직전 라운드를 진 팀인지. */
    public boolean lostLast(Side side) {
        return lastWinner != null && lastWinner != side;
    }

    /** 아직 끝나지 않았으면 null. */
    public Side champion() {
        for (Side side : Side.values()) {
            if (wins(side) >= target) {
                return side;
            }
        }
        return null;
    }
}
