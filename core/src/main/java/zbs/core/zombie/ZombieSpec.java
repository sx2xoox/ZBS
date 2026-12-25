package zbs.core.zombie;

/** 좀비 종류 하나의 행동 수치. 외형·울음소리는 플러그인 쪽에서 붙인다. */
public record ZombieSpec(
        String id,
        double health,
        double damage,
        double wanderSpeed,
        double investigateSpeed,
        double chaseSpeed,
        double sightRange,
        double hearingThreshold,
        double attackReach,
        int attackIntervalTicks,
        int memoryTicks,
        double headFraction,
        Lunge lunge,
        Scream scream) {

    public ZombieSpec {
        if (health <= 0 || damage < 0 || wanderSpeed <= 0 || investigateSpeed <= 0 || chaseSpeed <= 0
                || sightRange <= 0 || attackReach <= 0 || attackIntervalTicks < 1 || memoryTicks < 1) {
            throw new IllegalArgumentException(id + " 좀비 수치가 0 이하임");
        }
        if (headFraction <= 0 || headFraction >= 1 || hearingThreshold <= 0 || hearingThreshold > 1) {
            throw new IllegalArgumentException(id + " head-fraction과 hearing-threshold는 0~1이어야 함");
        }
    }

    /** 멀리서 몸을 날리는 공격. 쓰지 않는 종류는 null. */
    public record Lunge(double minDistance, double maxDistance, int cooldownTicks, double power) {
    }

    /** 플레이어를 보면 멈춰 서서 지르는 비명. 쓰지 않는 종류는 null. */
    public record Scream(int windupTicks, int cooldownTicks, int reinforcements, String reinforcementId,
                         String noiseId) {
    }
}
