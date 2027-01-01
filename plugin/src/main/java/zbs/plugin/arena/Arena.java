package zbs.plugin.arena;

import java.util.List;
import org.bukkit.Location;
import zbs.core.match.Side;

/**
 * 맵 하나.
 *
 * @param middle 자기장이 좁혀 오는 가운데. 높이는 관전 시작 위치로 쓴다
 * @param reach  가운데에서 가장 먼 모퉁이까지의 거리
 */
public record Arena(String id, String name, Location middle, double reach, List<Location> north,
                    List<Location> south) {

    /** 라운드마다 두 팀의 시작 쪽을 바꾼다. */
    public List<Location> starts(Side side, int round) {
        return (side == Side.OLIVE) == (round % 2 == 1) ? north : south;
    }
}
