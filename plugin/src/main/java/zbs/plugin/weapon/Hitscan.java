package zbs.plugin.weapon;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToDoubleFunction;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import zbs.core.weapon.Ballistics;
import zbs.plugin.config.GunDef;

/** 광선 판정으로 한 번의 발사를 처리한다. */
final class Hitscan {

    private final ShotEffects effects;
    private final ToDoubleFunction<Entity> headFraction;
    private boolean applying;

    /** @param headFraction 개체의 키에서 머리로 치는 비율 */
    Hitscan(ShotEffects effects, ToDoubleFunction<Entity> headFraction) {
        this.effects = effects;
        this.headFraction = headFraction;
    }

    /** 총 피해를 주는 중인지. 같은 이벤트를 듣는 근접 공격 처리와 구분할 때 쓴다. */
    boolean applying() {
        return applying;
    }

    void fire(Player shooter, GunDef gun, boolean aiming, boolean moving) {
        Location eye = shooter.getEyeLocation();
        Vector look = eye.getDirection();
        double spread = Ballistics.spreadDegrees(gun.spec(), aiming, moving);
        Map<LivingEntity, Wound> wounds = new HashMap<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < gun.spec().pellets(); i++) {
            double[] d = Ballistics.deviate(look.getX(), look.getY(), look.getZ(), spread, random.nextDouble(),
                    random.nextDouble());
            Vector direction = new Vector(d[0], d[1], d[2]);
            RayTraceResult hit = eye.getWorld().rayTrace(eye, direction, gun.spec().range(),
                    FluidCollisionMode.NEVER, true, 0.0, entity -> canHit(shooter, entity));
            Vector end = hit != null ? hit.getHitPosition()
                    : eye.toVector().add(direction.clone().multiply(gun.spec().range()));
            effects.tracer(eye, end, aiming);
            if (hit == null) {
                continue;
            }
            if (hit.getHitEntity() instanceof LivingEntity victim) {
                boolean head = Ballistics.isHeadshot(end.getY(), victim.getLocation().getY(), victim.getHeight(),
                        headFraction.applyAsDouble(victim));
                double damage = Ballistics.damage(gun.spec(), end.distance(eye.toVector()), head);
                wounds.computeIfAbsent(victim, v -> new Wound()).add(damage, head);
                effects.flesh(end.toLocation(eye.getWorld()), head);
            } else if (hit.getHitBlock() != null) {
                effects.impact(hit.getHitBlock(), hit.getHitBlockFace(), end);
            }
        }
        wounds.forEach((victim, wound) -> hurt(shooter, victim, wound));
    }

    private void hurt(Player shooter, LivingEntity victim, Wound wound) {
        // 바닐라 피격 무적 시간이 남아 있으면 연사가 대부분 무시된다.
        victim.setNoDamageTicks(0);
        applying = true;
        try {
            victim.damage(wound.damage, DamageSource.builder(DamageType.PLAYER_ATTACK)
                    .withCausingEntity(shooter).withDirectEntity(shooter).build());
        } finally {
            applying = false;
        }
        victim.setNoDamageTicks(0);
        effects.confirm(shooter, wound.head);
    }

    private static boolean canHit(Player shooter, Entity entity) {
        if (entity == shooter || !(entity instanceof LivingEntity living) || living.isDead()
                || entity instanceof Mannequin) {
            return false;
        }
        return !(entity instanceof Player player) || player.getGameMode() == GameMode.SURVIVAL
                || player.getGameMode() == GameMode.ADVENTURE;
    }

    private static final class Wound {
        private double damage;
        private boolean head;

        void add(double amount, boolean headshot) {
            damage += amount;
            head |= headshot;
        }
    }
}
