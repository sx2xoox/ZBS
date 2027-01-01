package zbs.plugin.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

/** 설정값을 읽는다. 값이 없거나 형식이 틀리면 파일과 키 이름을 담아 실패한다. */
final class Node {

    private final String path;
    private final ConfigurationSection section;

    Node(String path, ConfigurationSection section) {
        this.path = path;
        this.section = section;
    }

    Set<String> keys() {
        return section.getKeys(false);
    }

    boolean has(String key) {
        return section.contains(key);
    }

    Node child(String key) {
        ConfigurationSection child = section.getConfigurationSection(key);
        if (child == null) {
            throw error(key, "하위 항목이 필요함");
        }
        return new Node(at(key), child);
    }

    List<Node> children(String key) {
        if (!section.isList(key)) {
            throw error(key, "목록이 필요함");
        }
        List<Node> nodes = new ArrayList<>();
        for (Map<?, ?> entry : section.getMapList(key)) {
            MemoryConfiguration copy = new MemoryConfiguration();
            entry.forEach((k, v) -> copy.set(String.valueOf(k), v));
            nodes.add(new Node(at(key) + "[" + nodes.size() + "]", copy));
        }
        return nodes;
    }

    String text(String key) {
        Object value = section.get(key);
        if (value == null || value instanceof ConfigurationSection || value instanceof List) {
            throw error(key, "문자열이 필요함");
        }
        return value.toString();
    }

    double number(String key) {
        if (section.get(key) instanceof Number number && Double.isFinite(number.doubleValue())) {
            return number.doubleValue();
        }
        throw error(key, "숫자가 필요함");
    }

    int integer(String key) {
        double value = number(key);
        if (value != Math.rint(value) || Math.abs(value) > Integer.MAX_VALUE) {
            throw error(key, "정수가 필요함");
        }
        return (int) value;
    }

    int positive(String key) {
        int value = integer(key);
        if (value < 1) {
            throw error(key, "1 이상이어야 함");
        }
        return value;
    }

    /** 초로 적은 값을 틱으로 바꾼다. */
    int seconds(String key) {
        return (int) Math.round(number(key) * 20);
    }

    boolean flag(String key) {
        if (section.get(key) instanceof Boolean value) {
            return value;
        }
        throw error(key, "true 또는 false가 필요함");
    }

    <T extends Enum<T>> T choice(String key, Class<T> type) {
        String value = text(key).toUpperCase(Locale.ROOT);
        for (T constant : type.getEnumConstants()) {
            if (constant.name().equals(value)) {
                return constant;
            }
        }
        throw error(key, "알 수 없는 값 '" + value + "'");
    }

    /** 값 객체의 자체 검증 실패에 위치를 붙인다. */
    <T> T build(Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (IllegalArgumentException e) {
            throw new ConfigException(path + " — " + e.getMessage());
        }
    }

    ConfigException error(String key, String problem) {
        return new ConfigException(at(key) + " — " + problem);
    }

    /** 덮어쓸 항목만 적은 노드를 기본값 위에 얹는다. 목록은 통째로 바뀐다. */
    Node over(Node base) {
        MemoryConfiguration merged = new MemoryConfiguration();
        for (Node layer : List.of(base, this)) {
            layer.section.getValues(true).forEach((key, value) -> {
                if (!(value instanceof ConfigurationSection)) {
                    merged.set(key, value);
                }
            });
        }
        return new Node(path, merged);
    }

    Node drop(String key) {
        section.set(key, null);
        return this;
    }

    private String at(String key) {
        return path.endsWith(": ") ? path + key : path + "." + key;
    }
}
