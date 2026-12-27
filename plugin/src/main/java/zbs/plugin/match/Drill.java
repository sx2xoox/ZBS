package zbs.plugin.match;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Mannequin;
import org.bukkit.inventory.EquipmentSlot;
import zbs.core.match.Side;
import zbs.plugin.combat.Effects;
import zbs.plugin.combat.Field;
import zbs.plugin.combat.Fighter;
import zbs.plugin.combat.Puppet;
import zbs.plugin.item.GunItems;

/** 혼자 하는 경기의 상대. 맵 곳곳에 서 있는 표적이고 쏘거나 움직이지는 않는다. */
final class Drill {

    static final String NAME = "연습 표적";

    private static final int COUNT = 3;
    private static final int MAX_CELLS = 8000;
    /** 시작하자마자 보이는 곳은 피한다. */
    private static final double FROM_PLAYER = 16;
    private static final double APART = 8;

    /** 표적이 맞았을 때. */
    interface Struck {
        void accept(Fighter shooter, Puppet.Hurt hurt, boolean dead);
    }

    private final Field field;
    private final Effects effects;
    private final Set<Mannequin> standing = new HashSet<>();

    Drill(Field field, Effects effects) {
        this.field = field;
        this.effects = effects;
    }

    boolean over() {
        return standing.isEmpty();
    }

    /**
     * @param enemy  표적 쪽 시작 위치. 여기서 걸어갈 수 있는 곳에만 세운다
     * @param player 사람의 시작 위치
     */
    void stand(Side side, Location enemy, Location player, double health, Struck struck) {
        standing.clear();
        for (Location at : spots(enemy, player)) {
            at.setDirection(player.toVector().subtract(at.toVector()).setY(0));
            Mannequin body = field.place(at.getWorld().spawn(at, Mannequin.class, dummy -> {
                dummy.setProfile(ResolvableProfile.resolvableProfile().name("Target").build());
                dummy.setDescription(null);
                dummy.setImmovable(true);
                dummy.setSilent(true);
                dummy.getEquipment().setItem(EquipmentSlot.CHEST, GunItems.vest(Material.LEATHER_CHESTPLATE, side));
                dummy.getEquipment().setItem(EquipmentSlot.LEGS, GunItems.vest(Material.LEATHER_LEGGINGS, side));
            }));
            standing.add(body);
            double[] left = {health};
            Puppet[] self = new Puppet[1];
            self[0] = new Puppet(body, null, (shooter, hurt) -> {
                if (left[0] <= 0) {
                    return;
                }
                double dealt = Math.min(left[0], hurt.damage());
                left[0] -= dealt;
                boolean dead = left[0] <= 0.001;
                if (dead) {
                    left[0] = 0;
                    standing.remove(body);
                    field.remove(self[0]);
                    at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
                    effects.sound(at, "entity.player.death", 0.9f, 0.85f);
                } else {
                    body.playHurtAnimation(0);
                }
                struck.accept(shooter, new Puppet.Hurt(dealt, hurt.head()), dead);
            });
            field.add(self[0]);
        }
    }

    private static List<Location> spots(Location enemy, Location player) {
        List<Block> cells = reachable(enemy.getBlock());
        Collections.shuffle(cells);
        List<Location> spots = new ArrayList<>();
        for (Block cell : cells) {
            Location at = cell.getLocation().add(0.5, 0, 0.5);
            if (cell.getRelative(BlockFace.DOWN).getType().isOccluding()
                    && at.distance(player) >= FROM_PLAYER
                    && spots.stream().allMatch(other -> other.distance(at) >= APART)) {
                spots.add(at);
                if (spots.size() == COUNT) {
                    return spots;
                }
            }
        }
        if (spots.isEmpty()) {
            spots.add(enemy.clone());
        }
        return spots;
    }

    /** 걸어서 닿는 칸. 한 칸은 뛰어오르고 세 칸까지 뛰어내린다. */
    private static List<Block> reachable(Block start) {
        Set<Block> seen = new HashSet<>(Set.of(start));
        Deque<Block> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty() && seen.size() < MAX_CELLS) {
            Block from = queue.poll();
            for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
                for (int up = 1; up >= -3; up--) {
                    Block to = from.getRelative(face).getRelative(0, up, 0);
                    if (open(to) && !to.getRelative(BlockFace.DOWN).isPassable()) {
                        if (seen.add(to)) {
                            queue.add(to);
                        }
                        break;
                    }
                }
            }
        }
        return new ArrayList<>(seen);
    }

    private static boolean open(Block feet) {
        return feet.isPassable() && feet.getRelative(BlockFace.UP).isPassable();
    }
}
