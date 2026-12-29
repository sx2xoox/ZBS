package zbs.plugin.combat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuned;
import zbs.core.augment.Tuning;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.Reload;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.combat.Combat.Blow;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;

/** 사격, 재장전, 광선 판정. */
public final class Gunfire {

    private static final int MAX_QUEUED_SHOTS = 6;
    /** 상대 클라이언트가 움직임을 부드럽게 잇느라 늦게 보이는 시간(틱). */
    private static final int INTERPOLATION_TICKS = 2;
    /** 벽을 뚫을 때 한 번에 나아가는 거리. */
    private static final double BORE = 0.05;

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final Field field;
    private final Effects effects;
    private final Combat combat;
    private final Projectiles projectiles;
    private final Predicate<Fighter> mayShoot;
    private final Effects.Net net;

    /** @param mayShoot 지금 총을 쏴도 되는 사람인지 */
    public Gunfire(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, Field field,
                   Effects effects, Combat combat, Projectiles projectiles, Predicate<Fighter> mayShoot,
                   Effects.Net net) {
        this.config = config;
        this.fighters = fighters;
        this.field = field;
        this.effects = effects;
        this.combat = combat;
        this.projectiles = projectiles;
        this.mayShoot = mayShoot;
        this.net = net;
    }

    /** 총을 쥐여 주고 가득 채운다. */
    public void arm(Fighter fighter, GunDef gun) {
        fighter.gun = gun;
        fighter.reload = null;
        fighter.shots.clear();
        fighter.bloom.clear();
        fighter.cadence.endBurst();
        retune(fighter, false);
        fighter.rounds = fighter.spec.magazine();
        net.send(fighter.player(), new ModMessage.Reloading(0));
        net.send(fighter.player(), new ModMessage.Ammo(fighter.rounds));
    }

    /** 증강이나 복수자 발동으로 달라진 수치를 다시 계산해 알린다. */
    public void retune(Fighter fighter, boolean avenged) {
        GunDef god = fighter.gun.god();
        fighter.spec = Tuned.apply(fighter.gun.spec(), god == null ? null : god.spec(), fighter.augments(), avenged,
                tuning());
        net.send(fighter.player(), new ModMessage.Weapon(fighter.spec,
                fighter.has(Augment.RECOIL_MASTER) ? tuning().get(Augment.RECOIL_MASTER, "recoil") : 1));
    }

    public void fill(Fighter fighter) {
        cancelReload(fighter);
        fighter.rounds = fighter.spec.magazine();
        net.send(fighter.player(), new ModMessage.Ammo(fighter.rounds));
    }

    public void request(Fighter fighter, ModMessage.Shot shot) {
        if (fighter.shots.size() < MAX_QUEUED_SHOTS) {
            fighter.shots.add(shot);
            pump(fighter);
        }
    }

    public void startReload(Fighter fighter, long now) {
        if (fighter.spec == null || !mayShoot.test(fighter) || fighter.reload != null
                || fighter.rounds >= fighter.spec.magazine()) {
            return;
        }
        fighter.reload = new Reload(fighter.spec, now);
        fighter.reloadAt = (int) now;
        fighter.nextReloadCue = 0;
        fighter.cadence.endBurst();
        net.send(fighter.player(), new ModMessage.Reloading(fighter.spec.reloadTicks()));
    }

    public void cancelReload(Fighter fighter) {
        if (fighter.reload != null) {
            fighter.reload = null;
            net.send(fighter.player(), new ModMessage.Reloading(0));
        }
    }

    public void tick(Fighter fighter, long now) {
        if (fighter.spec == null) {
            return;
        }
        if (fighter.reload != null) {
            tickReload(fighter, now);
        }
        pump(fighter);
    }

    private void tickReload(Fighter fighter, long now) {
        Reload reload = fighter.reload;
        double progress = reload.progress(now);
        var cues = fighter.gun.reload();
        while (fighter.nextReloadCue < cues.size() && progress >= cues.get(fighter.nextReloadCue).at()) {
            var cue = cues.get(fighter.nextReloadCue++).cue();
            for (Fighter other : fighters.get()) {
                // 자기 장전 소리는 모드가 낸다.
                if (other != fighter && other.player().getWorld() == fighter.player().getWorld()) {
                    cue.play(other.player(), fighter.eye(), SoundCategory.PLAYERS);
                }
            }
        }
        Reload.Step step = reload.tick(now, fighter.rounds);
        if (step.rounds() > 0) {
            fighter.rounds += step.rounds();
            fighter.nextReloadCue = 0;
            net.send(fighter.player(), new ModMessage.Ammo(fighter.rounds));
            if (!step.done()) {
                fighter.reloadAt = (int) now;
                net.send(fighter.player(), new ModMessage.Reloading(fighter.spec.reloadTicks()));
            }
        }
        if (step.done()) {
            cancelReload(fighter);
        }
    }

    private void pump(Fighter fighter) {
        if (!mayShoot.test(fighter)) {
            fighter.shots.clear();
            return;
        }
        double now = System.nanoTime() / 5e7;
        while (!fighter.shots.isEmpty() && fighter.cadence.ready(now)) {
            ModMessage.Shot shot = fighter.shots.poll();
            if (fighter.rounds == 0) {
                fighter.shots.clear();
                effects.sound(fighter.eye(), "zbs:part.dry", 0.6f, 1);
                startReload(fighter, org.bukkit.Bukkit.getCurrentTick());
                return;
            }
            cancelReload(fighter);
            WeaponSpec spec = fighter.spec;
            fighter.cadence.shoot(now, spec.mode(), spec.burst(), spec.interval(), spec.burstGap());
            shoot(fighter, shot, now);
        }
    }

    private void shoot(Fighter shooter, ModMessage.Shot aim, double now) {
        WeaponSpec spec = shooter.spec;
        boolean last = shooter.rounds == 1 && spec.magazine() > 1 && shooter.has(Augment.LAST_ROUND);
        shooter.rounds--;
        shooter.fired++;
        shooter.stillSince = org.bukkit.Bukkit.getCurrentTick();
        shooter.shotAt = org.bukkit.Bukkit.getCurrentTick();
        net.send(shooter.player(), new ModMessage.Ammo(shooter.rounds));

        Location eye = shooter.player().getEyeLocation();
        eye.setRotation(aim.yaw(), aim.pitch());
        effects.fire(shooter, shooter.gun, spec);
        Volley volley = new Volley(shooter, eye, last ? tuning().get(Augment.LAST_ROUND, "damage") : 1);
        if (last) {
            effects.sound(eye, "zbs:part.explosion", 3, 1.2f);
        }
        double spread = Ballistics.spreadDegrees(spec, shooter.aiming, shooter.moving, shooter.bloom.value(now));
        if (shooter.has(Augment.TWIN_SHOT)) {
            spread = Math.max(spread, tuning().get(Augment.TWIN_SHOT, "spread"));
        }
        shooter.bloom.shot(now, spec);
        Vector look = home(shooter, eye, spec);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < spec.pellets(); i++) {
            double[] d = Ballistics.deviate(look.getX(), look.getY(), look.getZ(), spread, random.nextDouble(),
                    random.nextDouble());
            Vector direction = new Vector(d[0], d[1], d[2]);
            if (spec.projectile() != null) {
                projectiles.launch(shooter, eye, direction, volley.multiplier);
            } else {
                volley.trace(eye.toVector(), direction, spec.range(), volley.multiplier, false, false, true);
            }
        }
        volley.land();
    }

    /** 자동 유도. 조준선 가까이에 보이는 적이 있으면 그쪽으로 돌린다. */
    private Vector home(Fighter shooter, Location eye, WeaponSpec spec) {
        Vector look = eye.getDirection();
        long now = org.bukkit.Bukkit.getCurrentTick();
        if (!shooter.has(Augment.HOMING) || now < shooter.readyAt.getOrDefault(Augment.HOMING, 0L)) {
            return look;
        }
        double best = Math.toRadians(tuning().get(Augment.HOMING, "degrees"));
        Vector chosen = null;
        List<Target> enemies = new ArrayList<>(fighters.get());
        enemies.addAll(field.puppets());
        for (Target enemy : enemies) {
            if (!enemy.hittableBy(shooter) || enemy.eye().getWorld() != eye.getWorld()) {
                continue;
            }
            Vector chest = enemy.box(rewind(shooter)).getCenter();
            Vector path = chest.clone().subtract(eye.toVector());
            double angle = path.angle(look);
            if (path.length() < spec.range() && angle < best
                    && Effects.sees(eye, chest.toLocation(eye.getWorld()))) {
                best = angle;
                chosen = path.normalize();
            }
        }
        if (chosen == null) {
            return look;
        }
        shooter.readyAt.put(Augment.HOMING, now + tuning().ticks(Augment.HOMING, "cooldown"));
        return chosen;
    }

    private int rewind(Fighter shooter) {
        return Math.min(config.get().rules().rewindTicks(),
                Math.round(shooter.player().getPing() / 50f) + INTERPOLATION_TICKS);
    }

    /** 맞은 사람 한 명에게 한 번에 들어간 피해를 처리한다. 날아가는 탄도 이것을 부른다. */
    void strike(Fighter shooter, Target target, double damage, boolean head, Vector direction, double distance) {
        if (target instanceof Puppet puppet) {
            net.send(shooter.player(), new ModMessage.Hit(head ? ModMessage.HitKind.HEAD : ModMessage.HitKind.BODY));
            puppet.hit(shooter, new Puppet.Hurt(damage + crush(shooter, puppet, direction), head, shooter.entityId()));
            chain(shooter, puppet, damage);
            if (shooter.has(Augment.SLOW_ROUND)) {
                puppet.slowedUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.SLOW_ROUND, "seconds");
            }
            return;
        }
        Fighter victim = (Fighter) target;
        WeaponSpec spec = shooter.spec;
        if (!combat.hurt(victim, shooter, new Blow(damage, head, true, ""))) {
            return;
        }
        chain(shooter, victim, damage);
        if (!victim.alive) {
            return;
        }
        long now = org.bukkit.Bukkit.getCurrentTick();
        if (shooter.has(Augment.SLOW_ROUND)) {
            victim.slowedUntil = now + tuning().ticks(Augment.SLOW_ROUND, "seconds");
            victim.eye().getWorld().spawnParticle(org.bukkit.Particle.SNOWFLAKE, victim.eye(), 10, 0.3, 0.6, 0.3, 0);
        }
        if (shooter.has(Augment.GRAVITY_ROUND) && now >= victim.liftedUntil) {
            int ticks = tuning().ticks(Augment.GRAVITY_ROUND, "seconds");
            victim.liftedUntil = now + ticks + tuning().ticks(Augment.GRAVITY_ROUND, "cooldown");
            victim.player().addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, ticks, 2, false, false));
            effects.sound(victim.eye(), "zbs:fx.lift", 1, 1);
        }
        if (spec.confetti() && distance < 9) {
            net.send(victim.player(), new ModMessage.Screen(Effect.CONFETTI, (float) (1.1 - distance / 10)));
        }
        if (spec.knockback() > 0) {
            fling(shooter, victim, direction, spec);
        }
    }

    /** 밀쳐 벽에 부딪히게 하는 총. 봇은 밀리지 않으므로 바로 뒤에 벽이 있으면 부딪힌 것으로 친다. */
    private static double crush(Fighter shooter, Puppet puppet, Vector direction) {
        GunDef gun = shooter.has(Augment.FUN_GOD) && shooter.gun.god() != null ? shooter.gun.god() : shooter.gun;
        Vector flat = direction.clone().setY(0);
        return gun.slam() > 0 && flat.lengthSquared() > 1e-6 && puppet.eye().getWorld().rayTraceBlocks(puppet.eye(),
                flat.normalize(), 4, FluidCollisionMode.NEVER, true) != null ? gun.slam() : 0;
    }

    private void fling(Fighter shooter, Fighter victim, Vector direction, WeaponSpec spec) {
        combat.push(victim, direction, spec.knockback());
        GunDef gun = shooter.has(Augment.FUN_GOD) && shooter.gun.god() != null ? shooter.gun.god() : shooter.gun;
        if (gun.slam() > 0) {
            victim.flungUntil = org.bukkit.Bukkit.getCurrentTick() + 25;
            victim.flungBy = shooter;
            victim.slam = gun.slam();
            victim.flungSpeed = 0;
        }
    }

    private void chain(Fighter shooter, Target from, double damage) {
        if (!shooter.has(Augment.CHAIN)) {
            return;
        }
        double range = tuning().get(Augment.CHAIN, "range");
        for (Fighter other : fighters.get()) {
            if (other != from && other.hittableBy(shooter)
                    && other.player().getWorld() == from.eye().getWorld()
                    && other.eye().distance(from.eye()) <= range) {
                effects.arc(from.eye().subtract(0, 0.5, 0), other.eye().subtract(0, 0.5, 0));
                combat.hurt(other, shooter, Blow.of(damage * tuning().get(Augment.CHAIN, "damage"), "체인 라이트닝"));
            }
        }
        for (Puppet other : field.puppets()) {
            if (other != from && other.hittableBy(shooter) && other.eye().getWorld() == from.eye().getWorld()
                    && other.eye().distance(from.eye()) <= range) {
                effects.arc(from.eye().subtract(0, 0.5, 0), other.eye().subtract(0, 0.5, 0));
                other.hit(shooter, new Puppet.Hurt(damage * tuning().get(Augment.CHAIN, "damage"), false,
                        shooter.entityId()));
            }
        }
    }

    void explode(Fighter shooter, Location at) {
        if (shooter.alive) {
            combat.explode(at, tuning().get(Augment.EXPLOSIVE, "radius"), tuning().get(Augment.EXPLOSIVE, "damage"),
                    tuning().get(Augment.EXPLOSIVE, "knockback"), shooter, null, "폭발 탄두");
        }
    }

    /** 방금 쏜 발이 세 번째마다 오는 폭발 탄두인지. */
    boolean explosiveShot(Fighter shooter) {
        return shooter.has(Augment.EXPLOSIVE) && shooter.fired % (int) tuning().get(Augment.EXPLOSIVE, "every") == 0;
    }

    private Tuning tuning() {
        return config.get().tuning();
    }

    /** 선분과 만나는 가장 가까운 표적. */
    static Contact nearest(Collection<Fighter> fighters, Field field, Fighter shooter, Vector from, Vector direction,
                           double length, int rewind) {
        Contact best = null;
        List<Target> targets = new ArrayList<>(field.puppets());
        fighters.stream().filter(f -> f.player().getWorld() == shooter.player().getWorld()).forEach(targets::add);
        for (Target target : targets) {
            if (!target.hittableBy(shooter)) {
                continue;
            }
            BoundingBox box = target.box(rewind);
            Vector at = box.contains(from) ? from : null;
            if (at == null) {
                RayTraceResult hit = box.rayTrace(from, direction, length);
                at = hit == null ? null : hit.getHitPosition();
            }
            if (at != null && (best == null || at.distance(from) < best.at.distance(from))) {
                best = new Contact(target, at, box);
            }
        }
        return best;
    }

    record Contact(Target target, Vector at, BoundingBox box) {
        boolean head(double fraction) {
            return Ballistics.isHeadshot(at.getY(), box.getMinY(), box.getHeight(), fraction);
        }
    }

    /** 방아쇠 한 번에 나간 산탄 전부. */
    private final class Volley {

        private final Fighter shooter;
        private final Location eye;
        private final World world;
        private final double multiplier;
        private final int rewind;
        private final Map<Target, Wound> wounds = new HashMap<>();
        private Vector end;

        Volley(Fighter shooter, Location eye, double multiplier) {
            this.shooter = shooter;
            this.eye = eye;
            this.world = eye.getWorld();
            this.multiplier = multiplier;
            this.rewind = rewind(shooter);
        }

        void trace(Vector from, Vector direction, double left, double power, boolean bounced, boolean pierced,
                   boolean first) {
            RayTraceResult wall = world.rayTraceBlocks(from.toLocation(world), direction, left,
                    FluidCollisionMode.NEVER, true);
            double reach = wall == null ? left : wall.getHitPosition().distance(from);
            Contact contact = nearest(fighters.get(), field, shooter, from, direction, reach, rewind);
            Vector stop = contact != null ? contact.at() : wall != null ? wall.getHitPosition()
                    : from.clone().add(direction.clone().multiply(left));
            if (!shooter.spec.quiet() || bounced) {
                effects.tracer(from, stop, world, first, eye, shooter.aiming);
            }
            if (end == null || contact != null) {
                end = stop.clone().subtract(direction.clone().multiply(0.1));
            }
            if (contact != null) {
                boolean head = contact.head(config.get().rules().headFraction());
                double travelled = shooter.spec.range() - left + stop.distance(from);
                wounds.computeIfAbsent(contact.target(), t -> new Wound())
                        .add(Ballistics.damage(shooter.spec, travelled, head) * power, head, direction, travelled);
                effects.flesh(stop.toLocation(world), head, contact.target());
                return;
            }
            if (wall == null || wall.getHitBlock() == null) {
                return;
            }
            effects.impact(wall.getHitBlock(), wall.getHitBlockFace(), stop, config.get().rules().bulletHoles());
            double rest = left - reach;
            if (!pierced && shooter.has(Augment.PIERCE)) {
                Vector exit = bore(stop, direction, tuning().get(Augment.PIERCE, "thickness"));
                if (exit != null) {
                    trace(exit, direction, rest, power * tuning().get(Augment.PIERCE, "damage"), bounced, true, false);
                    return;
                }
            }
            BlockFace face = wall.getHitBlockFace();
            if (!bounced && face != null && shooter.has(Augment.RICOCHET)
                    && wall.getHitBlock().getType().getHardness() >= 0.8) {
                double[] r = Ballistics.reflect(direction.getX(), direction.getY(), direction.getZ(), face.getModX(),
                        face.getModY(), face.getModZ());
                Vector away = new Vector(r[0], r[1], r[2]);
                effects.sound(stop.toLocation(world), "zbs:part.ricochet", 1.2f, 1);
                world.spawnParticle(org.bukkit.Particle.ELECTRIC_SPARK, stop.toLocation(world), 6, 0.05, 0.05, 0.05,
                        0.3);
                trace(stop.clone().add(away.clone().multiply(0.05)), away, rest,
                        power * tuning().get(Augment.RICOCHET, "damage"), true, pierced, false);
            }
        }

        /** 벽 뒤로 나오는 자리. 벽이 두꺼우면 null. */
        private Vector bore(Vector from, Vector direction, double thickness) {
            Vector at = from.clone();
            Vector step = direction.clone().multiply(BORE);
            // 비스듬히 쏘면 같은 벽도 길게 지나간다.
            for (double gone = 0; gone < thickness * 1.5; gone += BORE) {
                at.add(step);
                var block = at.toLocation(world).getBlock();
                var shape = block.getCollisionShape();
                Vector inside = at.clone().subtract(block.getLocation().toVector());
                if (gone > BORE && shape.getBoundingBoxes().stream().noneMatch(box -> box.contains(inside))) {
                    return at;
                }
            }
            return null;
        }

        void land() {
            wounds.forEach((target, wound) -> strike(shooter, target, wound.damage, wound.head, wound.direction,
                    wound.distance));
            if (end != null) {
                Location at = end.toLocation(world);
                if (explosiveShot(shooter)) {
                    explode(shooter, at);
                }
                if (multiplier > 1) {
                    effects.burst(at, 1);
                }
            }
        }
    }

    private static final class Wound {
        private double damage;
        private boolean head;
        private Vector direction;
        private double distance;

        void add(double amount, boolean headshot, Vector along, double travelled) {
            damage += amount;
            head |= headshot;
            direction = along;
            distance = travelled;
        }
    }
}
