package zbs.core.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModWeaponTest {

    @Test
    void 매_틱_요청해도_평균_연사_속도를_넘지_못한다() {
        Cadence cadence = new Cadence();
        int shots = 0;
        for (int tick = 0; tick < 200; tick++) {
            shots += cadence.allow(tick, 4) ? 1 : 0;
        }
        assertTrue(shots <= 51, "200틱에 " + shots + "발");
    }

    @Test
    void 몰려_온_요청은_두_발까지_받는다() {
        Cadence cadence = new Cadence();
        assertTrue(cadence.allow(10, 3));
        assertTrue(cadence.allow(10, 3));
        assertFalse(cadence.allow(10, 3));
    }

    @Test
    void 반동은_복귀_비율만큼만_돌아오고_프레임_수에_좌우되지_않는다() {
        RecoilSpec spec = new RecoilSpec(2.0, 0.5, 4, 0.75, 0.5);
        for (int fps : new int[] {30, 60, 240}) {
            SmoothRecoil recoil = new SmoothRecoil();
            recoil.kick(spec, false, 0);
            double pitch = 0;
            double peak = 0;
            for (int i = 0; i < fps * 3; i++) {
                pitch += recoil.step(1.0 / fps).pitch();
                peak = Math.min(peak, pitch);
            }
            assertEquals(-0.5, pitch, 0.01, fps + "fps");
            assertTrue(peak < -1.5, fps + "fps 최고점 " + peak);
        }
    }

    @Test
    void 서버_확인_전에는_쏜_발을_빼고_센다() {
        AmmoPrediction ammo = new AmmoPrediction();
        ammo.reset(3, 0);
        ammo.shot(1);
        ammo.shot(3);
        assertEquals(1, ammo.left());
        ammo.sync(2, 4);
        assertEquals(1, ammo.left());
        ammo.sync(1, 6);
        assertEquals(1, ammo.left());
        ammo.shot(7);
        ammo.sync(30, 40);
        assertEquals(30, ammo.left());
    }

    @Test
    void 서버가_받지_않은_발은_잠시_뒤_돌려놓는다() {
        AmmoPrediction ammo = new AmmoPrediction();
        ammo.reset(5, 0);
        ammo.shot(1);
        ammo.sync(5, 30);
        assertEquals(5, ammo.left());
    }
}
