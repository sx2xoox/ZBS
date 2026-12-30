package zbs.plugin.match;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EquipmentSlot;
import zbs.core.augment.Augment;
import zbs.core.augment.CardDraw;
import zbs.core.augment.Tier;
import zbs.core.augment.Tuning;
import zbs.core.match.GasZone;
import zbs.core.match.Side;
import zbs.core.match.Squad;
import zbs.plugin.arena.Arena;
import zbs.plugin.combat.Effects;
import zbs.plugin.combat.Field;
import zbs.plugin.combat.Fighter;
import zbs.plugin.combat.Marksman;
import zbs.plugin.combat.Postures;
import zbs.plugin.combat.Puppet;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.Rules;
import zbs.plugin.item.GunItems;

/** 경기에 낀 봇들. 난이도가 없으면 가만히 서 있는 표적이다. */
final class Drill {

    /** 시작하자마자 마주치지 않게 떨어뜨리는 거리. */
    private static final double FROM_PLAYER = 30;
    private static final double APART = 14;
    private static final int GAS_INTERVAL = 10;

    /** 봇이 맞았을 때. 쏜 것이 사람이면 shooter, 봇이면 rival이고 자기장이면 둘 다 null이다. */
    interface Struck {
        void accept(Fighter shooter, Foe rival, Foe victim, Puppet.Hurt hurt);
    }

    private final Field field;
    private final Effects effects;
    private final Marksman marksman;
    private final Postures postures;
    private final GunItems items;
    private final Uniforms uniforms;
    /** 표적이면 null. */
    private final Rules.Skill skill;
    private final Struck struck;
    private final List<Foe> foes = new ArrayList<>();

    Drill(Field field, Effects effects, Marksman marksman, Postures postures, GunItems items, Uniforms uniforms,
          Rules.Skill skill, Struck struck) {
        this.field = field;
        this.effects = effects;
        this.marksman = marksman;
        this.postures = postures;
        this.items = items;
        this.uniforms = uniforms;
        this.skill = skill;
        this.struck = struck;
    }

    /** @param free 개인전이면 봇마다 한 편이고 side는 쓰지 않는다 */
    void add(int count, Side side, boolean free) {
        for (int i = 0; i < count; i++) {
            String name = (skill == null ? "표적 " : "봇 ") + (foes.size() + 1);
            foes.add(new Foe(name, free ? Squad.alone(name) : Squad.team(side)));
        }
    }

    List<Foe> foes() {
        return foes;
    }

    List<Foe> team(Side side) {
        return foes.stream().filter(foe -> !foe.squad.single() && foe.squad.side() == side).toList();
    }

    /** 사람처럼 카드 석 장에서 하나를 고른다. 봇이 쓸 줄 아는 것만 나온다. */
    void pick(Foe foe, Map<Tier, Integer> odds, int count) {
        if (skill == null || !skill.augments()) {
            return;
        }
        Set<Augment> skipped = EnumSet.complementOf(EnumSet.copyOf(Bot.USABLE));
        skipped.addAll(foe.augments);
        if (foes.stream().noneMatch(other -> other != foe && other.squad.equals(foe.squad))) {
            skipped.add(Augment.AVENGER);
        }
        // 뽑을 때 이미 섞여 나온다.
        CardDraw.draw(odds, skipped, count, ThreadLocalRandom.current()).stream().findFirst()
                .ifPresent(foe.augments::add);
    }

    /** @return 봇이 아니거나 쓸 줄 모르는 증강이면 false */
    boolean toggle(Augment augment) {
        if (skill == null || !Bot.USABLE.contains(augment)) {
            return false;
        }
        for (Foe foe : foes) {
            if (!foe.augments.remove(augment)) {
                foe.augments.add(augment);
            }
            foe.guarded = foe.augments.contains(Augment.MIRROR);
            if (foe.bot != null) {
                foe.bot.retune();
            }
        }
        return true;
    }

    /** 같은 편이 쓰러져 복수에 나선다. */
    void grieve(Squad squad) {
        for (Foe mate : foes) {
            if (mate.alive() && mate.bot != null && mate.squad.equals(squad)
                    && mate.augments.contains(Augment.AVENGER)) {
                mate.bot.avenge();
            }
        }
    }

    void clear() {
        foes.forEach(this::strip);
    }

    /** 새 라운드의 몸을 세운다. */
    void stand(Foe foe, Arena arena, Location at, double health) {
        strip(foe);
        Mannequin body = field.place(at.getWorld().spawn(at, Mannequin.class, dummy -> {
            dress(dummy, foe.squad.side());
            dummy.customName(Component.text(foe.name));
            dummy.setCustomNameVisible(true);
            uniforms.join(dummy, foe.squad);
        }));
        Tuning tuning = marksman.tuning();
        if (foe.augments.contains(Augment.SMALL)) {
            health *= tuning.get(Augment.SMALL, "health");
            body.getAttribute(Attribute.SCALE).setBaseValue(tuning.get(Augment.SMALL, "scale"));
        }
        if (foe.augments.contains(Augment.GLASS_CANNON)) {
            health *= tuning.get(Augment.GLASS_CANNON, "health");
        }
        foe.maxHealth = health;
        foe.guarded = foe.augments.contains(Augment.MIRROR);
        foe.health = health;
        foe.wounds.clear();
        foe.puppet = new Puppet(body, foe.squad, false, (shooter, hurt) -> hurt(foe, shooter, hurt));
        field.add(foe.puppet);
        if (skill != null) {
            foe.bot = new Bot(foe, skill, Ground.of(arena), arena.middle(), marksman, postures,
                    (owner, damage) -> hurt(foe, owner, new Puppet.Hurt(damage, false, false, owner.entityId())));
        }
    }

    /** 몸과 엮인 것을 치운다. */
    private void strip(Foe foe) {
        foe.health = 0;
        if (foe.puppet != null) {
            uniforms.leave(foe.puppet.body());
            field.remove(foe.puppet);
        }
        if (foe.bot != null) {
            postures.leave(foe.bot);
            foe.bot = null;
        }
    }

    private static void dress(Mannequin dummy, Side side) {
        dummy.setProfile(GunItems.soldier(side));
        dummy.setDescription(null);
        dummy.setImmovable(true);
        dummy.setGravity(false);
        dummy.setCollidable(false);
        dummy.setSilent(true);
        dummy.getEquipment().setItem(EquipmentSlot.CHEST, GunItems.vest(Material.LEATHER_CHESTPLATE, side));
        dummy.getEquipment().setItem(EquipmentSlot.LEGS, GunItems.vest(Material.LEATHER_LEGGINGS, side));
    }

    /** @return 실제로 맞았으면 true. 거울 방패가 돌려보냈으면 false */
    private boolean hurt(Foe foe, Fighter shooter, Puppet.Hurt hurt) {
        if (!foe.alive()) {
            return false;
        }
        Foe rival = shooter != null ? null : foes.stream()
                .filter(other -> other.puppet != null && other.puppet.entityId() == hurt.from()).findFirst().orElse(null);
        if (hurt.bullet() && foe.guarded && foe.bot != null) {
            foe.guarded = false;
            Location eye = foe.puppet.eye();
            effects.sound(eye, "zbs:fx.mirror", 1.5f, 1);
            if (shooter != null) {
                effects.arc(eye, shooter.eye());
                marksman.reflect(foe.bot, shooter, hurt.damage());
            } else if (rival != null) {
                effects.arc(eye, rival.puppet.eye());
                hurt(rival, null, new Puppet.Hurt(hurt.damage(), false, false, foe.puppet.entityId()));
            }
            return false;
        }
        double dealt = Math.min(foe.health, hurt.damage());
        Mannequin body = foe.puppet.body();
        if (foe.health - dealt <= 0.001) {
            fall(foe, body);
        } else {
            foe.health -= dealt;
            body.playHurtAnimation(0);
            effects.sound(body.getLocation(), shooter == null && rival == null ? "zbs:fx.shock" : "zbs:fx.hurt", 0.7f, 1);
            if (foe.bot != null) {
                foe.bot.struck(shooter != null ? shooter.player().getLocation()
                        : rival != null ? rival.puppet.body().getLocation() : null);
            }
        }
        struck.accept(shooter, rival, foe, new Puppet.Hurt(dealt, hurt.head(), hurt.bullet(), hurt.from()));
        return true;
    }

    /** 누운 몸을 남기고 치운다. */
    private void fall(Foe foe, Mannequin body) {
        Location at = body.getLocation();
        at.setPitch(0);
        foe.deaths++;
        strip(foe);
        field.place(at.getWorld().spawn(at, Mannequin.class, fallen -> {
            dress(fallen, foe.squad.side());
            fallen.setPose(Pose.SLEEPING, true);
            fallen.setInvulnerable(true);
        }));
        at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 0.6, 0), 14, 0.3, 0.3, 0.3, 0.02);
        effects.sound(at, "zbs:fx.fall", 1, 1);
    }

    /** 사람과 같은 총을 준다. 봇은 날아가는 탄을 다루지 못해, 그런 총이면 다른 것을 든다. */
    void arm(GunDef gun, List<GunDef> all) {
        List<GunDef> hitscan = all.stream().filter(g -> g.spec().projectile() == null).toList();
        for (Foe foe : foes) {
            if (foe.bot != null) {
                GunDef own = gun.spec().projectile() == null ? gun
                        : hitscan.get(ThreadLocalRandom.current().nextInt(hitscan.size()));
                foe.puppet.body().getEquipment().setItem(EquipmentSlot.HAND, items.gun(own));
                foe.bot.arm(own);
                foe.gun = own.id();
            }
        }
    }

    /** @param gas 아직 좁혀 오지 않으면 null */
    void tick(long now, GasZone gas, long gasAge) {
        for (Foe foe : foes) {
            if (foe.bot != null) {
                foe.bot.tick(now, gas, gasAge);
            }
        }
        if (gas == null || now % GAS_INTERVAL != 0) {
            return;
        }
        for (Foe foe : foes) {
            if (foe.bot != null) {
                Location at = foe.puppet.body().getLocation();
                if (gas.outside(at.getX(), at.getZ(), gasAge)) {
                    foe.puppet.burn(gas.damage(gasAge) * GAS_INTERVAL / 20);
                }
            }
        }
    }

    /** 사람에게서 멀고 서로 떨어진 곳. */
    List<Location> spots(Arena arena, Location player) {
        Ground ground = Ground.of(arena);
        int count = foes.size();
        List<Location> spots = new ArrayList<>();
        int[] rooms = ground.rooms();
        // 자리가 좁으면 간격을 줄여 가며 다시 찾는다.
        for (double loose = 1; spots.size() < count && loose > 0.05; loose *= 0.7) {
            for (int i = 0; i < 80 && spots.size() < count; i++) {
                Location at = ground.spot(rooms[ThreadLocalRandom.current().nextInt(rooms.length)]);
                double from = FROM_PLAYER * loose;
                double apart = APART * loose;
                if (at.distance(player) >= from && spots.stream().allMatch(other -> other.distance(at) >= apart)) {
                    spots.add(at.setDirection(arena.middle().toVector().subtract(at.toVector()).setY(0)));
                }
            }
        }
        return spots;
    }
}
