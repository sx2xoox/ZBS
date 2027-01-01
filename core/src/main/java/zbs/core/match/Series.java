package zbs.core.match;

import java.util.HashMap;
import java.util.Map;

/** 먼저 정해진 수를 이기면 끝나는 승부. */
public final class Series {

    private final int target;
    private final Map<Squad, Integer> wins = new HashMap<>();
    private int round;
    private Squad lastWinner;

    public Series(int target) {
        this.target = target;
    }

    public int startRound() {
        return ++round;
    }

    /** @param winner 무승부면 null */
    public void endRound(Squad winner) {
        lastWinner = winner;
        if (winner != null) {
            wins.merge(winner, 1, Integer::sum);
        }
    }

    public int round() {
        return round;
    }

    public int wins(Squad squad) {
        return wins.getOrDefault(squad, 0);
    }

    /** 직전 라운드를 진 편인지. */
    public boolean lostLast(Squad squad) {
        return lastWinner != null && !lastWinner.equals(squad);
    }

    /** 아직 끝나지 않았으면 null. */
    public Squad champion() {
        return lastWinner != null && wins(lastWinner) >= target ? lastWinner : null;
    }
}
