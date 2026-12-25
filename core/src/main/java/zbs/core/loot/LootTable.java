package zbs.core.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** 티어 하나의 확률표. 뽑은 항목은 같은 상자에서 다시 나오지 않는다. */
public record LootTable(String id, int minRolls, int maxRolls, List<Entry> entries) {

    public LootTable {
        entries = List.copyOf(entries);
        if (minRolls < 0 || maxRolls < minRolls) {
            throw new IllegalArgumentException(id + ".rolls 범위가 잘못됨: " + minRolls + "~" + maxRolls);
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException(id + " 확률표가 비어 있음");
        }
    }

    public List<Drop> roll(RandomGenerator random) {
        List<Entry> pool = new ArrayList<>(entries);
        List<Drop> drops = new ArrayList<>();
        int rolls = random.nextInt(minRolls, maxRolls + 1);
        for (int i = 0; i < rolls && !pool.isEmpty(); i++) {
            Entry entry = pick(pool, random);
            pool.remove(entry);
            drops.add(new Drop(entry.item(), random.nextInt(entry.min(), entry.max() + 1)));
        }
        return drops;
    }

    private static Entry pick(List<Entry> pool, RandomGenerator random) {
        int total = pool.stream().mapToInt(Entry::weight).sum();
        int ticket = random.nextInt(total);
        for (Entry entry : pool) {
            ticket -= entry.weight();
            if (ticket < 0) {
                return entry;
            }
        }
        throw new IllegalStateException("가중치 합이 맞지 않음");
    }

    public record Entry(String item, int weight, int min, int max) {
        public Entry {
            if (weight < 1 || min < 1 || max < min) {
                throw new IllegalArgumentException(item + " 전리품 항목이 잘못됨 (weight " + weight
                        + ", 수량 " + min + "~" + max + ")");
            }
        }
    }

    public record Drop(String item, int amount) {
    }
}
