package zbs.core.augment;

import java.util.Locale;

/** 증강 31종. 이름과 설명, 수치는 augments.yml에 있다. */
public enum Augment {
    // 탄환
    RICOCHET(Tier.SILVER),
    LAST_ROUND(Tier.SILVER),
    SLOW_ROUND(Tier.SILVER),
    TWIN_SHOT(Tier.GOLD),
    PIERCE(Tier.GOLD),
    EXPLOSIVE(Tier.GOLD),
    CHAIN(Tier.PRISM),
    GRAVITY_ROUND(Tier.PRISM),
    HOMING(Tier.PRISM),
    RECOIL_MASTER(Tier.GOLD),
    // 기동과 지형
    DOUBLE_JUMP(Tier.SILVER),
    DASH(Tier.SILVER),
    BARRICADE(Tier.GOLD),
    LOW_GRAVITY(Tier.GOLD),
    JUMP_PAD(Tier.GOLD),
    WALL_KICK(Tier.SILVER),
    REVIVE_FLAG(Tier.PRISM),
    SMALL(Tier.PRISM),
    // 위험과 심리전
    GLASS_CANNON(Tier.GOLD),
    VAMPIRE(Tier.SILVER),
    AVENGER(Tier.SILVER),
    SMOKE(Tier.SILVER),
    FLASHBANG(Tier.SILVER),
    DECOY(Tier.GOLD),
    RADAR(Tier.GOLD),
    CAMOUFLAGE(Tier.PRISM),
    DICE(Tier.PRISM),
    MIRROR(Tier.GOLD),
    FAST_RELOAD(Tier.SILVER),
    REAPER(Tier.PRISM),
    FUN_GOD(Tier.PRISM);

    private final Tier tier;

    Augment(Tier tier) {
        this.tier = tier;
    }

    public Tier tier() {
        return tier;
    }

    /** 설정 파일과 통신에서 쓰는 이름. */
    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** 없는 이름이면 null. */
    public static Augment byId(String id) {
        for (Augment augment : values()) {
            if (augment.id().equals(id)) {
                return augment;
            }
        }
        return null;
    }
}
