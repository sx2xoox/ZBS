package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import zbs.core.augment.Tier;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.WeaponClass;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;

class ModMessageTest {

    private static final ModMessage.Cue CUE = new ModMessage.Cue("a:b", 1, 0.5f, 0.1f);
    private static final WeaponSpec SPEC = WeaponTest.spec(WeaponClass.FUN, FireMode.BURST, 3, 6,
            ReloadStyle.SINGLE);

    private static final List<ModMessage> SAMPLES = List.of(new ModMessage.Hello(2),
            new ModMessage.Catalog(List.of(new ModMessage.Gun("g", "총", "", List.of(CUE),
                    List.of(new ModMessage.TimedCue(0.5, CUE)))),
                    List.of(new ModMessage.Card("dash", Tier.SILVER, "대시", "효과", true, 5000, 1.5))),
            new ModMessage.Weapon(SPEC, 1),
            new ModMessage.Weapon(new WeaponSpec("p", WeaponClass.FUN, "감자", 1, FireMode.SEMI, 1, 5, 0, 1, 1, 1, 10,
                    5, 1, 1, 1, 1, ReloadStyle.MAGAZINE, 5, new RecoilSpec(0, 0, 1, 0, 0), 0, 1, false, false, false,
                    false, 0, new WeaponSpec.Projectile(1.5, 0.04, 2, 3)), 0.1),
            new ModMessage.Ammo(3), new ModMessage.Reloading(40), new ModMessage.Hit(ModMessage.HitKind.KILL),
            new ModMessage.Kill("", null, "", "자기장", false, "b", Side.RUST),
            new ModMessage.Stage(ModMessage.Phase.GAS, 3, 1, 2, 5000, "맵", "말"),
            new ModMessage.Roster(List.of(new ModMessage.Member("a", 5, null, false, true, true, 1, 2,
                    List.of("dash")))),
            new ModMessage.Offer(List.of("a", "b", "c"), 12000),
            new ModMessage.Kit(List.of(new ModMessage.Slot("smoke", 1, 0))),
            new ModMessage.Outline(List.of(1, 2), 600), new ModMessage.Screen(ModMessage.Effect.FLASH, 0.5f),
            new ModMessage.Summary(Side.OLIVE, 5, 3, List.of(new ModMessage.Award("MVP", "a", Side.OLIVE, "5킬",
                    List.of("dash")))),
            new ModMessage.Aim(true), new ModMessage.Shot(10, -5), new ModMessage.UseAbility("dash"),
            new ModMessage.Pick(2), new ModMessage.Join(ModMessage.Wish.AUTO), new ModMessage.Ready(true),
            new ModMessage.CycleMap(), new ModMessage.TryGun("g"),
            new ModMessage.WatchPostures(), new ModMessage.Posture(7, true, 40, 1200, 1190, 1.5f, false),
            new ModMessage.Zone(400.5, -3.5, 72, 0, 24000, 500),
            new ModMessage.Format(true, List.of(new ModMessage.Score("a", 3), new ModMessage.Score("b", 1))),
            new ModMessage.CycleFormat(), new ModMessage.Bots("보통", List.of("봇 1")), new ModMessage.CycleBots(), new ModMessage.Fill(true), new ModMessage.CycleFill(),
            new ModMessage.Struck(-170.5f, 0.4f),
            new ModMessage.Death("a", Side.RUST, "g", "", true, 23, 58, 100, 42, List.of("dash")),
            new ModMessage.Ranking(List.of(new ModMessage.Rank("a", 5, 3, 20, 11, 6, "g"))));

    @Test
    void everyMessageSurvivesTheTrip() throws IOException {
        for (ModMessage message : SAMPLES) {
            assertEquals(message, ModMessage.decode(ModMessage.encode(message)));
        }
        assertEquals(ModMessage.TYPES.size(), SAMPLES.stream().map(Object::getClass).distinct().count());
    }

    @Test
    void brokenDataIsRejected() {
        byte[] shot = ModMessage.encode(new ModMessage.Shot(1, 2));
        assertThrows(IOException.class, () -> ModMessage.decode(Arrays.copyOf(shot, shot.length - 1)));
        assertThrows(IOException.class, () -> ModMessage.decode(new byte[] {99}));
        assertThrows(IOException.class, () -> ModMessage.decode(new byte[] {0, 0}));
        assertThrows(IOException.class, () -> ModMessage.decode(ModMessage.encode(
                new ModMessage.Shot(Float.NaN, 0))));
    }
}
