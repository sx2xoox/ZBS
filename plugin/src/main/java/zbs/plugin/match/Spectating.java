package zbs.plugin.match;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import zbs.plugin.combat.Fighter;

/** 죽은 사람은 살아 있는 팀원의 눈으로 본다. 팀이 없는 관전자는 자유롭게 날아다닌다. */
public final class Spectating {

    private final Supplier<Collection<Fighter>> fighters;

    Spectating(Supplier<Collection<Fighter>> fighters) {
        this.fighters = fighters;
    }

    void update() {
        for (Fighter fighter : fighters.get()) {
            if (locked(fighter) && !(fighter.player().getSpectatorTarget() instanceof Player target
                    && living(fighter).contains(target))) {
                next(fighter);
            }
        }
    }

    /** 웅크리면 다른 팀원으로 넘어간다. @return 자유 시점으로 풀어 줘도 되면 false */
    public boolean next(Fighter fighter) {
        List<Player> mates = living(fighter);
        if (!locked(fighter) || mates.isEmpty()) {
            return false;
        }
        int now = fighter.player().getSpectatorTarget() instanceof Player target ? mates.indexOf(target) : -1;
        fighter.player().setSpectatorTarget(mates.get((now + 1) % mates.size()));
        return true;
    }

    private static boolean locked(Fighter fighter) {
        return fighter.side != null && !fighter.alive && fighter.player().getGameMode() == GameMode.SPECTATOR;
    }

    private List<Player> living(Fighter fighter) {
        return fighters.get().stream().filter(f -> f.alive && f.side == fighter.side && f != fighter)
                .map(Fighter::player).toList();
    }
}
