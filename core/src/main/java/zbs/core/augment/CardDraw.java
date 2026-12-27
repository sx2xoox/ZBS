package zbs.core.augment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/** 한 라운드에 한 명이 고를 카드를 뽑는다. 한 번에 나온 카드는 등급이 모두 같다. */
public final class CardDraw {

    private CardDraw() {
    }

    /** @param odds 등급별 비중. 합이 100일 필요는 없다 */
    public static List<Augment> draw(Map<Tier, Integer> odds, Set<Augment> owned, int count, RandomGenerator random) {
        Tier first = pickTier(odds, random);
        List<Augment> cards = pool(first, owned);
        // 그 등급을 거의 다 가졌으면 남은 카드가 가장 많은 등급으로 바꾼다.
        for (Tier tier : Tier.values()) {
            List<Augment> other = pool(tier, owned);
            if (cards.size() < count && other.size() > cards.size()) {
                cards = other;
            }
        }
        Collections.shuffle(cards, java.util.Random.from(random));
        return List.copyOf(cards.subList(0, Math.min(count, cards.size())));
    }

    private static Tier pickTier(Map<Tier, Integer> odds, RandomGenerator random) {
        int total = odds.values().stream().mapToInt(Integer::intValue).sum();
        int roll = random.nextInt(total);
        for (Tier tier : Tier.values()) {
            roll -= odds.getOrDefault(tier, 0);
            if (roll < 0) {
                return tier;
            }
        }
        return Tier.SILVER;
    }

    private static List<Augment> pool(Tier tier, Set<Augment> owned) {
        List<Augment> pool = new ArrayList<>();
        for (Augment augment : Augment.values()) {
            if (augment.tier() == tier && !owned.contains(augment)) {
                pool.add(augment);
            }
        }
        return pool;
    }
}
