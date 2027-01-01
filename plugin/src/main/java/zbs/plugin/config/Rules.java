package zbs.plugin.config;

import java.util.List;
import java.util.Map;
import zbs.core.augment.Tier;

/** config.yml. 시간은 틱으로 바꿔 담는다. */
public record Rules(int wins, int teamLimit, int startCountdown, int pickTicks, int readyTicks, int fightTicks,
                    int roundEndTicks, int summaryTicks, Gas gas, int cardCount, int cardEvery, Map<Tier, Integer> odds,
                    Map<Tier, Integer> lostOdds, double health, double headFraction, int rewindTicks,
                    int bulletHoles, Bots bots) {

    /**
     * @param count  혼자 할 때 상대하는 수
     * @param team   빈자리를 채울 때 한 팀 인원
     * @param solo   빈자리를 채울 때 개인전 인원
     * @param skills 약한 것부터
     */
    public record Bots(int count, int team, int solo, List<Skill> skills) {
    }

    /**
     * 봇의 솜씨.
     *
     * @param react  보고 나서 쏘기까지(틱)
     * @param error  손의 오차(도)
     * @param damage 피해 배율
     * @param speed  이동 속도 배율
     * @param pause  점사 사이에 쉬는 최소 시간(틱)
     * @param hunt   단서가 없을 때 사람 있는 쪽을 뒤질 확률(%)
     * @param augments 증강을 골라 쌓을지
     */
    public record Skill(String id, String name, int react, double error, double damage, double speed, int pause,
                        int hunt, boolean augments) {
    }

    public record Gas(int shrinkTicks, double endRadius, double damagePerSecond, double damageGrowth) {
    }
}
