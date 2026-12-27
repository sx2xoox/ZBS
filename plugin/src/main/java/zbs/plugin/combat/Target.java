package zbs.plugin.combat;

import org.bukkit.Location;
import org.bukkit.util.BoundingBox;

/** 총에 맞을 수 있는 것. */
public interface Target {

    /** @param ticksAgo 이만큼 전의 자리. 움직이지 않는 것은 무시한다 */
    BoundingBox box(int ticksAgo);

    Location eye();

    int entityId();

    boolean hittableBy(Fighter shooter);
}
