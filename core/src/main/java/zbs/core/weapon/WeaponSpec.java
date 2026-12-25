package zbs.core.weapon;

/** 총기 하나의 순수 수치. 소리·모델 같은 표현 정보는 플러그인 쪽에서 붙인다. */
public record WeaponSpec(
        String id,
        String ammoId,
        int magazineSize,
        FireMode fireMode,
        int fireIntervalTicks,
        int pellets,
        double damage,
        double headshotMultiplier,
        double range,
        double falloffStart,
        double falloffMinFactor,
        double hipSpreadDegrees,
        double aimSpreadDegrees,
        double movingSpreadFactor,
        ReloadStyle reloadStyle,
        int reloadTicks,
        RecoilSpec recoil,
        String noiseId) {

    public WeaponSpec {
        require(magazineSize > 0, id, "magazine", "1 이상");
        require(fireIntervalTicks > 0, id, "fire-interval-ticks", "1 이상");
        require(pellets > 0, id, "pellets", "1 이상");
        require(damage > 0, id, "damage", "0보다 커야 함");
        require(headshotMultiplier >= 1, id, "headshot-multiplier", "1 이상");
        require(range > 0, id, "range", "0보다 커야 함");
        require(falloffStart >= 0 && falloffStart <= range, id, "falloff-start", "0~range");
        require(falloffMinFactor >= 0 && falloffMinFactor <= 1, id, "falloff-min-factor", "0~1");
        require(hipSpreadDegrees >= 0 && aimSpreadDegrees >= 0, id, "spread", "0 이상");
        require(movingSpreadFactor >= 1, id, "moving-spread-factor", "1 이상");
        require(reloadTicks > 0, id, "reload.ticks", "1 이상");
    }

    private static void require(boolean ok, String id, String key, String rule) {
        if (!ok) {
            throw new IllegalArgumentException(id + "." + key + " 값이 잘못됨 (" + rule + ")");
        }
    }

    public enum FireMode { SEMI, AUTO }

    /** MAGAZINE은 한 번에 교체, SINGLE은 한 발씩 장전하며 도중에 끊고 쏠 수 있다. */
    public enum ReloadStyle { MAGAZINE, SINGLE }
}
