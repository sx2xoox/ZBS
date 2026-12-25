package zbs.plugin.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import zbs.core.loot.LootTable;
import zbs.core.noise.NoiseProfile;
import zbs.core.weapon.RecoilSpec;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;
import zbs.core.zombie.SpawnBudget;
import zbs.core.zombie.ZombieSpec;
import zbs.core.zone.BoxZoneResolver;
import zbs.core.zone.Zone;

/** 모든 설정의 불변 스냅샷. 전부 읽고 서로의 참조까지 확인된 뒤에만 만들어진다. */
public record GameConfig(Settings settings, Map<String, NoiseProfile> noises, Map<String, GunDef> guns,
                         Map<String, ItemDef> items, Map<String, ZombieDef> zombies, Map<String, LootTable> loot,
                         long refillMillis, List<BoxZoneResolver.Box> zones, Map<String, String> messages) {

    public static final List<String> FILES = List.of("config.yml", "noise.yml", "weapons.yml", "items.yml",
            "zombies.yml", "loot.yml", "zones.yml", "messages.yml");

    /** 코드가 이름으로 직접 찾는 소음. */
    private static final List<String> BUILT_IN_NOISES = List.of("sneak", "walk", "sprint", "melee", "reload");

    public static GameConfig load(Path folder) {
        Map<String, NoiseProfile> noises = noises(open(folder, "noise.yml"));
        Map<String, ItemDef> items = items(open(folder, "items.yml"));
        Map<String, GunDef> guns = guns(open(folder, "weapons.yml"), items, noises);
        Map<String, ZombieDef> zombies = zombies(open(folder, "zombies.yml"), noises);
        Node lootFile = open(folder, "loot.yml");
        Map<String, LootTable> loot = loot(lootFile.child("tables"), items, guns);
        return new GameConfig(settings(open(folder, "config.yml")), noises, guns, items, zombies, loot,
                lootFile.positive("refill-minutes") * 60_000L, zones(open(folder, "zones.yml"), loot, zombies),
                messages(open(folder, "messages.yml")));
    }

    private static Node open(Path folder, String file) {
        YamlConfiguration yaml = new YamlConfiguration();
        try (Reader reader = Files.newBufferedReader(folder.resolve(file))) {
            yaml.load(reader);
        } catch (IOException e) {
            throw new ConfigException(file + " — 읽을 수 없음: " + e.getMessage());
        } catch (InvalidConfigurationException e) {
            throw new ConfigException(file + " — YAML 문법 오류: " + e.getMessage());
        }
        return new Node(file + ": ", yaml);
    }

    private static Settings settings(Node root) {
        Node world = root.child("world");
        Node zombies = root.child("zombies");
        Node limits = zombies.child("limits");
        Node ambient = zombies.child("ambient");
        Node noise = root.child("noise");
        Node pack = root.child("resource-pack");
        double min = ambient.number("min-distance");
        double max = ambient.number("max-distance");
        if (min < 1 || max <= min) {
            throw ambient.error("max-distance", "min-distance보다 커야 함");
        }
        if (zombies.number("despawn-distance") <= max) {
            throw zombies.error("despawn-distance", "ambient.max-distance보다 커야 함");
        }
        return new Settings(world.flag("protect-blocks"), world.flag("block-natural-spawns"),
                new Settings.Zombies(
                        limits.build(() -> new SpawnBudget(limits.integer("global"), limits.integer("per-chunk"),
                                limits.integer("per-player"))),
                        zombies.number("despawn-distance"), zombies.number("sleep-distance"),
                        zombies.positive("think-interval-ticks"), zombies.positive("paths-per-tick"),
                        zombies.number("sneak-sight-factor"), ambient.positive("interval-ticks"), min, max),
                noise.positive("hud-hold-ticks"), noise.number("hud-warn-radius"),
                root.child("corpse").positive("lifetime-minutes"),
                new Settings.Pack(pack.flag("enabled"), pack.positive("port"), pack.text("public-host").strip(),
                        pack.flag("required")));
    }

    private static Map<String, NoiseProfile> noises(Node root) {
        Map<String, NoiseProfile> result = new LinkedHashMap<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            result.put(id, node.build(() -> new NoiseProfile(node.number("radius"), node.number("intensity"))));
        }
        for (String id : BUILT_IN_NOISES) {
            if (!result.containsKey(id)) {
                throw root.error(id, "반드시 있어야 하는 항목");
            }
        }
        return result;
    }

    private static Map<String, ItemDef> items(Node root) {
        Map<String, ItemDef> result = new LinkedHashMap<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            ItemDef.Food food = null;
            if (node.has("food")) {
                Node f = node.child("food");
                food = new ItemDef.Food(f.positive("nutrition"), (float) f.number("saturation"));
            }
            ItemDef.Melee melee = node.has("damage")
                    ? new ItemDef.Melee(node.number("damage"), node.number("attack-speed")) : null;
            int maxStack = node.positive("max-stack");
            if (maxStack > 99) {
                throw node.error("max-stack", "99 이하여야 함");
            }
            result.put(id, new ItemDef(id, node.text("name"), material(node, "material"), key(node, "model"),
                    maxStack, food, melee));
        }
        return result;
    }

    private static Map<String, GunDef> guns(Node root, Map<String, ItemDef> items,
                                            Map<String, NoiseProfile> noises) {
        Map<String, GunDef> result = new LinkedHashMap<>();
        for (String id : root.keys()) {
            if (items.containsKey(id)) {
                throw root.error(id, "items.yml에 같은 이름이 있음");
            }
            Node node = root.child(id);
            Node spread = node.child("spread");
            Node recoil = node.child("recoil");
            Node reload = node.child("reload");
            reference(node, "ammo", items);
            reference(node, "noise", noises);
            RecoilSpec recoilSpec = recoil.build(() -> new RecoilSpec(recoil.number("pitch"), recoil.number("yaw"),
                    recoil.integer("recover-ticks"), recoil.number("recover-factor"), recoil.number("aim-factor")));
            WeaponSpec spec = node.build(() -> new WeaponSpec(id, node.text("ammo"), node.integer("magazine"),
                    node.choice("fire-mode", FireMode.class), node.integer("fire-interval-ticks"),
                    node.integer("pellets"), node.number("damage"), node.number("headshot-multiplier"),
                    node.number("range"), node.number("falloff-start"), node.number("falloff-min-factor"),
                    spread.number("hip"), spread.number("aim"), spread.number("moving-factor"),
                    reload.choice("style", ReloadStyle.class), reload.integer("ticks"), recoilSpec,
                    node.text("noise")));
            Node sounds = node.child("sounds");
            double aimSlow = node.number("aim-slow");
            if (aimSlow < 0 || aimSlow >= 1) {
                throw node.error("aim-slow", "0 이상 1 미만이어야 함");
            }
            result.put(id, new GunDef(spec, node.text("name"), material(node, "material"), key(node, "model"),
                    aimSlow, material(node, "casing"),
                    sounds.children("fire").stream().map(GameConfig::cue).toList(),
                    sounds.children("reload").stream()
                            .map(n -> new GunDef.TimedCue(n.number("at"), cue(n))).toList()));
        }
        return result;
    }

    private static Map<String, ZombieDef> zombies(Node root, Map<String, NoiseProfile> noises) {
        Map<String, ZombieDef> result = new LinkedHashMap<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            Node speed = node.child("speed");
            Node attack = node.child("attack");
            Node outfit = node.child("outfit");
            Node sounds = node.child("sounds");
            ZombieSpec.Lunge lunge = null;
            if (node.has("lunge")) {
                Node n = node.child("lunge");
                lunge = new ZombieSpec.Lunge(n.number("min"), n.number("max"), n.positive("cooldown-ticks"),
                        n.number("power"));
            }
            ZombieSpec.Scream scream = null;
            if (node.has("scream")) {
                Node n = node.child("scream");
                reference(n, "noise", noises);
                if (!root.has(n.text("reinforcement"))) {
                    throw n.error("reinforcement", "없는 좀비 '" + n.text("reinforcement") + "'");
                }
                scream = new ZombieSpec.Scream(n.positive("windup-ticks"), n.positive("cooldown-ticks"),
                        n.integer("reinforcements"), n.text("reinforcement"), n.text("noise"));
            }
            ZombieSpec.Lunge finalLunge = lunge;
            ZombieSpec.Scream finalScream = scream;
            ZombieSpec spec = node.build(() -> new ZombieSpec(id, node.number("health"), node.number("damage"),
                    speed.number("wander"), speed.number("investigate"), speed.number("chase"),
                    node.number("sight-range"), node.number("hearing-threshold"), attack.number("reach"),
                    attack.integer("interval-ticks"), node.integer("memory-ticks"), node.number("head-fraction"),
                    finalLunge, finalScream));
            EntityType type = node.choice("entity", EntityType.class);
            if (type.getEntityClass() == null || !Zombie.class.isAssignableFrom(type.getEntityClass())) {
                throw node.error("entity", "좀비 계열이어야 함");
            }
            Node ambient = sounds.child("ambient");
            result.put(id, new ZombieDef(spec, type, node.number("scale"), node.number("knockback-resistance"),
                    node.flag("arms-raised"), color(outfit, "chest"), color(outfit, "legs"),
                    cue(ambient), ambient.positive("interval-ticks"), cue(sounds.child("alert")),
                    cue(sounds.child("attack")), scream == null ? null : cue(sounds.child("scream"))));
        }
        return result;
    }

    private static Map<String, LootTable> loot(Node root, Map<String, ItemDef> items, Map<String, GunDef> guns) {
        Map<String, LootTable> result = new LinkedHashMap<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            Node rolls = node.child("rolls");
            List<LootTable.Entry> entries = new ArrayList<>();
            for (Node n : node.children("entries")) {
                String item = n.text("item");
                if (!items.containsKey(item) && !guns.containsKey(item)) {
                    throw n.error("item", "없는 아이템 '" + item + "'");
                }
                entries.add(n.build(() -> new LootTable.Entry(item, n.integer("weight"), n.integer("min"),
                        n.integer("max"))));
            }
            result.put(id, node.build(() -> new LootTable(id, rolls.integer("min"), rolls.integer("max"), entries)));
        }
        return result;
    }

    private static List<BoxZoneResolver.Box> zones(Node root, Map<String, LootTable> loot,
                                                   Map<String, ZombieDef> zombies) {
        List<BoxZoneResolver.Box> result = new ArrayList<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            Node weightNode = node.child("zombies");
            Map<String, Integer> weights = new LinkedHashMap<>();
            for (String zombie : weightNode.keys()) {
                if (!zombies.containsKey(zombie)) {
                    throw weightNode.error(zombie, "없는 좀비");
                }
                weights.put(zombie, weightNode.positive(zombie));
            }
            reference(node, "loot", loot);
            Node min = node.child("min");
            Node max = node.child("max");
            result.add(node.build(() -> new BoxZoneResolver.Box(node.text("world"), min.integer("x"),
                    min.integer("z"), max.integer("x"), max.integer("z"),
                    new Zone(id, node.text("name"), node.integer("tier"), node.text("loot"), weights))));
        }
        return result;
    }

    private static Map<String, String> messages(Node root) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String group : root.keys()) {
            Node node = root.child(group);
            for (String key : node.keys()) {
                result.put(group + "." + key, node.text(key));
            }
        }
        return result;
    }

    private static void reference(Node node, String key, Map<String, ?> known) {
        if (!known.containsKey(node.text(key))) {
            throw node.error(key, "없는 이름 '" + node.text(key) + "'");
        }
    }

    private static SoundCue cue(Node node) {
        return new SoundCue("minecraft:" + node.text("sound"), (float) node.number("volume"),
                (float) node.number("pitch"), (float) node.number("jitter"));
    }

    private static Material material(Node node, String key) {
        Material material = Material.getMaterial(node.text(key).toUpperCase(Locale.ROOT));
        if (material == null) {
            throw node.error(key, "없는 재질 '" + node.text(key) + "'");
        }
        return material;
    }

    private static NamespacedKey key(Node node, String key) {
        NamespacedKey parsed = NamespacedKey.fromString(node.text(key));
        if (parsed == null) {
            throw node.error(key, "'이름공간:이름' 형식이어야 함");
        }
        return parsed;
    }

    private static Color color(Node node, String key) {
        if (!node.has(key)) {
            return null;
        }
        String value = node.text(key);
        if (!value.matches("#[0-9A-Fa-f]{6}")) {
            throw node.error(key, "#RRGGBB 형식이어야 함");
        }
        return Color.fromRGB(Integer.parseInt(value.substring(1), 16));
    }
}
