package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import zbs.core.loot.LootTable;
import zbs.core.loot.RefillClock;
import zbs.core.noise.NoiseBus;
import zbs.core.noise.NoiseEvent;
import zbs.core.noise.NoiseMeter;
import zbs.core.noise.NoiseProfile;
import zbs.core.zone.BoxZoneResolver;
import zbs.core.zone.Zone;

class WorldLogicTest {

    @Test
    void noiseFadesToZeroAtItsRadius() {
        var event = new NoiseEvent(new UUID(0, 1), 0, 64, 0, new NoiseProfile(40, 0.8), null);
        assertEquals(0.8, event.loudnessAt(0, 64, 0), 1e-9);
        assertEquals(0.4, event.loudnessAt(20, 64, 0), 1e-9);
        assertEquals(0.0, event.loudnessAt(40, 64, 0), 1e-9);
    }

    @Test
    void silentNoiseIsNotDelivered() {
        NoiseBus bus = new NoiseBus();
        List<NoiseEvent> heard = new ArrayList<>();
        bus.subscribe(heard::add);
        bus.publish(new NoiseEvent(new UUID(0, 1), 0, 0, 0, new NoiseProfile(0, 1), null));
        bus.publish(new NoiseEvent(new UUID(0, 1), 0, 0, 0, new NoiseProfile(5, 1), null));
        assertEquals(1, heard.size());
    }

    @Test
    void meterKeepsLoudestNoiseUntilItExpires() {
        NoiseMeter meter = new NoiseMeter(20);
        meter.record(80, 0);
        meter.record(10, 5);
        assertEquals(80, meter.radius(19));
        assertEquals(0, meter.radius(20));
        meter.record(10, 25);
        assertEquals(10, meter.radius(26));
    }

    @Test
    void lootStaysInRangeWithoutRepeats() {
        LootTable table = new LootTable("t", 2, 4, List.of(
                new LootTable.Entry("a", 90, 1, 3),
                new LootTable.Entry("b", 9, 5, 5),
                new LootTable.Entry("c", 1, 1, 1)));
        Random random = new Random(3);
        for (int i = 0; i < 1000; i++) {
            var drops = table.roll(random);
            assertTrue(drops.size() >= 2 && drops.size() <= 3);
            var ids = new HashSet<String>();
            for (var drop : drops) {
                assertTrue(ids.add(drop.item()));
                assertTrue(drop.amount() >= 1 && drop.amount() <= 5);
            }
        }
    }

    @Test
    void refillIsClaimedOncePerInterval() {
        RefillClock clock = new RefillClock(0);
        assertTrue(clock.claim(1000, 500));
        assertFalse(clock.claim(1499, 500));
        assertTrue(clock.claim(1500, 500));
    }

    @Test
    void zoneBoxesIncludeTheirEdgeBlocksAndFirstMatchWins() {
        Zone inner = new Zone("inner", "안", 2, "t2", Map.of());
        Zone outer = new Zone("outer", "밖", 1, "t1", Map.of());
        var zones = new BoxZoneResolver(List.of(
                new BoxZoneResolver.Box("w", 0, 0, 10, 10, inner),
                new BoxZoneResolver.Box("w", -50, -50, 50, 50, outer)));
        assertEquals(inner, zones.at("w", 10.9, 10.9).orElseThrow());
        assertEquals(outer, zones.at("w", 11.0, 5).orElseThrow());
        assertTrue(zones.at("other", 5, 5).isEmpty());
        assertTrue(zones.at("w", 51.5, 0).isEmpty());
    }
}
