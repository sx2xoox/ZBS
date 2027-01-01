package zbs.plugin.combat;

import java.util.Set;
import org.bukkit.Location;
import zbs.core.augment.Augment;
import zbs.core.match.Squad;

/** 사람이 아닌 사수. */
public interface Rival {

    String name();

    Squad squad();

    /** 킬로그에 띄울 총. */
    String gun();

    int entityId();

    Location eye();

    Set<Augment> augments();

    /** 쏜 것이 맞았다. */
    void landed(double dealt, boolean killed);

    /** 거울 방패가 총알을 돌려보냈을 때. */
    void reflect(Fighter owner, double damage);
}
