package zbs.core.match;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/** 한 사람이 쌓아 온 전적. 바꾸지 않고 더한 것을 새로 만든다. */
public record Career(String name, int matches, int wins, int kills, int deaths, int heads, Map<String, Integer> guns) {

    /** 이긴 수, 승률, 킬 차례로 앞선다. */
    public static final Comparator<Career> ORDER = Comparator.comparingInt((Career r) -> -r.wins)
            .thenComparingDouble(r -> -r.winRate()).thenComparingInt(r -> -r.kills).thenComparing(Career::name);

    public Career {
        guns = Map.copyOf(guns);
    }

    /** 한 경기의 성적을 더한다. 이름은 새 것을 따른다. */
    public Career plus(Career next) {
        Map<String, Integer> all = new HashMap<>(guns);
        next.guns.forEach((gun, kills) -> all.merge(gun, kills, Integer::sum));
        return new Career(next.name, matches + next.matches, wins + next.wins, kills + next.kills,
                deaths + next.deaths, heads + next.heads, all);
    }

    public double winRate() {
        return matches == 0 ? 0 : (double) wins / matches;
    }

    /** 가장 많이 잡은 총. 없으면 빈 문자열. */
    public String favorite() {
        return guns.entrySet().stream().max(Map.Entry.<String, Integer>comparingByValue()
                .thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).orElse("");
    }
}
