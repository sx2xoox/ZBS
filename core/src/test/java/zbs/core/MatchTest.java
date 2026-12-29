package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import zbs.core.match.GasZone;
import zbs.core.match.GunDraw;
import zbs.core.match.Series;
import zbs.core.match.Side;
import zbs.core.match.Squad;
import zbs.core.match.Teams;

class MatchTest {

    private static final Squad OLIVE = Squad.team(Side.OLIVE);
    private static final Squad RUST = Squad.team(Side.RUST);

    /** 개인전은 옷 색이 같아도 사람마다 따로 센다. */
    @Test
    void everyoneForThemselves() {
        Series series = new Series(2);
        for (String winner : List.of("a", "b", "c", "b")) {
            assertNull(series.champion());
            series.startRound();
            series.endRound(Squad.alone(winner));
        }
        assertEquals(Squad.alone("b"), series.champion());
        assertEquals(1, series.wins(Squad.alone("a")));
        assertEquals(0, series.wins(RUST));
        assertTrue(series.lostLast(Squad.alone("a")));
    }

    @Test
    void firstToFiveWins() {
        Series series = new Series(5);
        for (int i = 0; i < 4; i++) {
            series.startRound();
            series.endRound(OLIVE);
            assertNull(series.champion());
        }
        series.startRound();
        series.endRound(null);
        assertFalse(series.lostLast(RUST));
        series.startRound();
        series.endRound(OLIVE);
        assertEquals(OLIVE, series.champion());
        assertTrue(series.lostLast(RUST));
        assertFalse(series.lostLast(OLIVE));
        assertEquals(6, series.round());
    }

    /** 35정이 고르게 나오고 같은 총이 잇달아 나오지 않는다. */
    @Test
    void gunsAreDrawnEvenly() {
        List<String> guns = IntStream.range(0, 35).mapToObj(i -> "g" + i).toList();
        GunDraw draw = new GunDraw(guns, new Random(3));
        Map<String, Integer> seen = new HashMap<>();
        String last = null;
        for (int i = 0; i < 35_000; i++) {
            String gun = draw.next();
            assertNotEquals(last, gun);
            last = gun;
            seen.merge(gun, 1, Integer::sum);
        }
        assertEquals(35, seen.size());
        seen.forEach((gun, count) -> assertEquals(1000, count, 150, gun));
    }

    @Test
    void autoFillsTheSmallerTeam() {
        Map<String, Side> wishes = new LinkedHashMap<>();
        wishes.put("a", Side.RUST);
        wishes.put("b", null);
        wishes.put("c", null);
        wishes.put("d", null);
        Map<String, Side> teams = Teams.split(wishes, 4, false);
        assertEquals(2, teams.values().stream().filter(s -> s == Side.RUST).count());
        assertEquals(Side.RUST, teams.get("a"));
    }

    @Test
    void oneSidedTeamsCannotStart() {
        assertTrue(Teams.split(Map.of("a", Side.RUST, "b", Side.RUST), 4, false).isEmpty());
        assertTrue(Teams.split(new LinkedHashMap<>(Map.of("a", Side.RUST)), 4, false).isEmpty());
    }

    /** 봇이 채우면 모두 한 팀이어도 되고, 두 팀의 인원은 같아진다. */
    @Test
    void botsEvenOutTheTeams() {
        assertEquals(2, Teams.split(Map.of("a", Side.RUST, "b", Side.RUST), 4, true).size());
        assertEquals(3, Teams.bots(0, 2, 3));
        assertEquals(1, Teams.bots(2, 0, 3));
        assertEquals(4, Teams.bots(0, 4, 3));
        assertEquals(0, Teams.bots(4, 4, 3));
    }

    @Test
    void gasClosesInAndHurtsMore() {
        GasZone gas = new GasZone(0, 0, 60, 0, 480, 9, 0.5);
        assertFalse(gas.outside(50, 0, 0));
        assertTrue(gas.outside(50, 0, 240));
        assertTrue(gas.outside(1, 0, 480));
        assertTrue(gas.damage(480) > gas.damage(0));
    }
}
