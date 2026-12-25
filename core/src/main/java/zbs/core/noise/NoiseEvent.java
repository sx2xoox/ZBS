package zbs.core.noise;

import java.util.UUID;

/**
 * 한 번 발생한 소음.
 *
 * @param source 소음을 낸 개체. 발전기처럼 주인이 없으면 null
 */
public record NoiseEvent(UUID world, double x, double y, double z, NoiseProfile profile, UUID source) {

    /** 해당 지점에서 들리는 크기. 음원에서 강도 그대로, 반경 끝에서 0으로 선형 감쇠한다. */
    public double loudnessAt(double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance >= profile.radius()) {
            return 0.0;
        }
        return profile.intensity() * (1.0 - distance / profile.radius());
    }
}
