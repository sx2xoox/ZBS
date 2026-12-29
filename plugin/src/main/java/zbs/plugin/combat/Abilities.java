package zbs.plugin.combat;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuning;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.plugin.combat.Combat.Blow;
import zbs.plugin.config.GameConfig;

/** 눌러 쓰는 증강과, 매 틱 살펴야 하는 증강. */
public final class Abilities {

    /** 섬광탄에 봇이 멍하니 서 있는 시간. */
    private static final int BLIND_TICKS = 50;

    private static final Particle.DustOptions SMOKE = new Particle.DustOptions(Color.fromRGB(0xB9B8B0), 4);
    private static final double PAD_REACH = 0.95;

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final Field field;
    private final Effects effects;
    private final Combat combat;
    private final Projectiles projectiles;
    private final Effects.Net net;

    public Abilities(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, Field field,
                     Effects effects, Combat combat, Projectiles projectiles, Effects.Net net) {
        this.config = config;
        this.fighters = fighters;
        this.field = field;
        this.effects = effects;
        this.combat = combat;
        this.projectiles = projectiles;
        this.net = net;
    }

    /** 라운드마다 쓸 수 있는 횟수를 채운다. */
    public void refill(Fighter fighter) {
        for (Augment augment : fighter.augments()) {
            switch (augment) {
                case BARRICADE, JUMP_PAD, SMOKE, FLASHBANG, DECOY ->
                        fighter.charges.put(augment, (int) tuning().get(augment, "uses"));
                case MIRROR, REVIVE_FLAG -> fighter.charges.put(augment, 1);
                default -> {
                }
            }
        }
        sendKit(fighter);
    }

    public void sendKit(Fighter fighter) {
        long now = Bukkit.getCurrentTick();
        List<ModMessage.Slot> slots = new ArrayList<>();
        for (Augment augment : fighter.augments()) {
            long wait = Math.max(0, fighter.readyAt.getOrDefault(augment, 0L) - now);
            slots.add(new ModMessage.Slot(augment.id(), Math.max(-1, fighter.charges.getOrDefault(augment, -1)),
                    (int) wait * 50));
        }
        net.send(fighter.player(), new ModMessage.Kit(slots));
    }

    public void use(Fighter fighter, Augment augment) {
        if (!fighter.has(augment)) {
            return;
        }
        if (augment == Augment.DASH) {
            dash(fighter);
            return;
        }
        if (fighter.charges.getOrDefault(augment, 0) <= 0) {
            return;
        }
        boolean used = switch (augment) {
            case BARRICADE -> barricade(fighter);
            case JUMP_PAD -> jumpPad(fighter);
            case SMOKE -> smoke(fighter);
            case FLASHBANG -> flashbang(fighter);
            case DECOY -> decoy(fighter);
            default -> false;
        };
        if (used) {
            fighter.charges.merge(augment, -1, Integer::sum);
            fighter.stillSince = Bukkit.getCurrentTick();
            sendKit(fighter);
        }
    }

    /** 움직임은 모드가 바로 처리했다. 여기서는 남에게 보이는 것만 낸다. */
    private void dash(Fighter fighter) {
        long now = Bukkit.getCurrentTick();
        // 모드가 재는 쿨타임과 몇 틱 어긋날 수 있다.
        if (now + 5 < fighter.readyAt.getOrDefault(Augment.DASH, 0L)) {
            return;
        }
        fighter.readyAt.put(Augment.DASH, now + tuning().ticks(Augment.DASH, "cooldown"));
        Location at = fighter.player().getLocation();
        at.getWorld().spawnParticle(Particle.CLOUD, at.add(0, 0.3, 0), 10, 0.2, 0.2, 0.2, 0.02);
        effects.sound(at, "entity.breeze.slide", 1.1f, 1.5f);
    }

    private boolean barricade(Fighter fighter) {
        Location feet = fighter.player().getLocation();
        BlockFace ahead = fighter.player().getFacing();
        BlockFace across = ahead == BlockFace.NORTH || ahead == BlockFace.SOUTH ? BlockFace.EAST : BlockFace.SOUTH;
        Block middle = feet.getBlock().getRelative(ahead, 2);
        List<Block> cells = new ArrayList<>();
        for (int side = -1; side <= 1; side++) {
            Block base = ground(middle.getRelative(across, side));
            if (base == null) {
                continue;
            }
            for (Block cell : new Block[] {base, base.getRelative(BlockFace.UP)}) {
                if (cell.isEmpty() && free(cell)) {
                    cells.add(cell);
                }
            }
        }
        if (cells.size() < 2) {
            return false;
        }
        cells.forEach(cell -> field.change(cell, Material.IRON_BLOCK.createBlockData()));
        Location at = middle.getLocation().add(0.5, 0.5, 0.5);
        at.getWorld().spawnParticle(Particle.BLOCK, at, 30, 1, 0.8, 1, 0, Material.IRON_BLOCK.createBlockData());
        effects.sound(at, "block.anvil.place", 0.9f, 1.3f);
        return true;
    }

    /** 발 디딜 곳 바로 위의 빈칸. 한 칸 위부터 두 칸 아래까지 찾는다. */
    private static Block ground(Block from) {
        for (int dy = 1; dy >= -2; dy--) {
            Block cell = from.getRelative(0, dy, 0);
            if (cell.isEmpty() && cell.getRelative(BlockFace.DOWN).isSolid()) {
                return cell;
            }
        }
        return null;
    }

    private boolean free(Block cell) {
        BoundingBox box = BoundingBox.of(cell);
        return fighters.get().stream().noneMatch(f -> f.alive && f.player().getWorld() == cell.getWorld()
                && f.player().getBoundingBox().overlaps(box));
    }

    private boolean jumpPad(Fighter fighter) {
        Location eye = fighter.eye();
        World world = eye.getWorld();
        RayTraceResult hit = world.rayTraceBlocks(eye, eye.getDirection(), 5, FluidCollisionMode.NEVER, true);
        Vector spot = hit != null ? hit.getHitPosition() : eye.toVector().add(eye.getDirection().multiply(3));
        if (hit != null && hit.getHitBlockFace() != null) {
            spot.add(hit.getHitBlockFace().getDirection().multiply(0.2));
        }
        RayTraceResult floor = world.rayTraceBlocks(spot.toLocation(world), new Vector(0, -1, 0), 4,
                FluidCollisionMode.NEVER, true);
        if (floor == null) {
            return false;
        }
        Location at = floor.getHitPosition().toLocation(world);
        slab(at, Material.POLISHED_DEEPSLATE, 1.5f, 0.12f, 0);
        slab(at, Material.WAXED_COPPER_BLOCK, 1.1f, 0.06f, 0.12f);
        effects.sound(at, "block.piston.extend", 1, 0.8f);
        double power = tuning().get(Augment.JUMP_PAD, "power");
        field.run(age -> {
            for (Fighter near : fighters.get()) {
                Location feet = near.player().getLocation();
                if (near.alive && feet.getWorld() == world && age >= near.readyAt.getOrDefault(Augment.JUMP_PAD, 0L)
                        && Math.abs(feet.getY() - at.getY()) < 0.6
                        && Math.hypot(feet.getX() - at.getX(), feet.getZ() - at.getZ()) < PAD_REACH) {
                    near.readyAt.put(Augment.JUMP_PAD, age + 8);
                    Vector forward = feet.getDirection().setY(0);
                    if (forward.lengthSquared() > 1e-6) {
                        forward.normalize().multiply(0.35);
                    }
                    near.player().setVelocity(forward.setY(power));
                    world.spawnParticle(Particle.CLOUD, at, 10, 0.4, 0.1, 0.4, 0.05);
                    effects.sound(at, "block.piston.extend", 1.4f, 1.5f);
                }
            }
            return true;
        });
        return true;
    }

    private void slab(Location at, Material material, float width, float height, float up) {
        field.place(at.getWorld().spawn(at, BlockDisplay.class, display -> {
            display.setBlock(material.createBlockData());
            var shape = display.getTransformation();
            shape.getScale().set(width, height, width);
            shape.getTranslation().set(new Vector3f(-width / 2, up, -width / 2));
            display.setTransformation(shape);
        }));
    }

    private boolean smoke(Fighter fighter) {
        int ticks = tuning().ticks(Augment.SMOKE, "seconds");
        double radius = tuning().get(Augment.SMOKE, "radius");
        projectiles.toss(fighter, Material.FIREWORK_STAR, 22, at -> {
            effects.sound(at, "block.fire.extinguish", 1.6f, 0.8f);
            Location middle = at.clone().add(0, 1.2, 0);
            Runnable[] lift = {() -> { }};
            field.run(age -> {
                double grown = radius * Math.min(1, age / 12.0) * 0.5;
                middle.getWorld().spawnParticle(Particle.DUST, middle, 46, grown, grown * 0.6, grown, 0, SMOKE, true);
                if (age == 10) {
                    lift[0] = field.cloud(middle, radius * 0.75);
                }
                if (age >= ticks) {
                    lift[0].run();
                }
                return age < ticks;
            });
        });
        return true;
    }

    private boolean flashbang(Fighter fighter) {
        double range = tuning().get(Augment.FLASHBANG, "range");
        projectiles.toss(fighter, Material.LIGHTNING_ROD, tuning().ticks(Augment.FLASHBANG, "fuse"), at -> {
            Location light = at.clone().add(0, 0.2, 0);
            light.getWorld().spawnParticle(Particle.FLASH, light, 2, 0, 0, 0, 0, Color.WHITE);
            effects.sound(light, "entity.firework_rocket.large_blast", 3, 1.7f);
            for (Fighter near : fighters.get()) {
                Location eye = near.eye();
                if (!near.alive || eye.getWorld() != light.getWorld() || eye.distance(light) > range
                        || !Effects.sees(eye, light)) {
                    continue;
                }
                Vector path = light.toVector().subtract(eye.toVector());
                double facing = path.lengthSquared() < 0.01 ? 1 : path.normalize().dot(eye.getDirection());
                double strength = (facing > 0.35 ? 1 : 0.35) * (1 - 0.5 * eye.distance(light) / range);
                net.send(near.player(), new ModMessage.Screen(Effect.FLASH, (float) strength));
            }
            for (Puppet near : field.puppets()) {
                if (near.eye().getWorld() == light.getWorld() && near.eye().distance(light) <= range
                        && Effects.sees(near.eye(), light)) {
                    near.blindUntil = Bukkit.getCurrentTick() + BLIND_TICKS;
                }
            }
        });
        return true;
    }

    private boolean decoy(Fighter fighter) {
        Location at = fighter.player().getLocation();
        Vector step = at.getDirection().setY(0);
        if (step.lengthSquared() < 1e-6) {
            return false;
        }
        step.normalize().multiply(0.27);
        Mannequin body = field.place(at.getWorld().spawn(at, Mannequin.class, copy -> dress(copy, fighter)));
        Puppet[] self = new Puppet[1];
        self[0] = new Puppet(body, fighter.squad, true, (shooter, hurt) -> {
            effects.poof(body.getLocation());
            field.remove(self[0]);
            int millis = (int) (tuning().get(Augment.DECOY, "reveal") * 1000);
            net.send(fighter.player(), new ModMessage.Outline(List.of(hurt.from()), millis));
            fighter.player().playSound(fighter.player(), "minecraft:block.note_block.pling", 1, 1.6f);
        });
        field.add(self[0]);
        int life = tuning().ticks(Augment.DECOY, "seconds");
        field.run(age -> {
            if (!body.isValid()) {
                return false;
            }
            Location next = walk(body.getLocation(), step);
            if (next == null || age > life) {
                effects.poof(body.getLocation());
                field.remove(self[0]);
                return false;
            }
            body.teleport(next);
            return true;
        });
        return true;
    }

    private static void dress(Mannequin copy, Fighter fighter) {
        copy.setProfile(ResolvableProfile.resolvableProfile(fighter.player().getPlayerProfile()));
        copy.setDescription(null);
        copy.setGravity(false);
        copy.setCollidable(false);
        copy.setSilent(true);
        copy.getAttribute(org.bukkit.attribute.Attribute.SCALE).setBaseValue(
                fighter.player().getAttribute(org.bukkit.attribute.Attribute.SCALE).getValue());
        EntityEquipment from = fighter.player().getEquipment();
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HAND, EquipmentSlot.CHEST, EquipmentSlot.LEGS}) {
            copy.getEquipment().setItem(slot, from.getItem(slot));
        }
    }

    /** 한 걸음 앞. 한 칸 턱은 오르내리고, 막히면 null. */
    private static Location walk(Location from, Vector step) {
        Location next = from.clone().add(step);
        for (double up : new double[] {0, 0.5, 1}) {
            Location at = next.clone().add(0, up, 0);
            if (at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable()) {
                RayTraceResult floor = at.getWorld().rayTraceBlocks(at.clone().add(0, 0.05, 0), new Vector(0, -1, 0),
                        6, FluidCollisionMode.NEVER, true);
                if (floor != null) {
                    double drop = at.getY() - floor.getHitPosition().getY();
                    at.setY(at.getY() - Math.min(drop, 0.45));
                }
                return at;
            }
        }
        return null;
    }

    /** 싸우는 동안 매 틱. */
    public void tick(Fighter fighter, long now) {
        fighter.remember();
        slam(fighter, now);
        camouflage(fighter, now);
        if (fighter.has(Augment.RADAR) && now % tuning().ticks(Augment.RADAR, "every") == 0) {
            List<Integer> enemies = fighters.get().stream().filter(enemy -> enemy.hittableBy(fighter))
                    .map(Fighter::entityId).collect(Collectors.toCollection(ArrayList::new));
            field.puppets().stream().filter(p -> !p.decoy() && p.hittableBy(fighter) && p.eye().getWorld() == fighter.player().getWorld())
                    .forEach(p -> enemies.add(p.entityId()));
            if (!enemies.isEmpty()) {
                net.send(fighter.player(), new ModMessage.Outline(enemies,
                        (int) (tuning().get(Augment.RADAR, "seconds") * 1000)));
                fighter.player().playSound(fighter.player(), "minecraft:block.note_block.hat", 0.7f, 1.8f);
            }
        }
    }

    private void slam(Fighter fighter, long now) {
        if (now >= fighter.flungUntil) {
            return;
        }
        double speed = fighter.horizontalStep();
        if (fighter.flungSpeed > 0.45 && speed < fighter.flungSpeed * 0.35) {
            fighter.flungUntil = 0;
            Location at = fighter.player().getLocation().add(0, 1, 0);
            at.getWorld().spawnParticle(Particle.BLOCK, at, 20, 0.3, 0.5, 0.3, 0,
                    Material.STONE.createBlockData());
            effects.sound(at, "entity.player.big_fall", 1.6f, 0.8f);
            combat.hurt(fighter, fighter.flungBy, Blow.of(fighter.slam, "벽 충돌"));
        } else {
            fighter.flungSpeed = Math.max(speed, fighter.flungSpeed * 0.8);
        }
    }

    private void camouflage(Fighter fighter, long now) {
        if (fighter.moving) {
            fighter.stillSince = now;
        }
        hide(fighter, fighter.has(Augment.CAMOUFLAGE)
                && now - fighter.stillSince >= tuning().ticks(Augment.CAMOUFLAGE, "still"));
    }

    /** 몸은 모드가 옅게 그리고, 총과 조끼는 남에게 보내지 않는다. */
    public void hide(Fighter fighter, boolean hidden) {
        if (fighter.hidden == hidden) {
            return;
        }
        fighter.hidden = hidden;
        fighter.player().setInvisible(hidden);
        ItemStack none = ItemStack.empty();
        for (Fighter other : fighters.get()) {
            if (other == fighter || other.player().getWorld() != fighter.player().getWorld()) {
                continue;
            }
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HAND, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS}) {
                other.player().sendEquipmentChange(fighter.player(), slot,
                        hidden ? none : fighter.player().getInventory().getItem(slot));
            }
        }
        if (hidden) {
            fighter.player().playSound(fighter.player(), "minecraft:block.wool.place", 0.6f, 0.7f);
        }
    }

    private Tuning tuning() {
        return config.get().tuning();
    }
}
