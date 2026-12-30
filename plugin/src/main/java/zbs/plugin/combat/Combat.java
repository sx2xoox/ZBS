package zbs.plugin.combat;

import java.util.Collection;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import zbs.core.augment.Tuning;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.net.ModMessage.HitKind;
import zbs.plugin.config.GameConfig;

/** 체력과 죽음. 바닐라 피해는 쓰지 않는다. */
public final class Combat {

    /** 바닐라 하트 하나가 몇인지. 체력 100이 하트 20칸이다. */
    public static final double HEALTH_PER_HEART = 5;

    /** 죽었을 때. */
    public interface Down {
        void accept(Fighter victim, Fighter killer, Blow blow);
    }

    /**
     * @param bullet 총알 한 번. 거울 방패가 막을 수 있다
     * @param cause  총이 아닌 이유. 총이면 빈 문자열
     * @param rival  봇이 쏜 것이면 그 봇. 아니면 null
     */
    /** 자기장에 탔을 때 적는 말. */
    public static final String ZONE = "자기장";

    public record Blow(double damage, boolean head, boolean bullet, String cause, Rival rival) {
        public Blow(double damage, boolean head, boolean bullet, String cause) {
            this(damage, head, bullet, cause, null);
        }

        static Blow of(double damage, String cause) {
            return new Blow(damage, false, false, cause);
        }
    }

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final BooleanSupplier live;
    private final Field field;
    private final Effects effects;
    private final Effects.Net net;
    private final Down down;

    public Combat(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, BooleanSupplier live,
                  Field field, Effects effects, Effects.Net net, Down down) {
        this.config = config;
        this.fighters = fighters;
        this.live = live;
        this.field = field;
        this.effects = effects;
        this.net = net;
        this.down = down;
    }

    /** @return 실제로 맞았으면 true. 거울 방패가 돌려보냈으면 false */
    public boolean hurt(Fighter victim, Fighter attacker, Blow blow) {
        if (!victim.alive || !live.getAsBoolean() || blow.damage() <= 0) {
            return false;
        }
        boolean shot = blow.rival() != null || attacker != null && attacker != victim;
        if (blow.bullet() && shot && victim.has(Augment.MIRROR)
                && victim.charges.merge(Augment.MIRROR, -1, (a, b) -> a + b) >= 0) {
            effects.sound(victim.eye(), "zbs:fx.mirror", 1.5f, 1);
            effects.arc(victim.eye(), blow.rival() != null ? blow.rival().eye() : attacker.eye());
            if (blow.rival() != null) {
                blow.rival().reflect(victim, blow.damage());
                return false;
            }
            hurt(attacker, victim, Blow.of(blow.damage(), "거울 방패"));
            return false;
        }
        double dealt = Math.min(blow.damage(), victim.health);
        victim.health -= dealt;
        if (shot) {
            victim.wounds.merge(blow.rival() != null ? blow.rival().name() : attacker.player().getName(), dealt,
                    Double::sum);
        }
        boolean dead = victim.health <= 0.001;
        if (attacker != null && attacker != victim) {
            attacker.damageDealt += dealt;
            net.send(attacker.player(), new ModMessage.Hit(dead ? HitKind.KILL
                    : blow.head() ? HitKind.HEAD : HitKind.BODY));
            if (attacker.alive && attacker.has(Augment.VAMPIRE)) {
                heal(attacker, dealt * config.get().tuning().get(Augment.VAMPIRE, "heal"));
            }
        }
        if (dead) {
            down.accept(victim, attacker, blow);
            return true;
        }
        showHealth(victim);
        Location from = blow.rival() != null ? blow.rival().eye()
                : attacker == null ? victim.player().getLocation() : attacker.player().getLocation();
        Vector toward = from.toVector().subtract(victim.player().getLocation().toVector());
        float yaw = (float) Math.toDegrees(Math.atan2(toward.getZ(), toward.getX())) - victim.player().getYaw();
        victim.player().playHurtAnimation(yaw);
        effects.sound(victim.player().getLocation(), blow.cause().equals(ZONE) ? "zbs:fx.shock" : "zbs:fx.hurt", 0.7f, 1);
        net.send(victim.player(), new ModMessage.Screen(Effect.HURT,
                (float) Math.clamp(dealt / 40, 0.25, 1)));
        if (shot) {
            net.send(victim.player(), new ModMessage.Struck(
                    (float) Math.toDegrees(Math.atan2(-toward.getX(), toward.getZ())),
                    (float) Math.clamp(dealt / 40, 0.25, 1)));
        }
        return true;
    }

    /** 감속탄에 맞았다. */
    void slow(Fighter victim) {
        victim.slowedUntil = Bukkit.getCurrentTick() + config.get().tuning().ticks(Augment.SLOW_ROUND, "seconds");
        effects.frost(victim.eye());
    }

    /** 중력 탄두에 맞았다. 잇따라 맞아도 한동안은 다시 뜨지 않는다. */
    void lift(Fighter victim) {
        long now = Bukkit.getCurrentTick();
        if (now < victim.liftedUntil) {
            return;
        }
        Tuning tuning = config.get().tuning();
        int ticks = tuning.ticks(Augment.GRAVITY_ROUND, "seconds");
        victim.liftedUntil = now + ticks + tuning.ticks(Augment.GRAVITY_ROUND, "cooldown");
        victim.player().addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, ticks, 2, false, false));
        effects.sound(victim.eye(), "zbs:fx.lift", 1, 1);
    }

    public void heal(Fighter fighter, double amount) {
        fighter.health = Math.min(fighter.maxHealth, fighter.health + amount);
        showHealth(fighter);
    }

    public static void showHealth(Fighter fighter) {
        fighter.player().setHealth(Math.clamp(fighter.health / HEALTH_PER_HEART, 0.1,
                fighter.maxHealth / HEALTH_PER_HEART));
    }

    /**
     * 반경 안의 적에게 피해를 주고 밀어낸다. 쏜 사람은 다치지 않고 밀리기만 한다.
     *
     * @param spared 이미 직접 맞아 폭발 피해는 받지 않는 사람. 없으면 null
     */
    public void explode(Location at, double radius, double damage, double knockback, Fighter owner,
                        Fighter spared, String cause) {
        effects.burst(at, radius);
        for (Fighter near : fighters.get()) {
            if (!near.alive || near.player().getWorld() != at.getWorld()
                    || near != owner && !near.hittableBy(owner)) {
                continue;
            }
            Vector away = near.box(0).getCenter().subtract(at.toVector());
            double distance = Math.max(0, away.length() - 0.5);
            if (distance > radius || !Effects.sees(at.clone().add(0, 0.1, 0), near.eye())) {
                continue;
            }
            double strength = 1 - 0.6 * distance / radius;
            push(near, away, knockback * strength);
            if (near != owner && near != spared) {
                hurt(near, owner, Blow.of(damage * strength, cause));
            }
        }
        explodePuppets(at, radius, damage, owner);
    }

    private void explodePuppets(Location at, double radius, double damage, Fighter owner) {
        for (Puppet puppet : field.puppets()) {
            Location eye = puppet.eye();
            if (eye.getWorld() != at.getWorld() || !puppet.hittableBy(owner)) {
                continue;
            }
            double distance = Math.max(0, puppet.box(0).getCenter().distance(at.toVector()) - 0.5);
            if (distance <= radius && Effects.sees(at.clone().add(0, 0.1, 0), eye)) {
                net.send(owner.player(), new ModMessage.Hit(HitKind.BODY));
                puppet.hit(owner, new Puppet.Hurt(damage * (1 - 0.6 * distance / radius), false, false,
                        owner.entityId()));
            }
        }
    }

    public void push(Fighter victim, Vector away, double power) {
        if (power <= 0) {
            return;
        }
        Vector flat = away.clone().setY(0);
        if (flat.lengthSquared() > 1e-6) {
            flat.normalize();
        }
        // 떠 있는 사람을 또 맞혀도 더 띄우지는 않는다. 여럿이 쏘면 하늘로 날아간다.
        double lift = victim.player().isOnGround() ? 0.18 + power * 0.22 : 0;
        victim.player().setVelocity(flat.multiply(power).setY(lift));
    }
}
