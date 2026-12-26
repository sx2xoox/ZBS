package zbs.plugin.zombie;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.util.Vector;
import zbs.core.noise.NoiseBus;
import zbs.core.noise.NoiseEvent;
import zbs.core.zombie.PathBudget;
import zbs.core.zombie.ZombieBrain;
import zbs.core.zombie.ZombieBrain.Action;
import zbs.core.zombie.ZombieBrain.Intent;
import zbs.core.zombie.ZombieBrain.Point;
import zbs.core.zombie.ZombieBrain.State;
import zbs.core.zombie.ZombieSpec;
import zbs.core.zone.Zone;
import zbs.core.zone.ZoneResolver;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.Settings;
import zbs.plugin.config.SoundCue;
import zbs.plugin.config.ZombieDef;

/**
 * 살아 있는 모든 좀비를 관리한다. 바닐라 AI 목표는 지우고 여기서 직접 움직인다.
 *
 * <p>매 틱 전체의 1/think-interval만 순서대로 판단시키고, 경로 탐색 한도가 차면 멈췄다가
 * 다음 틱에 같은 자리부터 이어 간다. 좀비가 몰려도 한 틱의 비용이 일정하다.
 */
public final class ZombieDirector {

    private static final int REPATH_TICKS = 20;
    /** 다른 층으로 가는 길은 찾는 비용이 커서 드물게 다시 찾는다. */
    private static final int FAR_REPATH_TICKS = 70;
    private static final int RETRY_TICKS = 4;
    private static final int WIDE_SEARCH_INTERVAL = 4;

    private final Supplier<GameConfig> config;
    private final Supplier<ZoneResolver> zones;
    private final NoiseBus noise;
    private final ZombieFactory factory;
    private final List<ActiveZombie> active = new ArrayList<>();
    private PathBudget paths;
    private long nextWideSearch;
    private int cursor;
    private double averageMicros;
    private double averagePaths;

    public ZombieDirector(Supplier<GameConfig> config, Supplier<ZoneResolver> zones, NoiseBus noise,
                          ZombieFactory factory) {
        this.config = config;
        this.zones = zones;
        this.noise = noise;
        this.factory = factory;
        reconfigure();
        noise.subscribe(this::onNoise);
    }

    public void reconfigure() {
        paths = new PathBudget(settings().pathsPerTick());
    }

    public Stats stats() {
        int alert = 0;
        for (ActiveZombie zombie : active) {
            if (zombie.brain.state() != State.IDLE) {
                alert++;
            }
        }
        return new Stats(active.size(), alert, averageMicros, averagePaths);
    }

    public Zombie spawn(ZombieDef def, Location at) {
        Zombie mob = factory.spawn(def, at);
        active.add(new ActiveZombie(mob, def));
        return mob;
    }

    /** 수 제한을 지키며 스폰한다. 자리가 없으면 false. */
    private boolean reinforce(ZombieDef def, Location at) {
        if (!settings().limits().allowsReinforcement(active.size(), inChunk(at.getChunk()))) {
            return false;
        }
        spawn(def, at);
        return true;
    }

    public void removeAll() {
        active.forEach(zombie -> zombie.mob.remove());
        active.clear();
        cursor = 0;
    }

    public void tick(long now) {
        long started = System.nanoTime();
        if (now % 20 == 0) {
            prune();
        }
        if (now % settings().ambientInterval() == 0) {
            Bukkit.getOnlinePlayers().forEach(this::spawnAround);
        }
        paths.nextTick();
        int quota = Math.ceilDiv(active.size(), settings().thinkInterval());
        for (int i = 0; i < quota && !active.isEmpty(); i++) {
            if (cursor >= active.size()) {
                cursor = 0;
            }
            if (!think(active.get(cursor), now)) {
                break;
            }
            cursor++;
        }
        averageMicros += ((System.nanoTime() - started) / 1000.0 - averageMicros) * 0.02;
        averagePaths += (paths.used() - averagePaths) * 0.02;
    }

    /** 경로 탐색 한도 때문에 행동하지 못했으면 false. 다음 틱에 다시 부른다. */
    private boolean think(ActiveZombie zombie, long now) {
        Zombie mob = zombie.mob;
        if (!mob.isValid()) {
            return true;
        }
        Player nearest = nearestPlayer(mob.getLocation());
        double distance = nearest == null ? Double.MAX_VALUE : nearest.getLocation().distance(mob.getLocation());
        if (distance > settings().sleepDistance() && zombie.brain.state() == State.IDLE) {
            return true;
        }
        ambient(zombie, now);
        Player target = visibleTarget(zombie);
        State before = zombie.brain.state();
        Intent intent = zombie.brain.think(point(mob.getLocation()),
                target == null ? null : point(target.getLocation()), now);
        if (before != State.CHASE && zombie.brain.state() == State.CHASE && intent.action() != Action.SCREAM) {
            zombie.def.alert().play(mob.getEyeLocation(), SoundCategory.HOSTILE);
        }
        return act(zombie, target, intent, now);
    }

    private boolean act(ActiveZombie zombie, Player target, Intent intent, long now) {
        Zombie mob = zombie.mob;
        switch (intent.action()) {
            case STAND -> {
                mob.getPathfinder().stopPathfinding();
                face(mob, target);
            }
            case WANDER -> {
                if (!mob.getPathfinder().hasPath() && ThreadLocalRandom.current().nextInt(18) == 0) {
                    if (!paths.tryUse()) {
                        return false;
                    }
                    mob.getPathfinder().moveTo(scatter(mob.getLocation(), 9), intent.amount());
                }
            }
            case MOVE -> {
                return move(zombie, intent, now);
            }
            case ATTACK -> {
                face(mob, target);
                mob.swingMainHand();
                zombie.def.attack().play(mob.getEyeLocation(), SoundCategory.HOSTILE);
                mob.attack(target);
            }
            case LUNGE -> {
                Vector leap = target.getLocation().toVector().subtract(mob.getLocation().toVector()).setY(0);
                mob.setVelocity(leap.normalize().multiply(intent.amount()).setY(0.32));
                zombie.def.alert().play(mob.getEyeLocation(), SoundCategory.HOSTILE);
            }
            case WINDUP -> {
                mob.getPathfinder().stopPathfinding();
                face(mob, target);
                zombie.def.alert().play(mob.getEyeLocation(), SoundCategory.HOSTILE);
            }
            case SCREAM -> scream(zombie);
        }
        return true;
    }

    private boolean move(ActiveZombie zombie, Intent intent, long now) {
        Point goal = intent.goal();
        boolean sameGoal = zombie.pathGoal != null && zombie.pathGoal.distanceSquared(goal) < 2.25;
        boolean pathEnded = now >= zombie.pathedAt + REPATH_TICKS && !zombie.mob.getPathfinder().hasPath();
        if (sameGoal && zombie.pathSpeed == intent.amount() && now < zombie.repathAt && !pathEnded) {
            return true;
        }
        Location here = zombie.mob.getLocation();
        boolean otherFloor = Math.abs(here.getY() - goal.y()) > 2;
        // 넓은 탐색은 한 번에 수 ms가 든다. 떼가 한꺼번에 몰려도 틱이 밀리지 않게 전체에서 띄엄띄엄 허용한다.
        if (otherFloor && now < nextWideSearch || !paths.tryUse()) {
            return false;
        }
        if (otherFloor) {
            nextWideSearch = now + WIDE_SEARCH_INTERVAL;
        }
        zombie.pathGoal = goal;
        zombie.pathSpeed = intent.amount();
        Location destination = new Location(here.getWorld(), goal.x(), goal.y(), goal.z());
        // 같은 목표로 가는데 제자리면 무언가에 걸린 것이다. 옆으로 비켜난 뒤 다시 찾는다.
        boolean stuck = sameGoal && now >= zombie.pathedAt + REPATH_TICKS && zombie.pathFrom != null
                && zombie.pathFrom.distanceSquared(point(here)) < 0.25 && here.distanceSquared(destination) > 9;
        zombie.pathFrom = stuck ? null : point(here);
        if (stuck) {
            destination = scatter(here, 5);
        }
        // 공중에 떠 있으면 길을 찾지 못한다. 스폰 직후나 도약 뒤에 멈칫하지 않게 바로 다시 시도한다.
        ZombieFactory.searchWidely(zombie.mob, otherFloor);
        boolean found = zombie.mob.getPathfinder().moveTo(destination, intent.amount());
        zombie.pathedAt = now;
        zombie.repathAt = now + (!found ? RETRY_TICKS : otherFloor ? FAR_REPATH_TICKS : REPATH_TICKS);
        return true;
    }

    private void scream(ActiveZombie zombie) {
        ZombieSpec.Scream scream = zombie.def.spec().scream();
        Location at = zombie.mob.getEyeLocation();
        zombie.def.scream().play(at, SoundCategory.HOSTILE);
        noise.publish(new NoiseEvent(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ(),
                config.get().noises().get(scream.noiseId()), zombie.mob.getUniqueId()));
        ZombieDef caller = config.get().zombies().get(scream.reinforcementId());
        for (int i = 0; i < scream.reinforcements(); i++) {
            Location spot = SpawnSpots.find(at, 14, 26);
            if (spot != null && reinforce(caller, spot)) {
                active.getLast().brain.hear(1.0, point(at), Bukkit.getCurrentTick());
            }
        }
    }

    private void onNoise(NoiseEvent event) {
        for (ActiveZombie zombie : List.copyOf(active)) {
            Zombie mob = zombie.mob;
            if (!mob.getWorld().getUID().equals(event.world()) || mob.getUniqueId().equals(event.source())) {
                continue;
            }
            double loudness = event.loudnessAt(mob.getX(), mob.getY(), mob.getZ());
            if (loudness > 0) {
                // 전부 같은 블록으로 몰리지 않게 목적지를 조금씩 흩뜨린다.
                ThreadLocalRandom random = ThreadLocalRandom.current();
                zombie.brain.hear(loudness, new Point(event.x() + random.nextDouble(-2.5, 2.5), event.y(),
                        event.z() + random.nextDouble(-2.5, 2.5)), Bukkit.getCurrentTick());
            }
        }
    }

    private void spawnAround(Player player) {
        if (!huntable(player)) {
            return;
        }
        Location center = player.getLocation();
        if (zoneAt(center) == null) {
            return;
        }
        Location spot = SpawnSpots.find(center, settings().ambientMin(), settings().ambientMax());
        if (spot == null || SpawnSpots.inPlainSight(player, spot)) {
            return;
        }
        Zone zone = zoneAt(spot);
        if (zone == null || !settings().limits().allowsAmbient(active.size(), inChunk(spot.getChunk()),
                near(center))) {
            return;
        }
        ZombieDef def = pick(zone);
        if (def != null) {
            spawn(def, spot);
        }
    }

    private Zone zoneAt(Location at) {
        return zones.get().at(at.getWorld().getName(), at.getX(), at.getZ()).orElse(null);
    }

    private ZombieDef pick(Zone zone) {
        int total = zone.zombieWeights().values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) {
            return null;
        }
        int ticket = ThreadLocalRandom.current().nextInt(total);
        for (var entry : zone.zombieWeights().entrySet()) {
            ticket -= entry.getValue();
            if (ticket < 0) {
                return config.get().zombies().get(entry.getKey());
            }
        }
        return null;
    }

    private void prune() {
        double limit = settings().despawnDistance();
        active.removeIf(zombie -> {
            if (!zombie.mob.isValid()) {
                return true;
            }
            Player nearest = nearestPlayer(zombie.mob.getLocation());
            if (nearest != null && nearest.getLocation().distance(zombie.mob.getLocation()) <= limit) {
                return false;
            }
            zombie.mob.remove();
            return true;
        });
    }

    private Player visibleTarget(ActiveZombie zombie) {
        Location from = zombie.mob.getLocation();
        double range = zombie.def.spec().sightRange();
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : from.getWorld().getPlayers()) {
            if (!huntable(player)) {
                continue;
            }
            double distance = player.getLocation().distance(from);
            double reach = player.isSneaking() && zombie.brain.state() != State.CHASE
                    ? range * settings().sneakSightFactor() : range;
            if (distance <= reach && distance < bestDistance && zombie.mob.hasLineOfSight(player)) {
                best = player;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static Player nearestPlayer(Location from) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : from.getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(from);
            if (player.getGameMode() != GameMode.SPECTATOR && distance < bestDistance) {
                best = player;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static boolean huntable(Player player) {
        return !player.isDead()
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private int inChunk(Chunk chunk) {
        int count = 0;
        for (ActiveZombie zombie : active) {
            Location at = zombie.mob.getLocation();
            if (at.getWorld() == chunk.getWorld() && at.getBlockX() >> 4 == chunk.getX()
                    && at.getBlockZ() >> 4 == chunk.getZ()) {
                count++;
            }
        }
        return count;
    }

    private int near(Location center) {
        double limit = settings().despawnDistance() * settings().despawnDistance();
        World world = center.getWorld();
        int count = 0;
        for (ActiveZombie zombie : active) {
            Location at = zombie.mob.getLocation();
            if (at.getWorld() == world && at.distanceSquared(center) <= limit) {
                count++;
            }
        }
        return count;
    }

    private static void ambient(ActiveZombie zombie, long now) {
        if (now < zombie.nextAmbient) {
            return;
        }
        int interval = zombie.def.ambientInterval();
        if (zombie.nextAmbient != 0) {
            SoundCue cue = zombie.def.ambient();
            cue.play(zombie.mob.getEyeLocation(), SoundCategory.HOSTILE);
        }
        zombie.nextAmbient = now + ThreadLocalRandom.current().nextInt(interval / 2, interval * 3 / 2 + 1);
    }

    private static void face(Zombie mob, Player target) {
        if (target != null) {
            mob.lookAt(target);
        }
    }

    private static Location scatter(Location from, double radius) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return from.clone().add(random.nextDouble(-radius, radius), 0, random.nextDouble(-radius, radius));
    }

    private static Point point(Location at) {
        return new Point(at.getX(), at.getY(), at.getZ());
    }

    private Settings.Zombies settings() {
        return config.get().settings().zombies();
    }

    /** @param averageMicros 틱당 소요 시간(마이크로초), 이동 평균 */
    public record Stats(int total, int alert, double averageMicros, double averagePaths) {
    }

    private static final class ActiveZombie {
        private final Zombie mob;
        private final ZombieDef def;
        private final ZombieBrain brain;
        private Point pathGoal;
        private Point pathFrom;
        private double pathSpeed;
        private long pathedAt;
        private long repathAt;
        private long nextAmbient;

        ActiveZombie(Zombie mob, ZombieDef def) {
            this.mob = mob;
            this.def = def;
            this.brain = new ZombieBrain(def.spec());
        }
    }
}
