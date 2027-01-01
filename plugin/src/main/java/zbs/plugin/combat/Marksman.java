package zbs.plugin.combat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuning;
import zbs.core.match.Squad;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.SoundCue;

/** 봇이 보고 쏘는 일. 사람의 사격은 {@link Gunfire}가 맡는다. */
public final class Marksman {

    private static final int NOISE_TICKS = 40;

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final Field field;
    private final Effects effects;
    private final Combat combat;
    private final Projectiles projectiles;
    private final Deque<Noise> noises = new ArrayDeque<>();

    public Marksman(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, Field field,
                    Effects effects, Combat combat, Projectiles projectiles) {
        this.config = config;
        this.fighters = fighters;
        this.field = field;
        this.effects = effects;
        this.combat = combat;
        this.projectiles = projectiles;
    }

    /** 총소리. */
    public record Noise(Squad squad, Location at, long tick, boolean quiet) {
    }

    /** 상대편의 살아 있는 사람. */
    public Collection<Fighter> people(Rival who) {
        return fighters.get().stream().filter(f -> f.alive && f.squad != null && !f.squad.equals(who.squad())
                && f.player().getWorld() == who.eye().getWorld()).toList();
    }

    /** 봇이 노릴 만한 것. 상대편의 사람과 봇, 사람인 척하는 분신. */
    public List<Target> prey(Rival who) {
        List<Target> prey = new ArrayList<>(people(who));
        field.puppets().stream().filter(p -> p.squad() != null && !p.squad().equals(who.squad())
                && p.body().isValid()).forEach(prey::add);
        return prey;
    }

    /** 요즘 봇들이 낸 총소리. 오래된 것부터. */
    public Collection<Noise> noises() {
        return noises;
    }

    /** 벽과 연막에 가리지 않는지. */
    public boolean sees(Location eye, Target target) {
        Location other = target.eye();
        Location chest = target.box(0).getCenter().toLocation(eye.getWorld());
        return !field.smoky(eye.toVector(), other.toVector())
                && (Effects.sees(eye, other) || Effects.sees(eye, chest));
    }

    /**
     * 방아쇠 한 번.
     *
     * @param spec  증강을 반영한 총 수치
     * @param error 총의 탄 퍼짐에 더할 손의 오차(도)
     * @param power 피해 배율
     * @param last  막탄 폭주로 나가는 마지막 한 발인지
     */
    public void fire(Rival who, Location eye, GunDef gun, WeaponSpec spec, boolean aiming, double error, double power,
                     boolean last) {
        if (last) {
            power *= tuning().get(Augment.LAST_ROUND, "damage");
            effects.sound(eye, "zbs:part.explosion", 3, 1.2f);
        }
        effects.fire(null, eye, aiming, gun, spec);
        long now = Bukkit.getCurrentTick();
        noises.add(new Noise(who.squad(), eye, now, spec.quiet()));
        while (now - noises.peek().tick() > NOISE_TICKS) {
            noises.remove();
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector look = eye.getDirection();
        double[] aim = Ballistics.deviate(look.getX(), look.getY(), look.getZ(), error, random.nextDouble(),
                random.nextDouble());
        double spread = aiming ? spec.spreadAim() : spec.spreadHip();
        Target struck = null;
        double damage = 0;
        boolean head = false;
        for (int i = 0; i < spec.pellets(); i++) {
            double[] d = Ballistics.deviate(aim[0], aim[1], aim[2], spread, random.nextDouble(), random.nextDouble());
            Vector way = new Vector(d[0], d[1], d[2]);
            if (spec.projectile() != null) {
                launch(who, eye, way, gun, spec, power);
                continue;
            }
            RayTraceResult wall = eye.getWorld().rayTraceBlocks(eye, way, spec.range(), FluidCollisionMode.NEVER, true);
            Vector stop = wall == null ? eye.toVector().add(way.clone().multiply(spec.range())) : wall.getHitPosition();
            Target hit = null;
            for (Target target : prey(who)) {
                BoundingBox box = target.box(0);
                RayTraceResult contact = box.rayTrace(eye.toVector(), way, stop.distance(eye.toVector()));
                if (contact != null) {
                    stop = contact.getHitPosition();
                    hit = target;
                }
            }
            if (!spec.quiet()) {
                effects.tracer(eye.toVector(), stop, eye.getWorld(), true, eye, aiming);
            }
            if (hit != null) {
                BoundingBox box = hit.box(0);
                boolean top = Ballistics.isHeadshot(stop.getY(), box.getMinY(), box.getHeight(),
                        config.get().rules().headFraction());
                effects.flesh(stop.toLocation(eye.getWorld()), top, hit);
                struck = hit;
                damage += Ballistics.damage(spec, stop.distance(eye.toVector()), top) * power;
                head |= top;
            } else if (wall != null && wall.getHitBlock() != null) {
                effects.impact(wall.getHitBlock(), wall.getHitBlockFace(), stop, config.get().rules().bulletHoles());
            }
        }
        if (struck != null) {
            strike(who, spec, struck, new Combat.Blow(damage, head, true, "", who), look);
        }
    }

    private void launch(Rival who, Location eye, Vector way, GunDef gun, WeaponSpec spec, double power) {
        WeaponSpec.Projectile shape = spec.projectile();
        projectiles.launch(new Projectiles.Gunner() {
            @Override
            public Gunfire.Contact aim(Vector from, Vector direction, double reach) {
                Gunfire.Contact best = null;
                for (Target target : prey(who)) {
                    BoundingBox box = target.box(0);
                    RayTraceResult contact = box.rayTrace(from, direction,
                            best == null ? reach : best.at().distance(from));
                    if (contact != null) {
                        best = new Gunfire.Contact(target, contact.getHitPosition(), box);
                    }
                }
                return best;
            }

            @Override
            public void hit(Gunfire.Contact contact, boolean head, Vector direction, double travelled) {
                strike(who, spec, contact.target(), new Combat.Blow(Ballistics.damage(spec, 0, head) * power, head,
                        true, "", who), direction);
            }

            @Override
            public void finish(Location where, Target struck) {
                if (shape.radius() > 0) {
                    explode(who, spec, where, struck, power);
                }
            }
        }, eye, way, gun, shape, shape.bounces());
    }

    /** 터지는 탄. 직접 맞은 것은 폭발 피해를 받지 않는다. */
    private void explode(Rival who, WeaponSpec spec, Location where, Target spared, double power) {
        double radius = spec.projectile().radius();
        effects.burst(where, radius);
        for (Target near : prey(who)) {
            Vector away = near.box(0).getCenter().subtract(where.toVector());
            double distance = Math.max(0, away.length() - 0.5);
            if (near != spared && distance <= radius
                    && Effects.sees(where.clone().add(0, 0.1, 0), near.eye())) {
                double strength = 1 - 0.6 * distance / radius;
                strike(who, spec, near, new Combat.Blow(spec.damage() * power * 0.7 * strength, false, false,
                        spec.name(), who), away);
            }
        }
    }

    /** 맞은 것 하나의 피해와 증강 효과를 처리한다. */
    private void strike(Rival who, WeaponSpec spec, Target struck, Combat.Blow blow, Vector way) {
        boolean slows = blow.bullet() && who.augments().contains(Augment.SLOW_ROUND);
        if (struck instanceof Fighter victim) {
            double before = victim.health;
            if (!combat.hurt(victim, null, blow)) {
                return;
            }
            if (victim.alive) {
                if (spec.knockback() > 0) {
                    combat.push(victim, way, spec.knockback());
                }
                if (slows) {
                    combat.slow(victim);
                }
                if (blow.bullet() && who.augments().contains(Augment.GRAVITY_ROUND)) {
                    combat.lift(victim);
                }
            }
            who.landed(Math.min(before, blow.damage()), !victim.alive);
        } else if (struck instanceof Puppet puppet) {
            if (!puppet.hit(null, new Puppet.Hurt(blow.damage(), blow.head(), blow.bullet(), who.entityId()))) {
                return;
            }
            boolean killed = !puppet.body().isValid();
            if (!killed && slows) {
                puppet.slowedUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.SLOW_ROUND, "seconds");
            }
            who.landed(puppet.decoy() ? 0 : blow.damage(), killed && !puppet.decoy());
        }
    }

    /** 봇의 거울 방패가 쏜 사람에게 총알을 돌려보낸다. */
    public void reflect(Rival owner, Fighter shooter, double damage) {
        combat.hurt(shooter, null, new Combat.Blow(damage, false, false, "거울 방패", owner));
    }

    public Tuning tuning() {
        return config.get().tuning();
    }

    public void cue(Location at, SoundCue cue) {
        fighters.get().stream().filter(f -> f.player().getWorld() == at.getWorld())
                .forEach(f -> cue.play(f.player(), at, SoundCategory.PLAYERS));
    }
}
