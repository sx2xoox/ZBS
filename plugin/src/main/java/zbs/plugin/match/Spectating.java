package zbs.plugin.match;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import zbs.plugin.combat.Fighter;

/** 죽은 사람은 살아 있는 팀원의 눈으로 본다. 개인전이면 남은 아무나의 눈으로 본다. 팀이 없는 관전자는 자유롭게 날아다닌다. */
public final class Spectating {

    private final Supplier<Collection<Fighter>> fighters;
    private final Function<Fighter, List<Entity>> bots;

    /** @param bots 이 사람이 눈을 빌릴 수 있는 봇 */
    Spectating(Supplier<Collection<Fighter>> fighters, Function<Fighter, List<Entity>> bots) {
        this.fighters = fighters;
        this.bots = bots;
    }

    void update() {
        for (Fighter fighter : fighters.get()) {
            if (locked(fighter) && !(fighter.player().getSpectatorTarget() instanceof Entity target
                    && living(fighter).contains(target))) {
                next(fighter);
            }
        }
    }

    /** 웅크리면 다른 팀원으로 넘어간다. @return 자유 시점으로 풀어 줘도 되면 false */
    public boolean next(Fighter fighter) {
        List<Entity> mates = living(fighter);
        if (!locked(fighter) || mates.isEmpty()) {
            return false;
        }
        int now = fighter.player().getSpectatorTarget() instanceof Entity target ? mates.indexOf(target) : -1;
        fighter.player().setSpectatorTarget(mates.get((now + 1) % mates.size()));
        return true;
    }

    private static boolean locked(Fighter fighter) {
        return fighter.squad != null && !fighter.alive && fighter.player().getGameMode() == GameMode.SPECTATOR;
    }

    private List<Entity> living(Fighter fighter) {
        List<Entity> living = new ArrayList<>();
        fighters.get().stream().filter(f -> f.alive && f.squad != null && f != fighter
                        && (fighter.squad.single() || f.squad.equals(fighter.squad)))
                .map(Fighter::player).forEach(living::add);
        living.addAll(bots.apply(fighter));
        return living;
    }
}
