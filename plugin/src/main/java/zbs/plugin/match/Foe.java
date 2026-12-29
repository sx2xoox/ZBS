package zbs.plugin.match;

import zbs.core.match.Squad;
import zbs.plugin.combat.Puppet;

/** 경기에 낀 봇(또는 표적) 하나. 몸은 라운드마다 새로 세운다. */
final class Foe {

    final String name;
    final Squad squad;
    int kills;
    int deaths;
    double health;
    Puppet puppet;
    /** 표적이면 null. */
    Bot bot;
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
