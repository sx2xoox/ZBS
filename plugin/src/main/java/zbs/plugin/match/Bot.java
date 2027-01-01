package zbs.plugin.match;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Mannequin;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuned;
import zbs.core.augment.Tuning;
import zbs.core.match.GasZone;
import zbs.core.match.Squad;
import zbs.core.net.ModMessage.Posture;
import zbs.core.weapon.WeaponSpec;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;
import zbs.plugin.combat.Fighter;
import zbs.plugin.combat.Marksman;
import zbs.plugin.combat.Postures;
import zbs.plugin.combat.Puppet;
import zbs.plugin.combat.Rival;
import zbs.plugin.combat.Target;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.Rules;

/** 봇. 상대편을 찾아다니고, 보이거나 들리는 쪽으로 돌아 쏘고, 다치거나 탄이 떨어지면 숨는다. */
final class Bot implements Rival {

    /** 봇이 쓸 줄 아는 증강. 던지거나 누르는 것과 벽 너머로 맞히는 것은 뺐다. */
    static final Set<Augment> USABLE = Set.of(Augment.LAST_ROUND, Augment.SLOW_ROUND, Augment.VAMPIRE,
            Augment.FAST_RELOAD, Augment.AVENGER, Augment.TWIN_SHOT, Augment.GLASS_CANNON, Augment.MIRROR,
            Augment.GRAVITY_ROUND, Augment.SMALL, Augment.REAPER);

    private static final double RUN = 0.235;
    /** 쏘면서 움직이는 속도. */
    private static final double STEP = 0.13;
    private static final double SIGHT = 80;
    /** 바라보는 쪽에서 이만큼(도) 안에 있어야 눈에 띈다. */
    private static final double FIELD_OF_VIEW = 70;
    private static final double TURN = 15;
    private static final double AIMING_FROM = 7;
    private static final double STRIDE = 2.4;
    /** 은신한 사람은 이보다 가까워야 보인다. */
    private static final double UNHIDDEN = 4;
    /** 자기장이 닿기 이만큼(틱) 전에 피한다. */
    private static final int AHEAD = 100;

    private final Foe foe;
    private final Rules.Skill skill;
    private final Ground ground;
    private final Location middle;
    private final Marksman marksman;
    private final Postures postures;
    private final Mannequin body;
    private final Puppet puppet;
    private final BiConsumer<Fighter, Double> reflected;

    private GunDef gun;
    /** 증강을 반영한 총 수치. */
    private WeaponSpec spec;
    private long avengingUntil;
    private long rushingUntil;
    private int rounds;
    private int reloadAt;
    private boolean reloading;
    private int nextCue;
    private int shotAt;
    private double nextShot;
    private int burst;

    private int cell;
    private final Location at;
    private double yaw;
    private double pitch;
    private final Deque<Integer> path = new ArrayDeque<>();
    private long thinkAt;
    private double walked;
    private boolean retreated;
    private boolean fleeing;
    private boolean fled;

    private Target enemy;
    private long seenSince;
    private long lostAt;
    /** 마지막으로 보거나 들은 자리. 없으면 null. */
    private Location clue;
    private long heard;

    Bot(Foe foe, Rules.Skill skill, Ground ground, Location middle, Marksman marksman, Postures postures,
        BiConsumer<Fighter, Double> reflected) {
        this.foe = foe;
        this.skill = skill;
        this.ground = ground;
        this.middle = middle;
        this.marksman = marksman;
        this.postures = postures;
        this.puppet = foe.puppet;
        this.body = puppet.body();
        this.reflected = reflected;
        at = body.getLocation();
        yaw = at.getYaw();
        cell = Math.max(0, ground.nearest(at));
        heard = Bukkit.getCurrentTick();
    }

    @Override
    public String name() {
        return foe.name;
    }

    @Override
    public Squad squad() {
        return foe.squad;
    }

    @Override
    public String gun() {
        return gun.id();
    }

    @Override
    public int entityId() {
        return body.getEntityId();
    }

    @Override
    public Location eye() {
        Location eye = at.clone().add(0, body.getEyeHeight(), 0);
        eye.setRotation((float) yaw, (float) pitch);
        return eye;
    }

    @Override
    public void reflect(Fighter owner, double damage) {
        reflected.accept(owner, damage);
    }

    void arm(GunDef gun) {
        this.gun = gun;
        retune(false);
        rounds = spec.magazine();
        reloading = false;
    }

    private void retune(boolean avenged) {
        spec = Tuned.apply(gun.spec(), null, foe.augments, avenged, marksman.tuning());
    }

    /** 증강이 바뀌었다. */
    void retune() {
        if (gun != null) {
            retune(avengingUntil != 0);
        }
    }

    /** 바로 장전하고 한동안 빠르게 쏜다. */
    void avenge() {
        if (gun != null) {
            avengingUntil = Bukkit.getCurrentTick() + marksman.tuning().ticks(Augment.AVENGER, "seconds");
            retune(true);
            rounds = spec.magazine();
            reloading = false;
        }
    }

    @Override
    public Set<Augment> augments() {
        return foe.augments;
    }

    @Override
    public void landed(double dealt, boolean killed) {
        if (!foe.alive()) {
            return;
        }
        Tuning tuning = marksman.tuning();
        if (foe.augments.contains(Augment.VAMPIRE)) {
            heal(dealt * tuning.get(Augment.VAMPIRE, "heal"));
        }
        if (killed && foe.augments.contains(Augment.REAPER)) {
            heal(foe.maxHealth * tuning.get(Augment.REAPER, "heal"));
            rounds = spec.magazine();
            reloading = false;
            rushingUntil = Bukkit.getCurrentTick() + tuning.ticks(Augment.REAPER, "seconds");
        }
    }

    private void heal(double amount) {
        foe.health = Math.min(foe.maxHealth, foe.health + amount);
    }

    /** 맞으면 쏜 쪽을 알아챈다. */
    void struck(Location from) {
        if (from != null) {
            clue = from;
            if (enemy == null) {
                path.clear();
                thinkAt = 0;
            }
        }
    }

    /** @param gas 아직 좁혀 오지 않으면 null */
    void tick(long now, GasZone gas, long gasAge) {
        if (gun == null) {
            return;
        }
        if (avengingUntil != 0 && now >= avengingUntil) {
            avengingUntil = 0;
            retune(false);
        }
        boolean blind = now < puppet.blindUntil;
        if (now % 2 == body.getEntityId() % 2) {
            look(now, blind);
            listen(now);
        }
        fleeing = gas != null && gas.outside(at.getX(), at.getZ(), gasAge + AHEAD);
        if (fleeing && !fled) {
            thinkAt = now;
        }
        fled = fleeing;
        if (now >= thinkAt || path.isEmpty() && enemy == null && thinkAt - now > 20) {
            think(now);
        }
        walk(now, blind);
        face();
        reload(now);
        if (enemy != null && !blind) {
            shoot(now);
        }
        if (!body.isValid()) {
            // 거울 방패에 자기 총알을 맞고 쓰러졌다.
            return;
        }
        body.teleport(facing());
        puppet.remember();
        postures.show(this, new Posture(entityId(), aims(), reloading ? spec.reloadTicks() : 0,
                reloading ? reloadAt : 0, shotAt, (float) spec.recoil().pitchDegrees(), spec.quiet()));
    }

    private Location facing() {
        Location to = at.clone();
        to.setRotation((float) yaw, (float) pitch);
        return to;
    }

    private boolean aims() {
        return enemy != null && !reloading && enemy.eye().distance(eye()) > AIMING_FROM;
    }

    // ── 보고 듣기

    private void look(long now, boolean blind) {
        Target seen = blind ? null : marksman.prey(this).stream().filter(this::notices)
                .min(Comparator.comparingDouble(target -> target.eye().distance(eye()))).orElse(null);
        if (seen != null) {
            // 모퉁이에서 잠깐 놓쳤다 다시 본 사람에게는 바로 반응한다.
            if (enemy == null && now - lostAt > 25) {
                seenSince = now;
                thinkAt = Math.min(thinkAt, now + 4);
            }
            enemy = seen;
            clue = seen.box(0).getCenter().toLocation(at.getWorld());
        } else if (enemy != null) {
            enemy = null;
            lostAt = now;
            thinkAt = Math.min(thinkAt, now + 12);
        }
    }

    private boolean notices(Target target) {
        Location eye = eye();
        Vector way = target.eye().toVector().subtract(eye.toVector());
        double distance = way.length();
        if (distance > SIGHT || target instanceof Fighter fighter && fighter.hidden && distance > UNHIDDEN) {
            return false;
        }
        boolean ahead = target == enemy || distance < 3
                || Math.toDegrees(way.angle(eye.getDirection())) < FIELD_OF_VIEW;
        return ahead && marksman.sees(eye, target);
    }

    private void listen(long now) {
        for (Fighter fighter : marksman.people(this)) {
            if (fighter.spec != null) {
                hear(now, fighter.player().getLocation(), fighter.shotAt, fighter.spec.quiet());
            }
        }
        for (Marksman.Noise noise : marksman.noises()) {
            if (!noise.squad().equals(foe.squad)) {
                hear(now, noise.at(), noise.tick(), noise.quiet());
            }
        }
    }

    private void hear(long now, Location from, long shot, boolean quiet) {
        if (shot <= heard || from.getWorld() != at.getWorld() || from.distance(at) > (quiet ? 12 : 48)) {
            return;
        }
        heard = shot;
        if (enemy == null) {
            // 소리만으로는 자리를 어림할 뿐이다.
            ThreadLocalRandom random = ThreadLocalRandom.current();
            clue = from.clone().add(random.nextDouble(-4, 4), 0, random.nextDouble(-4, 4));
            thinkAt = Math.min(thinkAt, now + 6);
        }
    }

    // ── 어디로 갈지

    private void think(long now) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (fleeing) {
            go(centre());
            thinkAt = now + 40;
            return;
        }
        boolean weak = foe.health < foe.maxHealth * 0.35 && !retreated;
        if (enemy != null && (weak || reloading)) {
            retreated |= weak;
            hide(enemy.eye());
            thinkAt = now + random.nextInt(35, 60);
            return;
        }
        if (enemy != null) {
            skirmish(random);
            thinkAt = now + random.nextInt(14, 36);
            return;
        }
        if (clue != null) {
            int to = ground.nearest(clue);
            if (to >= 0 && clue.distance(at) > 3) {
                go(to);
                thinkAt = now + 60;
                if (!path.isEmpty()) {
                    return;
                }
            }
            clue = null;
        }
        roam(random);
        thinkAt = now + (path.isEmpty() ? 10 : 120);
    }

    /** 맵 가운데 둘레의 한 자리. 자기장은 이리로 좁혀 온다. 봇끼리 겹치지 않게 조금씩 다르다. */
    private int centre() {
        int middlemost = IntStream.of(ground.rooms()).boxed().min(Comparator.comparingDouble(room -> {
            Location spot = ground.spot(room);
            return Math.hypot(spot.getX() - middle.getX(), spot.getZ() - middle.getZ());
        })).orElse(cell);
        List<Integer> around = ground.within(middlemost, 3);
        return around.get(body.getEntityId() * 7 % around.size());
    }

    /** 총에 맞는 거리를 지키며 옆으로 움직인다. */
    private void skirmish(ThreadLocalRandom random) {
        double wanted = switch (spec.type()) {
            case SHOTGUN -> 6;
            case PISTOL, SMG -> 12;
            case FUN -> 11;
            case RIFLE -> 19;
            default -> 32;
        };
        List<Integer> near = ground.within(cell, 6);
        Collections.shuffle(near);
        double best = Double.NEGATIVE_INFINITY;
        int to = cell;
        for (int option : near.subList(0, Math.min(14, near.size()))) {
            Location eye = ground.spot(option).add(0, 1.62, 0);
            double score = -Math.abs(eye.distance(enemy.eye()) - wanted) + random.nextDouble(7)
                    + (marksman.sees(eye, enemy) ? 6 : 0);
            if (score > best) {
                best = score;
                to = option;
            }
        }
        go(to);
    }

    /** 상대에게 보이지 않는 가까운 칸으로 간다. */
    private void hide(Location from) {
        List<Integer> near = ground.within(cell, 12);
        // 가까운 것부터 보되 모두 재지는 않는다.
        for (int i = 1; i < near.size(); i += 1 + near.size() / 50) {
            Location eye = ground.spot(near.get(i)).add(0, 1.62, 0);
            if (enemy != null && !marksman.sees(eye, enemy)) {
                go(near.get(i));
                return;
            }
        }
    }

    /** 단서가 없으면 돌아다닌다. 라운드가 늘어지지 않게 가끔은 상대가 있는 쪽을 뒤진다. */
    private void roam(ThreadLocalRandom random) {
        List<Integer> rooms = new ArrayList<>();
        Location person = marksman.prey(this).stream().map(Target::eye)
                .min(Comparator.comparingDouble(spot -> spot.distance(at))).orElse(at);
        boolean hunt = random.nextInt(100) < skill.hunt();
        for (int i = 0; i < 30; i++) {
            int room = ground.rooms()[random.nextInt(ground.rooms().length)];
            if (!hunt || ground.spot(room).distance(person) < 24) {
                rooms.add(room);
                break;
            }
        }
        if (!rooms.isEmpty()) {
            go(rooms.getFirst());
        }
    }

    private void go(int to) {
        // 뛰어내리는 도중에는 방향을 바꾸지 않는다.
        if (at.getY() < ground.spot(cell).getY() - 1.1) {
            return;
        }
        path.clear();
        if (to >= 0 && to != cell) {
            path.addAll(ground.path(cell, to));
        }
    }

    // ── 움직임

    private void walk(long now, boolean blind) {
        if (path.isEmpty() || blind) {
            return;
        }
        int next = path.peek();
        if (!ground.clear(next)) {
            path.clear();
            thinkAt = now;
            return;
        }
        Location to = ground.spot(next);
        double speed = (enemy != null && !reloading && !fleeing ? STEP : RUN) * skill.speed() * gun.speed();
        if (foe.augments.contains(Augment.SMALL)) {
            speed *= marksman.tuning().get(Augment.SMALL, "speed");
        }
        if (now < rushingUntil) {
            speed *= marksman.tuning().get(Augment.REAPER, "speed");
        }
        if (now < puppet.slowedUntil) {
            speed *= marksman.tuning().get(Augment.SLOW_ROUND, "slow");
        }
        double x = to.getX() - at.getX();
        double z = to.getZ() - at.getZ();
        double left = Math.hypot(x, z);
        double rise = to.getY() - at.getY();
        // 턱은 뛰어올라 넘고, 내려갈 때는 건너간 다음 떨어진다.
        if (rise > 0.6) {
            speed *= 0.45;
        }
        at.setY(at.getY() + (rise > 0 ? Math.min(rise, 0.26) : left < 0.5 ? Math.max(rise, -0.42) : 0));
        if (left <= speed) {
            at.setX(to.getX());
            at.setZ(to.getZ());
            if (Math.abs(to.getY() - at.getY()) < 0.05) {
                at.setY(to.getY());
                cell = path.poll();
            }
        } else {
            at.add(x / left * speed, 0, z / left * speed);
        }
        walked += Math.min(left, speed);
        if (walked > STRIDE) {
            walked = 0;
            var ground = at.getBlock().getRelative(BlockFace.DOWN);
            at.getWorld().playSound(at, ground.getBlockSoundGroup().getStepSound(), SoundCategory.PLAYERS, 0.35f, 1);
        }
        if (enemy == null) {
            gaze(x, z);
        }
    }

    private double wantedYaw;
    private double wantedPitch;

    /** 걷는 동안에는 가는 쪽을 본다. 단서가 가까우면 그쪽을 본다. */
    private void gaze(double x, double z) {
        Location target = clue != null && clue.distance(at) < 14 ? clue.clone().subtract(at) : null;
        if (target != null) {
            x = target.getX();
            z = target.getZ();
        }
        if (Math.hypot(x, z) > 0.05) {
            wantedYaw = Math.toDegrees(Math.atan2(-x, z));
        }
        wantedPitch = 0;
    }

    private void face() {
        if (enemy != null) {
            // 가슴과 목 사이를 겨눈다.
            Vector way = enemy.eye().subtract(0, 0.4, 0).toVector().subtract(eye().toVector());
            if (gun != null && spec.projectile() != null) {
                lead(way, spec.projectile());
            }
            wantedYaw = Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
            wantedPitch = -Math.toDegrees(Math.atan2(way.getY(), Math.hypot(way.getX(), way.getZ())));
        } else if (path.isEmpty() && clue != null) {
            gaze(0, 0);
        }
        yaw += Math.clamp(offset(), -TURN, TURN);
        pitch += Math.clamp(wantedPitch - pitch, -TURN, TURN);
    }

    /** 날아가는 탄은 상대가 갈 곳을, 떨어질 만큼 높여 겨눈다. */
    private void lead(Vector way, WeaponSpec.Projectile shape) {
        double ticks = Math.min(way.length() / shape.speed(), 40);
        Vector moved = enemy.box(0).getCenter().subtract(enemy.box(4).getCenter()).multiply(0.25);
        way.add(moved.setY(0).multiply(ticks));
        way.setY(way.getY() + shape.gravity() * ticks * ticks / 2);
    }

    private double offset() {
        return Math.IEEEremainder(wantedYaw - yaw, 360);
    }

    // ── 총

    private void reload(long now) {
        if (!reloading) {
            // 싸우지 않을 때는 미리 채운다.
            if (rounds == 0 || enemy == null && now - lostAt > 30 && rounds < spec.magazine() * 0.6) {
                reloading = true;
                reloadAt = (int) now;
                nextCue = 0;
                burst = 0;
                if (enemy != null) {
                    thinkAt = 0;
                }
            }
            return;
        }
        double progress = (now - reloadAt) / (double) spec.reloadTicks();
        while (nextCue < gun.reload().size() && progress >= gun.reload().get(nextCue).at()) {
            marksman.cue(eye(), gun.reload().get(nextCue++).cue());
        }
        if (progress < 1) {
            return;
        }
        boolean single = spec.reloadStyle() == ReloadStyle.SINGLE;
        rounds = single ? rounds + 1 : spec.magazine();
        reloading = single && rounds < spec.magazine() && !(enemy != null && rounds >= 3);
        reloadAt = (int) now;
        nextCue = 0;
    }

    private void shoot(long now) {
        if (reloading || now - seenSince < skill.react() || Math.abs(offset()) > 8
                || enemy.eye().distance(at) > spec.range()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        nextShot = Math.max(nextShot, now - 1);
        while (nextShot <= now && rounds > 0) {
            if (burst == 0) {
                burst = switch (spec.mode()) {
                    case SEMI -> 1;
                    case BURST -> spec.burst();
                    case AUTO -> random.nextInt(3, 8);
                };
            }
            boolean last = rounds == 1 && spec.magazine() > 1 && foe.augments.contains(Augment.LAST_ROUND);
            rounds--;
            burst--;
            shotAt = (int) now;
            // 처음 본 순간과 상대가 뛸 때는 더 빗나간다.
            double settle = 1 + Math.max(0, 1 - (now - seenSince - skill.react()) / 25.0);
            double dodge = enemy instanceof Fighter fighter && fighter.moving ? 1.35 : 1;
            marksman.fire(this, eye(), gun, spec, aims(), skill.error() * settle * dodge, skill.damage(),
                    last);
            if (!foe.alive()) {
                // 거울 방패에 자기 총알을 맞고 쓰러졌다.
                return;
            }
            nextShot += burst > 0 ? spec.mode() == FireMode.BURST ? spec.burstGap() : spec.interval()
                    : Math.max(spec.interval(), 4) + random.nextInt(skill.pause(), skill.pause() * 2 + 1);
        }
    }
}
