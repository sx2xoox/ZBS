package zbs.plugin.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import zbs.core.augment.Augment;
import zbs.core.augment.Tier;
import zbs.core.augment.Tuning;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.WeaponClass;
import zbs.core.weapon.WeaponSpec;

/** 세 설정 파일을 읽어 검증한 결과. */
public record GameConfig(Rules rules, Map<String, GunDef> guns, Map<Augment, AugmentDef> augments, Tuning tuning) {

    public static final List<String> FILES = List.of("config.yml", "weapons.yml", "augments.yml");

    private static final Pattern VALUE = Pattern.compile("\\{([+-]?)([a-z-]+)(%?)}");

    public static GameConfig load(Path folder) {
        Tuning tuning = tuning(root(folder, "augments.yml"));
        return new GameConfig(rules(root(folder, "config.yml")), guns(root(folder, "weapons.yml")),
                augments(root(folder, "augments.yml"), tuning), tuning);
    }

    private static Node root(Path folder, String file) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(folder.resolve(file).toFile());
        } catch (IOException | InvalidConfigurationException e) {
            throw new ConfigException(file + ": " + e.getMessage());
        }
        return new Node(file + ": ", yaml);
    }

    private static Rules rules(Node root) {
        Node match = root.child("match");
        Node gas = root.child("gas");
        Node cards = root.child("cards");
        Node combat = root.child("combat");
        return new Rules(match.positive("wins"), match.positive("team-limit"), match.seconds("start-countdown"),
                match.seconds("pick-seconds"), match.seconds("ready-seconds"), match.seconds("fight-seconds"),
                match.seconds("round-end-seconds"), match.seconds("summary-seconds"),
                new Rules.Gas(gas.seconds("shrink-seconds"), gas.number("end-radius"),
                        gas.number("damage-per-second"), gas.number("damage-growth")),
                cards.positive("count"),
                cards.has("every") ? cards.positive("every") : 2, odds(cards.child("odds")), odds(cards.child("lost")),
                combat.number("health"), combat.number("head-fraction"), combat.integer("rewind-ticks"),
                combat.integer("bullet-holes"), bots(root));
    }

    /** 예전 config.yml에는 bots가 없다. */
    private static Rules.Bots bots(Node root) {
        if (!root.has("bots")) {
            return new Rules.Bots(3, 3, 5, List.of(new Rules.Skill("easy", "쉬움", 16, 4.2, 0.35, 0.8, 12, 40, false),
                    new Rules.Skill("normal", "보통", 10, 2.6, 0.5, 0.95, 8, 55, true),
                    new Rules.Skill("hard", "어려움", 5, 1.5, 0.8, 1.1, 5, 75, true)));
        }
        Node bots = root.child("bots");
        return new Rules.Bots(bots.positive("count"), bots.has("team") ? bots.positive("team") : 3,
                bots.has("solo") ? bots.positive("solo") : 5, List.of(skill(bots, "easy", "쉬움"),
                skill(bots, "normal", "보통"), skill(bots, "hard", "어려움")));
    }

    private static Rules.Skill skill(Node bots, String id, String name) {
        Node skill = bots.child(id);
        return new Rules.Skill(id, name, skill.integer("react"), skill.number("error"), skill.number("damage"),
                skill.number("speed"), skill.positive("pause"), skill.integer("hunt"),
                skill.has("augments") ? skill.flag("augments") : !id.equals("easy"));
    }

    private static Map<Tier, Integer> odds(Node node) {
        Map<Tier, Integer> odds = new EnumMap<>(Tier.class);
        for (Tier tier : Tier.values()) {
            odds.put(tier, node.integer(tier.name().toLowerCase(Locale.ROOT)));
        }
        if (odds.values().stream().anyMatch(v -> v < 0) || odds.values().stream().allMatch(v -> v == 0)) {
            throw node.error("silver", "비중은 0 이상이고 하나는 0보다 커야 함");
        }
        return odds;
    }

    private static Map<String, GunDef> guns(Node root) {
        Map<String, GunDef> guns = new LinkedHashMap<>();
        for (WeaponClass type : WeaponClass.values()) {
            Node family = root.child(type.name().toLowerCase(Locale.ROOT));
            Node variants = family.child("variants");
            for (String id : variants.keys()) {
                guns.put(id, gun(id, type, variants.child(id).over(family.child("base"))));
            }
        }
        return guns;
    }

    private static GunDef gun(String id, WeaponClass type, Node node) {
        Node falloff = node.child("falloff");
        Node spread = node.child("spread");
        Node recoil = node.child("recoil");
        Node reload = node.child("reload");
        Node sounds = node.child("sounds");
        WeaponSpec.Projectile projectile = null;
        if (node.has("projectile")) {
            Node p = node.child("projectile");
            projectile = new WeaponSpec.Projectile(p.number("speed"), p.number("gravity"), p.integer("bounces"),
                    p.number("radius"));
        }
        WeaponSpec.Projectile flying = projectile;
        WeaponSpec spec = node.build(() -> new WeaponSpec(id, type, node.text("name"), node.positive("magazine"),
                node.choice("mode", WeaponSpec.FireMode.class), node.has("burst") ? node.positive("burst") : 1,
                node.number("interval"), node.has("burst-gap") ? node.number("burst-gap") : 0,
                node.positive("pellets"), node.number("damage"), node.number("head"), node.number("range"),
                falloff.number("start"), falloff.number("min"), spread.number("hip"), spread.number("aim"),
                spread.number("moving"), reload.choice("style", WeaponSpec.ReloadStyle.class),
                reload.positive("ticks"),
                new RecoilSpec(recoil.number("pitch"), recoil.number("yaw"), recoil.positive("recover-ticks"),
                        recoil.number("recover-factor"), recoil.number("aim-factor")),
                node.number("aim-slow"), node.number("zoom"), on(node, "scope"), on(node, "quiet"),
                on(node, "smoke"), on(node, "confetti"), node.has("knockback") ? node.number("knockback") : 0,
                flying));
        GunDef god = node.has("god") ? gun(id, type, node.child("god").over(without(node))) : null;
        String casing = node.text("casing");
        return new GunDef(spec, god, casing.isEmpty() ? null : material(node, "casing"), node.number("speed"),
                node.has("slam") ? node.number("slam") : 0,
                projectile == null ? null : material(node, "projectile-item"),
                sounds.children("fire").stream().map(GameConfig::cue).toList(),
                sounds.children("reload").stream().map(n -> new GunDef.TimedCue(n.number("at"), cue(n))).toList());
    }

    private static Node without(Node node) {
        return node.over(node).drop("god");
    }

    private static boolean on(Node node, String key) {
        return node.has(key) && node.flag(key);
    }

    private static Material material(Node node, String key) {
        Material material = Material.matchMaterial(node.text(key));
        if (material == null) {
            throw node.error(key, "없는 아이템 '" + node.text(key) + "'");
        }
        return material;
    }

    private static SoundCue cue(Node node) {
        String sound = node.text("sound");
        return new SoundCue(sound.contains(":") ? sound : "minecraft:" + sound, (float) node.number("volume"),
                (float) node.number("pitch"), (float) node.number("jitter"));
    }

    private static Tuning tuning(Node root) {
        Map<Augment, Map<String, Double>> all = new EnumMap<>(Augment.class);
        for (Augment augment : Augment.values()) {
            Node values = root.child(augment.id()).child("values");
            Map<String, Double> map = new HashMap<>();
            for (String key : values.keys()) {
                map.put(key, values.number(key));
            }
            all.put(augment, map);
        }
        return new Tuning(all);
    }

    private static Map<Augment, AugmentDef> augments(Node root, Tuning tuning) {
        Map<Augment, AugmentDef> defs = new EnumMap<>(Augment.class);
        for (Augment augment : Augment.values()) {
            Node node = root.child(augment.id());
            defs.put(augment, node.build(() -> new AugmentDef(augment, node.text("name"),
                    fill(node.text("effect"), augment, tuning))));
        }
        List<String> unknown = new ArrayList<>(root.keys());
        unknown.removeIf(id -> Augment.byId(id) != null);
        if (!unknown.isEmpty()) {
            throw new ConfigException("augments.yml: 모르는 증강 " + unknown);
        }
        return defs;
    }

    private static String fill(String text, Augment augment, Tuning tuning) {
        return VALUE.matcher(text).replaceAll(match -> {
            double value = tuning.get(augment, match.group(2));
            value = switch (match.group(1)) {
                case "+" -> value - 1;
                case "-" -> 1 - value;
                default -> value;
            };
            boolean percent = !match.group(3).isEmpty();
            double shown = Math.round(value * (percent ? 100 : 10)) / (percent ? 1.0 : 10.0);
            String number = shown == Math.rint(shown) ? String.valueOf((long) shown) : String.valueOf(shown);
            return Matcher.quoteReplacement(number + (percent ? "%" : ""));
        });
    }
}
