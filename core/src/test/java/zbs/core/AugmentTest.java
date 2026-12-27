package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zbs.core.augment.Augment;
import zbs.core.augment.CardDraw;
import zbs.core.augment.Tier;
import zbs.core.augment.Tuned;
import zbs.core.augment.Tuning;
import zbs.core.weapon.WeaponClass;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;

class AugmentTest {

    private static final Map<Tier, Integer> ODDS = Map.of(Tier.SILVER, 50, Tier.GOLD, 35, Tier.PRISM, 15);
    private static final Tuning TUNING = new Tuning(Map.of(
            Augment.FUN_GOD, Map.of("normal-damage", 0.8, "normal-reload", 1.15),
            Augment.GLASS_CANNON, Map.of("damage", 1.6),
            Augment.FAST_RELOAD, Map.of("reload", 0.6, "magazine", 1.35),
            Augment.AVENGER, Map.of("rate", 1.4),
            Augment.TWIN_SHOT, Map.of("damage", 0.7, "recoil", 1.2)));

    @Test
    void thirtyOneAugmentsWithUniqueIds() {
        assertEquals(31, Augment.values().length);
        for (Augment augment : Augment.values()) {
            assertEquals(augment, Augment.byId(augment.id()));
        }
    }

    @Test
    void offeredCardsShareOneTierAndAreNew() {
        Random random = new Random(1);
        Map<Tier, Integer> seen = new EnumMap<>(Tier.class);
        for (int i = 0; i < 10_000; i++) {
            Set<Augment> owned = EnumSet.of(Augment.RICOCHET, Augment.PIERCE, Augment.CHAIN);
            List<Augment> cards = CardDraw.draw(ODDS, owned, 3, random);
            assertEquals(3, new HashSet<>(cards).size());
            assertEquals(1, cards.stream().map(Augment::tier).distinct().count());
            assertTrue(cards.stream().noneMatch(owned::contains));
            seen.merge(cards.getFirst().tier(), 1, Integer::sum);
        }
        assertEquals(5000, seen.get(Tier.SILVER), 250);
        assertEquals(1500, seen.get(Tier.PRISM), 250);
    }

    /** 한 등급을 거의 다 모아도 다른 등급으로 석 장을 채운다. */
    @Test
    void drawNeverRunsShort() {
        Set<Augment> owned = EnumSet.noneOf(Augment.class);
        Random random = new Random(2);
        for (int round = 0; round < 9; round++) {
            List<Augment> cards = CardDraw.draw(Map.of(Tier.PRISM, 1), owned, 3, random);
            assertEquals(3, cards.size());
            owned.add(cards.getFirst());
        }
    }

    @Test
    void funGodSwapsToysAndWeakensTheRest() {
        WeaponSpec toy = WeaponTest.spec(WeaponClass.FUN, FireMode.SEMI, 1, 10, ReloadStyle.MAGAZINE);
        WeaponSpec god = WeaponTest.spec(WeaponClass.FUN, FireMode.AUTO, 1, 1, ReloadStyle.MAGAZINE);
        Set<Augment> own = EnumSet.of(Augment.FUN_GOD);
        assertEquals(FireMode.AUTO, Tuned.apply(toy, god, own, false, TUNING).mode());
        WeaponSpec rifle = WeaponTest.spec(WeaponClass.RIFLE, FireMode.AUTO, 1, 2, ReloadStyle.MAGAZINE);
        WeaponSpec weak = Tuned.apply(rifle, null, own, false, TUNING);
        assertEquals(16, weak.damage(), 1e-9);
        assertEquals(12, weak.reloadTicks());
    }

    @Test
    void effectsStack() {
        WeaponSpec rifle = WeaponTest.spec(WeaponClass.RIFLE, FireMode.AUTO, 1, 2.8, ReloadStyle.MAGAZINE);
        WeaponSpec spec = Tuned.apply(rifle, null,
                EnumSet.of(Augment.GLASS_CANNON, Augment.TWIN_SHOT, Augment.FAST_RELOAD, Augment.AVENGER), true, TUNING);
        assertNotNull(spec);
        assertEquals(20 * 1.6 * 0.7, spec.damage(), 1e-9);
        assertEquals(2, spec.pellets());
        assertEquals(8, spec.magazine());
        assertEquals(6, spec.reloadTicks());
        assertEquals(2, spec.interval(), 1e-9);
    }
}
