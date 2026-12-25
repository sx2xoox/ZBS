package zbs.core.zombie;

/** 좀비 수 상한. 하나라도 차면 스폰하지 않는다. */
public record SpawnBudget(int global, int perChunk, int perPlayer) {

    public SpawnBudget {
        if (global < 0 || perChunk < 0 || perPlayer < 0) {
            throw new IllegalArgumentException("스폰 상한은 0 이상이어야 함");
        }
    }

    public boolean allowsReinforcement(int total, int inChunk) {
        return total < global && inChunk < perChunk;
    }

    public boolean allowsAmbient(int total, int inChunk, int nearPlayer) {
        return allowsReinforcement(total, inChunk) && nearPlayer < perPlayer;
    }
}
