package zbs.plugin.match;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EquipmentSlot;
import zbs.core.match.GasZone;
import zbs.core.match.Side;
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

/** 혼자 하는 경기의 상대. 난이도를 고르면 싸우는 봇이고, 아니면 가만히 서 있는 표적이다. */
final class Drill {

    /** 시작하자마자 마주치지 않게 떨어뜨리는 거리. */
    private static final double FROM_PLAYER = 30;
    private static final double APART = 14;
    private static final int GAS_INTERVAL = 10;

    /** 상대가 맞았을 때. 자기장에 다쳤으면 shooter가 null이다. */
    interface Struck {
        void accept(Fighter shooter, String name, Puppet.Hurt hurt, boolean dead);
    }

    private final Field field;
    private final Effects effects;
    private final Marksman marksman;
    private final Postures postures;
    private final GunItems items;
    private final int count;
    /** 표적이면 null. */
    private final Rules.Skill skill;
    private final Struck struck;
    /** 살아 있는 상대. */
    private final Map<String, Puppet> standing = new LinkedHashMap<>();
    private final Map<String, Bot> bots = new LinkedHashMap<>();
    private final List<String> names = new ArrayList<>();

    Drill(Field field, Effects effects, Marksman marksman, Postures postures, GunItems items, int count,
          Rules.Skill skill, Struck struck) {
        this.field = field;
        this.effects = effects;
        this.marksman = marksman;
        this.postures = postures;
        this.items = items;
        this.count = count;
        this.skill = skill;
        this.struck = struck;
    }

    boolean over() {
        return standing.isEmpty();
    }

    /** 이번 라운드의 상대 모두. */
    List<String> names() {
        return List.copyOf(names);
    }

    boolean alive(String name) {
        return standing.containsKey(name);
    }

    /** 살아 있지 않으면 0. */
    int entityId(String name) {
        Puppet puppet = standing.get(name);
        return puppet == null ? 0 : puppet.entityId();
    }

    /** @param player 사람의 시작 위치 */
    void stand(Side side, Arena arena, Location player, double health) {
        clear();
        names.clear();
        Ground ground = Ground.of(arena);
        for (Location at : spots(ground, player)) {
            String name = (skill == null ? "표적 " : "봇 ") + (names.size() + 1);
            names.add(name);
            at.setDirection(arena.middle().toVector().subtract(at.toVector()).setY(0));
            Mannequin body = field.place(at.getWorld().spawn(at, Mannequin.class, dummy -> dress(dummy, side)));
            double[] left = {health};
            Puppet puppet = new Puppet(body, null, (shooter, hurt) -> hurt(name, body, left, shooter, hurt));
            field.add(puppet);
            standing.put(name, puppet);
            if (skill != null) {
                Bot bot = new Bot(name, side, skill, ground, arena.middle(), marksman, postures, puppet, health,
                        (owner, damage) -> hurt(name, body, left, owner,
                                new Puppet.Hurt(damage, false, owner.entityId())));
                bots.put(name, bot);
            }
        }
    }

    private static void dress(Mannequin dummy, Side side) {
        dummy.setProfile(ResolvableProfile.resolvableProfile().name("Target").build());
        dummy.setDescription(null);
        dummy.setImmovable(true);
        dummy.setGravity(false);
        dummy.setCollidable(false);
        dummy.setSilent(true);
        dummy.getEquipment().setItem(EquipmentSlot.CHEST, GunItems.vest(Material.LEATHER_CHESTPLATE, side));
        dummy.getEquipment().setItem(EquipmentSlot.LEGS, GunItems.vest(Material.LEATHER_LEGGINGS, side));
    }

    private void hurt(String name, Mannequin body, double[] left, Fighter shooter, Puppet.Hurt hurt) {
        if (left[0] <= 0) {
            return;
        }
        double dealt = Math.min(left[0], hurt.damage());
        left[0] -= dealt;
        boolean dead = left[0] <= 0.001;
        Bot bot = bots.get(name);
        if (dead) {
            left[0] = 0;
            fall(name, body);
        } else {
            body.playHurtAnimation(0);
            effects.sound(body.getLocation(), "entity.player.hurt", 0.5f, 0.95f);
            if (bot != null) {
                bot.health = left[0];
                bot.struck(shooter);
            }
        }
        struck.accept(shooter, name, new Puppet.Hurt(dealt, hurt.head(), hurt.from()), dead);
    }

    /** 누운 몸을 남기고 치운다. */
    private void fall(String name, Mannequin body) {
        Location at = body.getLocation();
        at.setPitch(0);
        field.remove(standing.remove(name));
        Bot bot = bots.remove(name);
        if (bot != null) {
            postures.leave(bot);
        }
        field.place(at.getWorld().spawn(at, Mannequin.class, fallen -> {
            dress(fallen, Side.RUST);
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS}) {
                fallen.getEquipment().setItem(slot, body.getEquipment().getItem(slot));
            }
            fallen.setPose(Pose.SLEEPING, true);
            fallen.setInvulnerable(true);
        }));
        at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 0.6, 0), 14, 0.3, 0.3, 0.3, 0.02);
        effects.sound(at, "entity.player.death", 0.9f, 0.85f);
    }

    /** 사람과 같은 총을 준다. 봇은 날아가는 탄을 다루지 못해, 그런 총이면 다른 것을 든다. */
    void arm(GunDef gun, List<GunDef> all) {
        List<GunDef> hitscan = all.stream().filter(g -> g.spec().projectile() == null).toList();
        bots.forEach((name, bot) -> {
            GunDef own = gun.spec().projectile() == null ? gun
                    : hitscan.get(ThreadLocalRandom.current().nextInt(hitscan.size()));
            standing.get(name).body().getEquipment().setItem(EquipmentSlot.HAND, items.gun(own));
            bot.arm(own);
        });
    }

    /** @param gas 아직 좁혀 오지 않으면 null */
    void tick(long now, GasZone gas, long gasAge) {
        for (Bot bot : List.copyOf(bots.values())) {
            bot.tick(now, gas, gasAge);
        }
        if (gas == null || now % GAS_INTERVAL != 0) {
            return;
        }
        for (Puppet puppet : List.copyOf(standing.values())) {
            Location at = puppet.body().getLocation();
            if (skill != null && gas.outside(at.getX(), at.getZ(), gasAge)) {
                puppet.burn(gas.damage(gasAge) * GAS_INTERVAL / 20);
            }
        }
    }

    void clear() {
        bots.values().forEach(postures::leave);
        bots.clear();
        standing.clear();
    }

    /** 사람에게서 멀고 서로 떨어진 곳. */
    private List<Location> spots(Ground ground, Location player) {
        List<Location> spots = new ArrayList<>();
        int[] rooms = ground.rooms();
        // 자리가 좁으면 간격을 줄여 가며 다시 찾는다.
        for (double loose = 1; spots.size() < count && loose > 0.05; loose *= 0.7) {
            for (int i = 0; i < 80 && spots.size() < count; i++) {
                Location at = ground.spot(rooms[ThreadLocalRandom.current().nextInt(rooms.length)]);
                double from = FROM_PLAYER * loose;
                double apart = APART * loose;
                if (at.distance(player) >= from && spots.stream().allMatch(other -> other.distance(at) >= apart)) {
                    spots.add(at);
                }
            }
        }
        return spots;
    }
}
