package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.Bloom;
import zbs.core.weapon.Cadence;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.Reload;
import zbs.core.weapon.SmoothRecoil;
import zbs.core.weapon.WeaponClass;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;

class WeaponTest {

    static WeaponSpec spec(WeaponClass type, FireMode mode, int burst, double interval, ReloadStyle style) {
        return new WeaponSpec("t", type, "시험", 6, mode, burst, interval, burst > 1 ? 1.2 : 0, 1, 20, 2, 100, 20, 0.5,
                2, 0.5, 1.5, style, 10, new RecoilSpec(1, 0.5, 5, 0.6, 0.7), 0.2, 1.5, false, false, false, false, 0,
                null);
    }

    /** 이르거나 늦게 도착해도 10초 평균은 총의 한도를 넘지 못한다. */
    @Test
    void jitterDoesNotRaiseRateOfFire() {
        Cadence cadence = new Cadence(3);
        java.util.Random random = new java.util.Random(7);
        int shots = 0;
        for (double t = 0; t < 200; t += 0.25) {
            if (cadence.shoot(t + random.nextDouble() * 0.2, FireMode.AUTO, 1, 1.5, 0)) {
                shots++;
            }
        }
        assertTrue(shots <= 200 / 1.5 + 4, "쏜 수 " + shots);
        assertTrue(shots >= 200 / 1.5 - 4, "쏜 수 " + shots);
    }

    @Test
    void burstPausesAfterThirdShot() {
        Cadence cadence = new Cadence(0);
        double now = 0;
        double[] at = new double[6];
        for (int i = 0; i < 6; now += 0.05) {
            if (cadence.shoot(now, FireMode.BURST, 3, 6, 1.2)) {
                at[i++] = now;
            }
        }
        assertEquals(1.2, at[1] - at[0], 0.11);
        assertEquals(1.2, at[2] - at[1], 0.11);
        assertEquals(6, at[3] - at[2], 0.11);
    }

    @Test
    void singleReloadLoadsOneAtATime() {
        Reload reload = new Reload(spec(WeaponClass.SHOTGUN, FireMode.SEMI, 1, 10, ReloadStyle.SINGLE), 0);
        assertEquals(0, reload.tick(9, 4).rounds());
        assertEquals(new Reload.Step(1, false), reload.tick(10, 4));
        assertEquals(new Reload.Step(1, true), reload.tick(20, 5));
    }

    @Test
    void damageFallsOffAndHeadshotMultiplies() {
        WeaponSpec spec = spec(WeaponClass.RIFLE, FireMode.AUTO, 1, 2, ReloadStyle.MAGAZINE);
        assertEquals(20, Ballistics.damage(spec, 20, false), 1e-9);
        assertEquals(10, Ballistics.damage(spec, 100, false), 1e-9);
        assertEquals(40, Ballistics.damage(spec, 5, true), 1e-9);
        assertTrue(Ballistics.isHeadshot(1.5, 0, 1.8, 0.22));
        assertFalse(Ballistics.isHeadshot(1.3, 0, 1.8, 0.22));
    }

    @Test
    void reflectionKeepsSpeed() {
        double[] r = Ballistics.reflect(0.6, -0.8, 0, 0, 1, 0);
        assertEquals(0.6, r[0], 1e-9);
        assertEquals(0.8, r[1], 1e-9);
    }

    @Test
    void bloomGrowsThenSettles() {
        WeaponSpec spec = spec(WeaponClass.SMG, FireMode.AUTO, 1, 1.5, ReloadStyle.MAGAZINE);
        Bloom bloom = new Bloom();
        for (int i = 0; i < 20; i++) {
            bloom.shot(i * 1.5, spec);
        }
        double hot = bloom.value(30);
        assertTrue(hot > 0.5);
        assertTrue(bloom.value(60) < hot * 0.05);
    }

    @Test
    void recoilReturnsOnlyPartOfTheKick() {
        SmoothRecoil recoil = new SmoothRecoil();
        recoil.kick(new RecoilSpec(2, 0, 5, 0.6, 1), false, 1, 0);
        double pitch = 0;
        for (int i = 0; i < 300; i++) {
            pitch += recoil.step(1 / 60.0).pitch();
        }
        assertEquals(-0.8, pitch, 0.02);
    }
}
