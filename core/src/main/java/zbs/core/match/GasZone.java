package zbs.core.match;

/** 시간이 다 되면 맵 가운데로 좁혀 오는 자기장. */
public record GasZone(double x, double z, double startRadius, double endRadius, int shrinkTicks,
                      double damagePerSecond, double damageGrowth) {

    /** @param age 좁혀 오기 시작한 뒤 흐른 틱 */
    public double radius(long age) {
        double t = Math.clamp(age / (double) shrinkTicks, 0, 1);
        return startRadius + (endRadius - startRadius) * t;
    }

    public boolean outside(double px, double pz, long age) {
        return Math.hypot(px - x, pz - z) > radius(age);
    }

    /** 오래 끌수록 세진다. */
    public double damage(long age) {
        return damagePerSecond + damageGrowth * age / 20.0;
    }
}
