package zbs.core.noise;

/** 행동 하나가 내는 소음의 반경(블록)과 강도(0~1). */
public record NoiseProfile(double radius, double intensity) {

    public NoiseProfile {
        if (!(radius >= 0)) {
            throw new IllegalArgumentException("소음 반경은 0 이상이어야 함: " + radius);
        }
        if (!(intensity >= 0 && intensity <= 1)) {
            throw new IllegalArgumentException("소음 강도는 0~1이어야 함: " + intensity);
        }
    }
}
