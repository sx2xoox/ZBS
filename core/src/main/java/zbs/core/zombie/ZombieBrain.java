package zbs.core.zombie;

/**
 * 좀비 한 마리의 판단. 월드를 모르며, 감지 결과를 받아 할 일만 돌려준다.
 * 실제 이동과 공격은 플러그인의 ZombieDirector가 한다.
 */
public final class ZombieBrain {

    private static final double ARRIVED_SQUARED = 4.0;

    public enum State { IDLE, INVESTIGATE, CHASE, SCREAM }

    private final ZombieSpec spec;
    private State state = State.IDLE;
    private Point goal;
    private double heardLoudness;
    private boolean targetInSight;
    private long goalExpiresAt;
    private long nextAttack;
    private long nextLunge;
    private long nextScream;
    private long screamAt;

    public ZombieBrain(ZombieSpec spec) {
        this.spec = spec;
    }

    public ZombieSpec spec() {
        return spec;
    }

    public State state() {
        return state;
    }

    /** 소음을 들었을 때 호출한다. 반응했으면 true. */
    public boolean hear(double loudness, Point origin, long now) {
        if (loudness < spec.hearingThreshold() || targetInSight || state == State.SCREAM) {
            return false;
        }
        // 이미 더 큰 소리를 향해 가는 중이면 작은 소리에 흔들리지 않는다.
        if (state == State.INVESTIGATE && loudness < heardLoudness) {
            return false;
        }
        state = State.INVESTIGATE;
        goal = origin;
        heardLoudness = loudness;
        goalExpiresAt = now + spec.memoryTicks();
        return true;
    }

    /**
     * @param self   현재 위치
     * @param target 지금 보이는 가장 가까운 플레이어의 위치. 없으면 null
     */
    public Intent think(Point self, Point target, long now) {
        targetInSight = target != null;
        if (state == State.SCREAM) {
            if (now < screamAt) {
                return Intent.stand();
            }
            state = State.CHASE;
            return new Intent(Action.SCREAM, goal, 0);
        }
        if (target != null) {
            return engage(self, target, now);
        }
        if (state == State.IDLE) {
            return new Intent(Action.WANDER, null, spec.wanderSpeed());
        }
        if (now >= goalExpiresAt || self.distanceSquared(goal) <= ARRIVED_SQUARED) {
            state = State.IDLE;
            goal = null;
            heardLoudness = 0;
            return Intent.stand();
        }
        // 추격 중 시야를 놓치면 마지막으로 본 자리까지 간다.
        return new Intent(Action.MOVE, goal,
                state == State.CHASE ? spec.chaseSpeed() : spec.investigateSpeed());
    }

    private Intent engage(Point self, Point target, long now) {
        goal = target;
        heardLoudness = 0;
        goalExpiresAt = now + spec.memoryTicks();
        ZombieSpec.Scream scream = spec.scream();
        if (scream != null && now >= nextScream) {
            state = State.SCREAM;
            screamAt = now + scream.windupTicks();
            nextScream = now + scream.cooldownTicks();
            return new Intent(Action.WINDUP, target, 0);
        }
        state = State.CHASE;
        double distanceSquared = self.distanceSquared(target);
        if (distanceSquared <= spec.attackReach() * spec.attackReach()) {
            if (now < nextAttack) {
                return Intent.stand();
            }
            nextAttack = now + spec.attackIntervalTicks();
            return new Intent(Action.ATTACK, target, 0);
        }
        ZombieSpec.Lunge lunge = spec.lunge();
        if (lunge != null && now >= nextLunge
                && distanceSquared >= lunge.minDistance() * lunge.minDistance()
                && distanceSquared <= lunge.maxDistance() * lunge.maxDistance()) {
            nextLunge = now + lunge.cooldownTicks();
            return new Intent(Action.LUNGE, target, lunge.power());
        }
        return new Intent(Action.MOVE, target, spec.chaseSpeed());
    }

    public enum Action { STAND, WANDER, MOVE, ATTACK, LUNGE, WINDUP, SCREAM }

    /** @param amount MOVE·WANDER는 속도 배율, LUNGE는 도약 세기 */
    public record Intent(Action action, Point goal, double amount) {
        static Intent stand() {
            return new Intent(Action.STAND, null, 0);
        }
    }

    public record Point(double x, double y, double z) {
        public double distanceSquared(Point other) {
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
