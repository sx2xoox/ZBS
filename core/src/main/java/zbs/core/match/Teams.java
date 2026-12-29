package zbs.core.match;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 자동을 고른 사람을 인원이 맞게 나눈다. */
public final class Teams {

    private Teams() {
    }

    /**
     * @param wishes 고른 팀. 자동이면 값이 null
     * @param limit  한 팀 최대 인원
     * @param filled 빈자리를 봇이 채우는지. 그러면 한 팀이 비어도 된다
     * @return 나눌 수 없으면(한 팀이 비거나 넘치면) 빈 맵
     */
    public static <T> Map<T, Side> split(Map<T, Side> wishes, int limit, boolean filled) {
        Map<T, Side> result = new LinkedHashMap<>();
        int[] size = new int[2];
        List<T> free = new ArrayList<>();
        wishes.forEach((who, side) -> {
            if (side == null) {
                free.add(who);
            } else {
                result.put(who, side);
                size[side.ordinal()]++;
            }
        });
        for (T who : free) {
            Side side = size[0] <= size[1] ? Side.OLIVE : Side.RUST;
            result.put(who, side);
            size[side.ordinal()]++;
        }
        boolean playable = (filled || size[0] > 0 && size[1] > 0) && size[0] <= limit && size[1] <= limit;
        return playable ? result : Map.of();
    }

    /**
     * 한 팀에 넣을 봇의 수. 두 팀은 늘 같은 인원이 된다.
     *
     * @param mine  이 팀의 사람
     * @param other 상대 팀의 사람
     * @param size  봇으로 채울 한 팀 인원. 사람이 더 많으면 그 수에 맞춘다
     */
    public static int bots(int mine, int other, int size) {
        return Math.max(size, Math.max(mine, other)) - mine;
    }
}
