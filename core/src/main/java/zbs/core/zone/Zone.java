package zbs.core.zone;

import java.util.Map;

/**
 * @param tier          1~3
 * @param zombieWeights 좀비 종류별 스폰 가중치. 비어 있으면 스폰하지 않는다.
 */
public record Zone(String id, String displayName, int tier, String lootTable, Map<String, Integer> zombieWeights) {

    public Zone {
        zombieWeights = Map.copyOf(zombieWeights);
        if (tier < 1 || tier > 3) {
            throw new IllegalArgumentException(id + ".tier는 1~3이어야 함: " + tier);
        }
    }
}
