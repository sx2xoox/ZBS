package zbs.core.weapon;

/** 피해량, 헤드샷, 탄 퍼짐 계산. */
public final class Ballistics {

    private Ballistics() {
    }

    public static double damage(WeaponSpec spec, double distance, boolean headshot) {
        double factor = 1.0;
        if (distance > spec.falloffStart()) {
            double span = spec.range() - spec.falloffStart();
            double t = span <= 0 ? 1.0 : Math.min(1.0, (distance - spec.falloffStart()) / span);
            factor = 1.0 - t * (1.0 - spec.falloffMin());
        }
        return spec.damage() * factor * (headshot ? spec.headMultiplier() : 1.0);
    }

    /** @param headFraction 키에서 머리가 차지하는 비율 */
    public static boolean isHeadshot(double hitY, double feetY, double height, double headFraction) {
        return hitY >= feetY + height * (1.0 - headFraction);
    }

    /** @param bloom 연사로 벌어진 정도. {@link Bloom} */
    public static double spreadDegrees(WeaponSpec spec, boolean aiming, boolean moving, double bloom) {
        double base = aiming ? spec.spreadAim() : spec.spreadHip();
        return base * (moving ? spec.movingFactor() : 1) + bloom * (aiming ? 0.35 : 1);
    }

    /** 벽 면의 법선을 기준으로 튕긴 방향. */
    public static double[] reflect(double x, double y, double z, double nx, double ny, double nz) {
        double twice = 2 * (x * nx + y * ny + z * nz);
        return new double[] {x - twice * nx, y - twice * ny, z - twice * nz};
    }

    /**
     * 단위 방향 벡터를 원뿔 안에서 벌린다.
     *
     * @param u 0~1 난수, 중심에서 벗어나는 정도
     * @param v 0~1 난수, 원 둘레의 위치
     */
    public static double[] deviate(double x, double y, double z, double spreadDegrees, double u, double v) {
        double angle = Math.toRadians(spreadDegrees) * Math.sqrt(u);
        double around = 2 * Math.PI * v;
        // 방향과 수직인 두 축. 거의 수직으로 볼 때는 기준 축을 바꿔 0 벡터를 피한다.
        double[] a = Math.abs(y) > 0.99 ? unit(0, z, -y) : unit(-z, 0, x);
        double bx = y * a[2] - z * a[1];
        double by = z * a[0] - x * a[2];
        double bz = x * a[1] - y * a[0];
        double cos = Math.cos(angle);
        double s1 = Math.sin(angle) * Math.cos(around);
        double s2 = Math.sin(angle) * Math.sin(around);
        return new double[] {
                x * cos + a[0] * s1 + bx * s2,
                y * cos + a[1] * s1 + by * s2,
                z * cos + a[2] * s1 + bz * s2};
    }

    private static double[] unit(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / length, y / length, z / length};
    }
}
