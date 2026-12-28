package zbs.plugin.combat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.SoundCue;

/** 봇이 보고 쏘는 일. 사람의 사격은 {@link Gunfire}가 맡는다. */
public final class Marksman {

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final Field field;
    private final Effects effects;
    private final Combat combat;

    public Marksman(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, Field field,
                    Effects effects, Combat combat) {
        this.config = config;
        this.fighters = fighters;
        this.field = field;
        this.effects = effects;
        this.combat = combat;
    }

    public Collection<Fighter> people(Location near) {
        return fighters.get().stream().filter(f -> f.alive && f.squad != null
                && f.player().getWorld() == near.getWorld()).toList();
    }

    /** 봇이 노릴 만한 것. 사람과, 사람인 척하는 분신. */
    public List<Target> prey(Location near) {
        List<Target> prey = new ArrayList<>(people(near));
        field.puppets().stream().filter(p -> p.decoy() && p.body().isValid()).forEach(prey::add);
        return prey;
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
     * @param error 총의 탄 퍼짐에 더할 손의 오차(도)
     * @param power 피해 배율
     */
    public void fire(Rival who, Location eye, GunDef gun, boolean aiming, double error, double power) {
        WeaponSpec spec = gun.spec();
        effects.fire(null, eye, aiming, gun, spec);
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
            RayTraceResult wall = eye.getWorld().rayTraceBlocks(eye, way, spec.range(), FluidCollisionMode.NEVER, true);
            Vector stop = wall == null ? eye.toVector().add(way.clone().multiply(spec.range())) : wall.getHitPosition();
            Target hit = null;
            for (Target target : prey(eye)) {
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
                effects.flesh(stop.toLocation(eye.getWorld()), top);
                struck = hit;
                damage += Ballistics.damage(spec, stop.distance(eye.toVector()), top) * power;
                head |= top;
            } else if (wall != null && wall.getHitBlock() != null) {
                effects.impact(wall.getHitBlock(), wall.getHitBlockFace(), stop, config.get().rules().bulletHoles());
            }
        }
        if (struck instanceof Fighter victim) {
            if (combat.hurt(victim, null, new Combat.Blow(damage, head, true, "", who)) && spec.knockback() > 0) {
                combat.push(victim, look, spec.knockback());
            }
        } else if (struck instanceof Puppet decoy) {
            decoy.hit(null, new Puppet.Hurt(damage, head, who.entityId()));
        }
    }

    public void cue(Location at, SoundCue cue) {
        fighters.get().stream().filter(f -> f.player().getWorld() == at.getWorld())
                .forEach(f -> cue.play(f.player(), at, SoundCategory.PLAYERS));
    }
}
