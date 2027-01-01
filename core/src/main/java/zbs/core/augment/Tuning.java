package zbs.core.augment;

import java.util.Map;

/** 증강 수치. augments.yml의 values 항목을 그대로 담는다. */
public record Tuning(Map<Augment, Map<String, Double>> values) {

    public double get(Augment augment, String key) {
        Double value = values.getOrDefault(augment, Map.of()).get(key);
        if (value == null) {
            throw new IllegalArgumentException(augment.id() + "에 " + key + " 값이 없음");
        }
        return value;
    }

    public int ticks(Augment augment, String key) {
        return (int) Math.round(get(augment, key) * 20);
    }
}
