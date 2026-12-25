package zbs.core.noise;

/** 한 플레이어가 방금 낸 소음 반경. 큰 소음은 잠시 유지되고, 유지 시간이 지나면 사라진다. */
public final class NoiseMeter {

    private final int holdTicks;
    private double radius;
    private long expiresAt = Long.MIN_VALUE;

    public NoiseMeter(int holdTicks) {
        this.holdTicks = holdTicks;
    }

    public void record(double newRadius, long now) {
        if (now >= expiresAt || newRadius >= radius) {
            radius = newRadius;
            expiresAt = now + holdTicks;
        }
    }

    public double radius(long now) {
        return now < expiresAt ? radius : 0.0;
    }
}
