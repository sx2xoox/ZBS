package zbs.plugin.weapon;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.SoundCue;

/** 사격에 딸린 파티클과 소리. */
final class ShotEffects {

    private static final Particle.DustOptions TRACER = new Particle.DustOptions(Color.fromRGB(0xE8D9A8), 0.35f);
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0x5A1512), 0.9f);
    private static final Particle.DustTransition FLASH = new Particle.DustTransition(Color.fromRGB(0xFFE7A6),
            Color.fromRGB(0xC76D2A), 0.45f);
    private static final double TRACER_GAP = 2.5;
    private static final int TRACER_MAX_POINTS = 28;

    private static final SoundCue HEAD = new SoundCue("minecraft:block.honey_block.break", 0.9f, 1.25f, 0.08f);
    private static final SoundCue BODY = new SoundCue("minecraft:entity.player.attack.weak", 0.5f, 0.75f, 0.10f);
    private static final SoundCue DRY = new SoundCue("minecraft:block.tripwire.click_on", 0.6f, 1.5f, 0.05f);

    void muzzle(Player shooter, GunDef gun, boolean aiming) {
        // 눈에 너무 가까우면 입자 하나가 화면을 덮는다. 불꽃 입자는 허공에 오래 남아 쓰지 않는다.
        Location muzzle = muzzleOf(shooter.getEyeLocation(), aiming, 2.0);
        muzzle.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, muzzle, 5, 0.05, 0.05, 0.05, 0, FLASH);
        muzzle.getWorld().spawnParticle(Particle.SMOKE, muzzle, 1, 0.02, 0.02, 0.02, 0.005);
        Location port = muzzleOf(shooter.getEyeLocation(), aiming, 1.7);
        port.getWorld().spawnParticle(Particle.ITEM, port, 1, 0, 0, 0, 0.03, ItemStack.of(gun.casing()));
        gun.fireSounds().forEach(cue -> cue.play(shooter.getEyeLocation(), SoundCategory.PLAYERS));
    }

    void dryFire(Player shooter) {
        DRY.play(shooter.getEyeLocation(), SoundCategory.PLAYERS);
    }

    void tracer(Location eye, Vector end, boolean aiming) {
        Location from = muzzleOf(eye, aiming, 2.4);
        Vector path = end.clone().subtract(from.toVector());
        double length = path.length();
        if (length < TRACER_GAP) {
            return;
        }
        double gap = Math.max(TRACER_GAP, length / TRACER_MAX_POINTS);
        Vector step = path.multiply(gap / length);
        for (double travelled = 0; travelled < length; travelled += gap) {
            from.getWorld().spawnParticle(Particle.DUST, from, 1, 0, 0, 0, 0, TRACER, true);
            from.add(step);
        }
    }

    void flesh(Location at, boolean head) {
        at.getWorld().spawnParticle(Particle.DUST, at, head ? 10 : 5, 0.08, 0.08, 0.08, 0, BLOOD);
        if (head) {
            at.getWorld().spawnParticle(Particle.BLOCK, at, 6, 0.08, 0.05, 0.08, 0,
                    Material.NETHER_WART_BLOCK.createBlockData());
        }
        (head ? HEAD : BODY).play(at, SoundCategory.PLAYERS);
    }

    void impact(Block block, BlockFace face, Vector at) {
        Location spot = at.toLocation(block.getWorld());
        if (face != null) {
            spot.add(face.getDirection().multiply(0.05));
        }
        spot.getWorld().spawnParticle(Particle.BLOCK, spot, 6, 0.04, 0.04, 0.04, 0, block.getBlockData());
        spot.getWorld().playSound(spot, block.getBlockSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.6f,
                1.2f + (float) Math.random() * 0.3f);
    }

    /** 쏜 사람에게만 들리는 명중 확인음. */
    void confirm(Player shooter, boolean head) {
        shooter.playSound(shooter, "minecraft:block.bone_block.hit", SoundCategory.PLAYERS, head ? 0.7f : 0.3f,
                head ? 1.7f : 1.1f);
    }

    private static Location muzzleOf(Location eye, boolean aiming, double forward) {
        Vector look = eye.getDirection();
        double yaw = Math.toRadians(eye.getYaw());
        double side = aiming ? 0.05 : 0.28;
        return eye.clone().add(look.multiply(forward))
                .add(-Math.cos(yaw) * side, aiming ? -0.10 : -0.20, -Math.sin(yaw) * side);
    }
}
