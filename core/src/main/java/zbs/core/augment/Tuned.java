package zbs.core.augment;

import java.util.Set;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.WeaponClass;
import zbs.core.weapon.WeaponSpec;

/** 증강을 반영한 총 수치를 만든다. */
public final class Tuned {

    private Tuned() {
    }

    /**
     * @param funGod  예능의 신이 있을 때 재미용 총이 바뀌는 모습. 일반 총이면 null
     * @param avenged 복수자 발동 중
     */
    public static WeaponSpec apply(WeaponSpec base, WeaponSpec funGod, Set<Augment> augments, boolean avenged,
                                   Tuning tuning) {
        boolean god = augments.contains(Augment.FUN_GOD);
        WeaponSpec s = god && base.type() == WeaponClass.FUN && funGod != null ? funGod : base;
        double damage = s.damage();
        double reload = s.reloadTicks();
        double magazine = s.magazine();
        double interval = s.interval();
        double burstGap = s.burstGap();
        int pellets = s.pellets();
        double recoil = 1;
        if (god && s.type() != WeaponClass.FUN) {
            damage *= tuning.get(Augment.FUN_GOD, "normal-damage");
            reload *= tuning.get(Augment.FUN_GOD, "normal-reload");
        }
        if (augments.contains(Augment.TWIN_SHOT)) {
            pellets *= 2;
            damage *= tuning.get(Augment.TWIN_SHOT, "damage");
            recoil *= tuning.get(Augment.TWIN_SHOT, "recoil");
        }
        if (augments.contains(Augment.GLASS_CANNON)) {
            damage *= tuning.get(Augment.GLASS_CANNON, "damage");
        }
        if (augments.contains(Augment.FAST_RELOAD)) {
            reload *= tuning.get(Augment.FAST_RELOAD, "reload");
            magazine = Math.max(magazine + 1, Math.round(magazine * tuning.get(Augment.FAST_RELOAD, "magazine")));
        }
        if (avenged) {
            double rate = tuning.get(Augment.AVENGER, "rate");
            interval = Math.max(1, interval / rate);
            burstGap = burstGap == 0 ? 0 : Math.max(1, burstGap / rate);
        }
        RecoilSpec r = s.recoil();
        return new WeaponSpec(s.id(), s.type(), s.name(), (int) magazine, s.mode(), s.burst(), interval, burstGap,
                pellets, damage, s.headMultiplier(), s.range(), s.falloffStart(), s.falloffMin(), s.spreadHip(),
                s.spreadAim(), s.movingFactor(), s.reloadStyle(), Math.max(1, (int) Math.round(reload)),
                new RecoilSpec(r.pitchDegrees() * recoil, r.yawDegrees() * recoil, r.recoverTicks(),
                        r.recoverFactor(), r.aimFactor()),
                s.aimSlow(), s.zoom(), s.scope(), s.quiet(), s.smoke(), s.confetti(), s.knockback(), s.projectile());
    }
}
