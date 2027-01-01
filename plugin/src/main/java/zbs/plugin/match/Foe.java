package zbs.plugin.match;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import zbs.core.augment.Augment;
import zbs.core.match.Squad;
import zbs.plugin.combat.Puppet;

/** 경기에 낀 봇(또는 표적) 하나. 몸은 라운드마다 새로 세운다. */
final class Foe {

    final String name;
    final Squad squad;
    int kills;
    int deaths;
    double health;
    /** 이번 라운드에 이 봇을 다치게 한 상대와 그 피해. */
    final Map<String, Double> wounds = new HashMap<>();
    Puppet puppet;
    /** 표적이면 null. */
    Bot bot;
    /** 경기 내내 쌓이는 증강. */
    final Set<Augment> augments = EnumSet.noneOf(Augment.class);
    double maxHealth;
    /** 거울 방패가 아직 남았는지. */
    boolean guarded;
    /** 이번 라운드에 든 총. */
    String gun = "";

    Foe(String name, Squad squad) {
        this.name = name;
        this.squad = squad;
    }

    boolean alive() {
        return health > 0;
    }
}
