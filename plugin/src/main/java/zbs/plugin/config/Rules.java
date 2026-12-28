package zbs.plugin.config;

import java.util.Map;
import zbs.core.augment.Tier;

/** config.yml. 시간은 틱으로 바꿔 담는다. */
public record Rules(int wins, int teamLimit, int startCountdown, int pickTicks, int readyTicks, int fightTicks,
                    int roundEndTicks, int summaryTicks, Gas gas, int cardCount, int cardEvery, Map<Tier, Integer> odds,
                    Map<Tier, Integer> lostOdds, double health, double headFraction, int rewindTicks,
                    int bulletHoles) {

    public record Gas(int shrinkTicks, double endRadius, double damagePerSecond, double damageGrowth) {
    }
}
