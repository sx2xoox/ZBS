package zbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import zbs.core.match.Career;

class CareerTest {

    private static Career career(String name, int matches, int wins, int kills) {
        return new Career(name, matches, wins, kills, 0, 0, Map.of());
    }

    @Test
    void addsUpMatches() {
        Career first = new Career("옛 이름", 1, 1, 5, 2, 1, Map.of("a", 3, "b", 2));
        Career sum = first.plus(new Career("새 이름", 1, 0, 4, 5, 2, Map.of("b", 4)));
        assertEquals(new Career("새 이름", 2, 1, 9, 7, 3, Map.of("a", 3, "b", 6)), sum);
        assertEquals("b", sum.favorite());
        assertEquals(0.5, sum.winRate());
        assertEquals("", career("a", 0, 0, 0).favorite());
        assertEquals(0, career("a", 0, 0, 0).winRate());
    }

    @Test
    void ranksByWinsThenRateThenKills() {
        List<Career> sorted = List.of(career("d", 4, 1, 9), career("c", 5, 3, 1), career("b", 4, 3, 1),
                career("a", 4, 3, 2)).stream().sorted(Career.ORDER).toList();
        assertEquals(List.of("a", "b", "c", "d"), sorted.stream().map(Career::name).toList());
    }
}
