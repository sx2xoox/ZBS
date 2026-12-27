package zbs.client;

/** 밀면 출렁이다 제자리로 돌아오는 값. */
final class Spring {

    private static final double STEP = 1 / 480.0;

    private final double pace;
    private final double damping;
    private double value;
    private double speed;

    /**
     * @param pace    1초에 도는 각도(라디안). 클수록 빨리 돌아온다
     * @param damping 1이면 넘치지 않고, 작을수록 출렁인다
     */
    Spring(double pace, double damping) {
        this.pace = pace;
        this.damping = damping;
    }

    /** 가장 멀리 갔을 때 대략 peak만큼 밀리도록 친다. */
    void hit(double peak) {
        speed += peak * pace * Math.exp(damping * 0.9);
    }

    void set(double to) {
        value = to;
        speed = 0;
    }

    void step(double goal, double seconds) {
        for (double left = seconds; left > 0; left -= STEP) {
            double dt = Math.min(left, STEP);
            speed += ((goal - value) * pace * pace - 2 * damping * pace * speed) * dt;
            value += speed * dt;
        }
    }

    float get() {
        return (float) value;
    }
}
