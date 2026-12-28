package zbs.plugin.arena;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import zbs.core.match.Side;
import zbs.plugin.arena.build.Canvas;
import zbs.plugin.arena.build.Mall;
import zbs.plugin.arena.build.OldTown;
import zbs.plugin.arena.build.Quarry;
import zbs.plugin.arena.build.Range;
import zbs.plugin.arena.build.Sawmill;
import zbs.plugin.arena.build.Subway;
import zbs.plugin.arena.build.Yard;
import zbs.plugin.combat.Effects;
import zbs.plugin.combat.Field;
import zbs.plugin.combat.Puppet;
import zbs.plugin.item.GunItems;

/** 맵이 모여 있는 전용 월드. 없거나 모양이 바뀌었으면 켤 때 짓는다. */
public final class Arenas {

    private static final String WORLD = "zbs_arena";
    /** 맵 모양을 바꾸면 올린다. 그러면 다음에 켤 때 새로 짓는다. */
    private static final int EDITION = 6;
    private static final NamespacedKey BUILT = new NamespacedKey("zbs", "arena_edition");
    private static final int GROUND = 64;
    private static final int GAP = 400;
    private static final int VIEW = 9;

    private final World world;
    private final Range range;
    private final List<Arena> arenas;

    public Arenas() {
        world = open(WORLD + "_" + EDITION);
        range = new Range(canvas(0));
        Subway subway = new Subway(canvas(1));
        Yard yard = new Yard(canvas(2));
        OldTown town = new OldTown(canvas(3));
        Sawmill sawmill = new Sawmill(canvas(4));
        Mall mall = new Mall(canvas(5));
        Quarry quarry = new Quarry(canvas(6));
        Integer edition = world.getPersistentDataContainer().get(BUILT, PersistentDataType.INTEGER);
        if (edition == null || edition != EDITION) {
            build(List.of(range::build, subway::build, yard::build, town::build, sawmill::build, mall::build,
                    quarry::build));
            world.getPersistentDataContainer().set(BUILT, PersistentDataType.INTEGER, EDITION);
        }
        arenas = List.of(
                new Arena("subway", "지하 전철역", subway.middle(), 72, subway.west(), subway.east()),
                new Arena("yard", "옥상 컨테이너장", yard.middle(), 74, yard.north(), yard.south()),
                new Arena("town", "구도심 골목", town.middle(), 79, town.west(), town.east()),
                new Arena("sawmill", "숲속 제재소", sawmill.middle(), 74, sawmill.north(), sawmill.south()),
                new Arena("mall", "문 닫은 쇼핑몰", mall.middle(), 66, mall.west(), mall.east()),
                new Arena("quarry", "노천 채석장", quarry.middle(), 72, quarry.north(), quarry.south()));
        // 사격장은 늘 불러 둔다. 아무도 없을 때 표적이 청크와 함께 사라지지 않게 한다.
        for (int x = -2; x <= 1; x++) {
            for (int z = -1; z <= 2; z++) {
                world.setChunkForceLoaded(x, z, true);
            }
        }
        world.getEntities().stream().filter(e -> e instanceof Mannequin).forEach(Entity::remove);
    }

    private final List<Canvas> canvases = new ArrayList<>();

    private Canvas canvas(int index) {
        Canvas canvas = new Canvas(world, GROUND).at(index * GAP, 0, 0, 0);
        canvases.add(canvas);
        return canvas;
    }

    private void build(List<Runnable> parts) {
        long start = System.currentTimeMillis();
        parts.forEach(Runnable::run);
        canvases.forEach(Canvas::connect);
        Bukkit.getLogger().info("[ZBS] 맵을 지음 (" + (System.currentTimeMillis() - start) / 1000 + "초)");
    }

    private static World open(String name) {
        // 26.4 빌드 71은 일반 월드에서 사용자 지형을 무시한다. 평지 월드에서는 제대로 부른다.
        World world = Bukkit.createWorld(WorldCreator.name(name).type(WorldType.FLAT).generator(new Empty())
                .generateStructures(false));
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(5000);
        // 맵 끝에서 끝까지 보이는 거리.
        world.setViewDistance(VIEW);
        world.setStorm(false);
        world.setSpawnLocation(0, GROUND, -6);
        return world;
    }

    public List<Arena> all() {
        return arenas;
    }

    /** 없는 이름이면 null. */
    public Arena find(String id) {
        return arenas.stream().filter(arena -> arena.id().equals(id)).findFirst().orElse(null);
    }

    /** 서로 겹쳐 서지 않도록 조금씩 비껴 선다. */
    public Location lobby() {
        return range.stand().add(ThreadLocalRandom.current().nextDouble(-6, 6), 0,
                ThreadLocalRandom.current().nextDouble(-3, 3));
    }

    /** 사격장에 표적을 세운다. 맞으면 피해량이 머리 위에 뜨고 다시 선다. */
    public void populateRange(Field field, Effects effects) {
        int index = 0;
        for (Location at : range.targets()) {
            Side side = index++ % 2 == 0 ? Side.OLIVE : Side.RUST;
            Mannequin body = field.place(world.spawn(at, Mannequin.class, dummy -> {
                dummy.setProfile(ResolvableProfile.resolvableProfile().name("Target").build());
                dummy.setDescription(null);
                dummy.setImmovable(true);
                dummy.setSilent(true);
                dummy.setPersistent(false);
                dummy.getEquipment().setItem(EquipmentSlot.CHEST, GunItems.vest(Material.LEATHER_CHESTPLATE, side));
                dummy.getEquipment().setItem(EquipmentSlot.LEGS, GunItems.vest(Material.LEATHER_LEGGINGS, side));
            }));
            field.add(new Puppet(body, null, (shooter, hurt) -> {
                Player player = shooter.player();
                player.sendActionBar(net.kyori.adventure.text.Component.text(Math.round(hurt.damage())
                        + (hurt.head() ? " 머리" : "")));
                body.playHurtAnimation(0);
            }));
        }
    }

    /** 아무것도 없는 땅. */
    private static final class Empty extends ChunkGenerator {
        @Override
        public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, 0, GROUND, 0);
        }
    }
}
