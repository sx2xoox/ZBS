package zbs.plugin.combat;

import java.util.Collection;
import java.util.function.Supplier;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.SoundCue;
import zbs.plugin.item.GunItems;

/** 사격과 증강에 딸린 입자와 소리. 쏜 사람 자신의 총성과 불꽃은 모드가 바로 낸다. */
public final class Effects {

    private static final Particle.DustOptions TRACER = new Particle.DustOptions(Color.fromRGB(0xF0DFA6), 0.4f);
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0x6A1713), 0.9f);
    private static final Particle.DustOptions ARC = new Particle.DustOptions(Color.fromRGB(0xDCE8F2), 0.7f);
    private static final Particle.DustTransition FLASH = new Particle.DustTransition(Color.fromRGB(0xFFE7A6),
            Color.fromRGB(0xD97A2B), 0.7f);
    /** 탄흔의 지름(블록). */
    private static final float HOLE_SIZE = 0.15f;
    private static final double TRACER_GAP = 2.0;
    private static final int TRACER_POINTS = 30;

    private final Supplier<Collection<Fighter>> audience;
    private final Field field;
    private final Net net;

    /** 모드에 알릴 것. */
    public interface Net {
        void send(Player player, ModMessage message);
    }

    public Effects(Supplier<Collection<Fighter>> audience, Field field, Net net) {
        this.audience = audience;
        this.field = field;
        this.net = net;
    }

    void fire(Fighter shooter, GunDef gun, WeaponSpec spec) {
        fire(shooter, shooter.player().getEyeLocation(), shooter.aiming, gun, spec);
    }

    /** @param shooter 봇이면 null */
    void fire(Fighter shooter, Location eye, boolean aiming, GunDef gun, WeaponSpec spec) {
        World world = eye.getWorld();
        Location muzzle = muzzle(eye, aiming, 1.3);
        for (Fighter other : audience.get()) {
            if (other != shooter && other.player().getWorld() == world) {
                for (SoundCue cue : gun.fire()) {
                    cue.play(other.player(), eye, SoundCategory.PLAYERS);
                }
                // 자세를 그리는 모드는 화염도 총구에 직접 그린다.
                if (!spec.quiet() && !other.watchesPostures) {
                    other.player().spawnParticle(Particle.DUST_COLOR_TRANSITION, muzzle, 6, 0.06, 0.06, 0.06, 0, FLASH);
                }
            }
        }
        if (gun.casing() != null) {
            Location port = muzzle(eye, aiming, 0.8);
            Vector right = eye.getDirection().crossProduct(new Vector(0, 1, 0)).multiply(0.14);
            // 쏜 사람과 자세를 그리는 모드는 탄피가 총에서 직접 튀어나오게 그린다.
            for (Fighter other : audience.get()) {
                if (other != shooter && !other.watchesPostures && other.player().getWorld() == world) {
                    other.player().spawnParticle(Particle.ITEM, port, 0, right.getX(), 0.12, right.getZ(), 1,
                            ItemStack.of(gun.casing()));
                }
            }
        }
        if (spec.smoke()) {
            Location cloud = muzzle(eye, aiming, 2.6);
            world.spawnParticle(Particle.CLOUD, cloud, 30, 0.4, 0.22, 0.4, 0.015, null, true);
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, cloud, 7, 0.35, 0.15, 0.35, 0.012, null, true);
        }
        if (spec.confetti()) {
            Location burst = muzzle(eye, aiming, 1.8);
            for (Material paper : new Material[] {Material.ORANGE_CONCRETE, Material.WHITE_CONCRETE,
                Material.YELLOW_CONCRETE, Material.LIGHT_BLUE_CONCRETE}) {
                world.spawnParticle(Particle.BLOCK, burst, 14, 0.4, 0.3, 0.4, 0.2, paper.createBlockData());
            }
        }
    }

    public void sound(Location at, String sound, float volume, float pitch) {
        at.getWorld().playSound(at, sound, SoundCategory.PLAYERS, volume, pitch);
    }

    void tracer(Vector from, Vector to, World world, boolean first, Location eye, boolean aiming) {
        Vector start = first ? muzzle(eye, aiming, 1.6).toVector() : from;
        Vector path = to.clone().subtract(start);
        double length = path.length();
        if (length < TRACER_GAP || first && path.dot(eye.getDirection()) < 0) {
            return;
        }
        double gap = Math.max(TRACER_GAP, length / TRACER_POINTS);
        Vector step = path.multiply(gap / length);
        Location at = start.toLocation(world);
        for (double travelled = 0; travelled < length; travelled += gap) {
            world.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, TRACER, true);
            at.add(step);
        }
    }

    /** 바로 눈앞의 입자는 화면을 다 가리므로 그 사람에게는 보내지 않는다. */
    private static boolean away(Fighter viewer, Location at) {
        return viewer.player().getWorld() == at.getWorld()
                && viewer.player().getEyeLocation().distanceSquared(at) > 2.5;
    }

    void frost(Location at) {
        for (Fighter other : audience.get()) {
            if (away(other, at)) {
                other.player().spawnParticle(Particle.SNOWFLAKE, at, 10, 0.3, 0.6, 0.3, 0);
            }
        }
    }

    /** 맞은 사람에게는 자기 피가 눈앞을 가리므로 보내지 않는다. */
    void flesh(Location at, boolean head, Target victim) {
        for (Fighter other : audience.get()) {
            if (other == victim || other.player().getWorld() != at.getWorld()) {
                continue;
            }
            other.player().spawnParticle(Particle.DUST, at, head ? 12 : 6, 0.08, 0.08, 0.08, 0, BLOOD);
            if (head) {
                other.player().spawnParticle(Particle.CRIT, at, 8, 0.1, 0.1, 0.1, 0.25);
            }
        }
    }

    /** 벽에 맞은 자리에 파편과 탄흔을 남긴다. */
    void impact(Block block, BlockFace face, Vector at, int holeLimit) {
        World world = block.getWorld();
        Location spot = at.toLocation(world);
        Vector out = face == null ? new Vector() : face.getDirection();
        spot.add(out.clone().multiply(0.04));
        world.spawnParticle(Particle.BLOCK, spot, 5, 0.04, 0.04, 0.04, 0, block.getBlockData());
        world.playSound(spot, block.getBlockSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.7f,
                1.2f + (float) Math.random() * 0.3f);
        if (holeLimit <= 0 || face == null || !block.getType().isOccluding()) {
            return;
        }
        Location hole = at.toLocation(world).add(out.clone().multiply(0.012));
        field.hole(world.spawn(hole, ItemDisplay.class, display -> {
            display.setItemStack(GunItems.model(Material.IRON_NUGGET, "bullet_hole"));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setViewRange(0.5f);
            Vector3f axis = new Vector3f(0, 0, 1);
            Vector3f normal = new Vector3f((float) out.getX(), (float) out.getY(), (float) out.getZ());
            display.setTransformation(new Transformation(new Vector3f(), new org.joml.Quaternionf()
                    .rotationTo(axis, normal), new Vector3f(HOLE_SIZE), new org.joml.Quaternionf(new AxisAngle4f(
                            (float) (Math.random() * Math.PI * 2), 0, 0, 1))));
        }), holeLimit);
    }

    void burst(Location at, double radius) {
        World world = at.getWorld();
        world.spawnParticle(radius > 3.5 ? Particle.EXPLOSION_EMITTER : Particle.EXPLOSION, at, 1);
        world.spawnParticle(Particle.SMOKE, at, 24, radius * 0.25, radius * 0.2, radius * 0.25, 0.05);
        sound(at, "zbs:part.explosion", 2.2f, 1.1f);
        for (Fighter near : audience.get()) {
            double distance = near.player().getWorld() == world ? near.player().getLocation().distance(at) : 99;
            if (distance < 12) {
                net.send(near.player(), new ModMessage.Screen(Effect.SHAKE, (float) (1 - distance / 12)));
            }
        }
    }

    public void arc(Location from, Location to) {
        Vector path = to.toVector().subtract(from.toVector());
        int points = (int) (path.length() * 5) + 2;
        for (int i = 0; i <= points; i++) {
            Location at = from.clone().add(path.clone().multiply(i / (double) points))
                    .add(jitter(), jitter(), jitter());
            for (Fighter other : audience.get()) {
                if (away(other, at)) {
                    other.player().spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, ARC, true);
                }
            }
        }
        from.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, to, 14, 0.25, 0.4, 0.25, 0.1);
        sound(to, "zbs:fx.arc", 1, 1);
    }

    private static double jitter() {
        return (Math.random() - 0.5) * 0.28;
    }

    public void poof(Location at) {
        at.getWorld().spawnParticle(Particle.POOF, at.clone().add(0, 1, 0), 24, 0.25, 0.5, 0.25, 0.04);
        sound(at, "zbs:part.pop", 1.6f, 1);
    }

    /** 서로 가리는 벽이 없는지. */
    static boolean sees(Location from, Location to) {
        Vector path = to.toVector().subtract(from.toVector());
        double length = path.length();
        return length < 0.01 || from.getWorld().rayTraceBlocks(from, path, length, FluidCollisionMode.NEVER, true)
                == null;
    }

    static void smooth(Display display) {
        display.setTeleportDuration(1);
        display.setInterpolationDuration(1);
    }

    private static Location muzzle(Location eye, boolean aiming, double forward) {
        double yaw = Math.toRadians(eye.getYaw());
        double side = aiming ? 0.04 : 0.26;
        return eye.clone().add(eye.getDirection().multiply(forward))
                .add(-Math.cos(yaw) * side, aiming ? -0.10 : -0.20, -Math.sin(yaw) * side);
    }
}
