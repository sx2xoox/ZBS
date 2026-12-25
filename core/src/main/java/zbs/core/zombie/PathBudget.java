package zbs.core.zombie;

/** 틱당 경로 탐색 횟수 제한. */
public final class PathBudget {

    private final int perTick;
    private int left;

    public PathBudget(int perTick) {
        if (perTick < 1) {
            throw new IllegalArgumentException("틱당 경로 탐색 수는 1 이상이어야 함");
        }
        this.perTick = perTick;
        this.left = perTick;
    }

    public void nextTick() {
        left = perTick;
    }

    public boolean tryUse() {
        if (left == 0) {
            return false;
        }
        left--;
        return true;
    }

    public int used() {
        return perTick - left;
    }
}
