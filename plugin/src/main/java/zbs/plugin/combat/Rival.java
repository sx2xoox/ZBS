package zbs.plugin.combat;

import org.bukkit.Location;
import zbs.core.match.Squad;

/** 사람이 아닌 사수. */
public interface Rival {

    String name();

    Squad squad();

    /** 킬로그에 띄울 총. */
    String gun();

    int entityId();

    Location eye();

    /** 거울 방패가 총알을 돌려보냈을 때. */
    void reflect(Fighter owner, double damage);
}
