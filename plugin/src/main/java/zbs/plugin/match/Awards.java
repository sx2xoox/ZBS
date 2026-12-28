package zbs.plugin.match;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import zbs.core.augment.Augment;
import zbs.core.match.Side;
import zbs.core.net.ModMessage.Award;
import zbs.plugin.combat.Fighter;

/** 경기가 끝난 뒤 보여 줄 세 사람. */
final class Awards {

    private Awards() {
    }

    /** @param seen 받는 사람에게 보일 색 */
    static List<Award> of(Collection<Fighter> fighters, Function<Fighter, Side> seen) {
        if (fighters.isEmpty()) {
            return List.of();
        }
        Fighter mvp = best(fighters, f -> f.kills * 100 + f.damageDealt - f.deaths * 40);
        Fighter hunter = best(fighters, f -> f.kills * 1000 + f.damageDealt);
        Fighter wild = best(fighters, f -> madness(f) + f.kills * 0.01);
        return List.of(award("MVP", mvp, seen, mvp.kills + "킬 " + mvp.deaths + "데스, 피해 " + Math.round(mvp.damageDealt)),
                award("최다 킬", hunter, seen, hunter.kills + "킬"),
                award("가장 미친 조합", wild, seen, wild.owned.size() + "개"));
    }

    /** 등급이 높고 개수가 많을수록 크다. */
    private static double madness(Fighter fighter) {
        return fighter.owned.stream().map(Augment::tier).mapToInt(tier -> switch (tier) {
            case SILVER -> 1;
            case GOLD -> 2;
            case PRISM -> 4;
        }).sum();
    }

    private static Fighter best(Collection<Fighter> fighters, ToDoubleFunction<Fighter> score) {
        return fighters.stream().max(Comparator.comparingDouble(score)).orElseThrow();
    }

    private static Award award(String title, Fighter fighter, Function<Fighter, Side> seen, String detail) {
        return new Award(title, fighter.player().getName(), seen.apply(fighter), detail,
                fighter.owned.stream().map(Augment::id).toList());
    }
}
