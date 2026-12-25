package zbs.core.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;

class WeaponLogicTest {

    private static final RecoilSpec RECOIL = new RecoilSpec(2.0, 0.5, 4, 0.5, 0.5);

    private static WeaponSpec spec(FireMode mode, int interval, ReloadStyle style, int magazine) {
        return new WeaponSpec("test", "ammo", magazine, mode, interval, 1, 10, 2.0, 100, 50, 0.4,
                3, 1, 1.5, style, 20, RECOIL, "shot");
    }

    private static List<Long> shots(WeaponSpec spec, long until, long... signals) {
        Trigger trigger = new Trigger();
        List<Long> fired = new ArrayList<>();
        for (long tick = 0; tick <= until; tick++) {
            for (long signal : signals) {
                if (signal == tick) {
                    trigger.signal(tick);
                }
            }
            if (trigger.poll(spec, tick)) {
                fired.add(tick);
            }
        }
        return fired;
    }

    @Test
    void singleClickOnAutomaticFiresOnce() {
        assertEquals(List.of(0L), shots(spec(FireMode.AUTO, 2, ReloadStyle.MAGAZINE, 30), 30, 0));
    }

    @Test
    void heldAutomaticFiresAtItsOwnCadenceAndStops() {
        List<Long> fired = shots(spec(FireMode.AUTO, 2, ReloadStyle.MAGAZINE, 30), 40, 0, 4, 8, 12);
        assertEquals(List.of(0L, 4L, 6L, 8L, 10L, 12L, 14L, 16L), fired);
    }

    @Test
    void semiAutomaticNeverExceedsFireInterval() {
        List<Long> fired = shots(spec(FireMode.SEMI, 5, ReloadStyle.MAGAZINE, 12), 40, 0, 2, 4, 6, 8);
        assertEquals(List.of(0L, 5L, 10L), fired);
    }

    @Test
    void duplicateSignalsInOneTickDoNotCountAsHolding() {
        assertEquals(List.of(3L), shots(spec(FireMode.AUTO, 1, ReloadStyle.MAGAZINE, 30), 20, 3, 3));
    }

    @Test
    void damageFallsOffLinearlyAndDoublesOnHeadshot() {
        WeaponSpec spec = spec(FireMode.SEMI, 5, ReloadStyle.MAGAZINE, 12);
        assertEquals(10.0, Ballistics.damage(spec, 50, false), 1e-9);
        assertEquals(7.0, Ballistics.damage(spec, 75, false), 1e-9);
        assertEquals(4.0, Ballistics.damage(spec, 100, false), 1e-9);
        assertEquals(20.0, Ballistics.damage(spec, 10, true), 1e-9);
    }

    @Test
    void headIsTheTopFractionOfTheBody() {
        assertTrue(Ballistics.isHeadshot(65.6, 64, 2.0, 0.25));
        assertFalse(Ballistics.isHeadshot(65.4, 64, 2.0, 0.25));
    }

    @Test
    void spreadStaysInsideConeForEveryDirection() {
        Random random = new Random(7);
        double[][] directions = {{1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0.6, 0.0, 0.8}};
        for (double[] d : directions) {
            for (int i = 0; i < 500; i++) {
                double[] out = Ballistics.deviate(d[0], d[1], d[2], 4.0, random.nextDouble(), random.nextDouble());
                double length = Math.sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2]);
                double dot = out[0] * d[0] + out[1] * d[1] + out[2] * d[2];
                assertEquals(1.0, length, 1e-9);
                assertTrue(Math.toDegrees(Math.acos(Math.min(1, dot))) <= 4.0 + 1e-6);
            }
        }
    }

    @Test
    void magazineReloadMovesOnlyWhatReserveHas() {
        Reload reload = new Reload(spec(FireMode.SEMI, 5, ReloadStyle.MAGAZINE, 12), 100);
        assertEquals(new Reload.Step(0, false), reload.tick(119, 2, 6));
        assertEquals(new Reload.Step(6, true), reload.tick(120, 2, 6));
    }

    @Test
    void singleReloadLoadsOneShellPerStep() {
        Reload reload = new Reload(spec(FireMode.SEMI, 5, ReloadStyle.SINGLE, 3), 0);
        assertEquals(new Reload.Step(1, false), reload.tick(20, 1, 5));
        assertEquals(new Reload.Step(0, false), reload.tick(39, 2, 4));
        assertEquals(new Reload.Step(1, true), reload.tick(40, 2, 4));
    }

    @Test
    void reloadEndsWhenReserveIsGone() {
        Reload reload = new Reload(spec(FireMode.SEMI, 5, ReloadStyle.MAGAZINE, 12), 0);
        assertEquals(new Reload.Step(0, true), reload.tick(5, 2, 0));
    }

    @Test
    void recoilKicksUpThenRecoversConfiguredShare() {
        RecoilState state = new RecoilState();
        state.kick(RECOIL, false, 1.0);
        assertEquals(-2.0, state.step().pitch(), 1e-9);
        double recovered = 0;
        while (!state.idle()) {
            recovered += state.step().pitch();
        }
        assertEquals(1.0, recovered, 1e-9);
        assertEquals(RecoilState.Delta.ZERO, state.step());
    }

    @Test
    void invalidSpecNamesTheOffendingKey() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> spec(FireMode.SEMI, 5, ReloadStyle.MAGAZINE, 0));
        assertTrue(error.getMessage().contains("test.magazine"));
    }
}
