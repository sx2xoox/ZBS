package zbs.plugin.world.build;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Wall;
import org.bukkit.block.sign.Side;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 블록을 놓는 붓. 모든 건물은 정면을 남쪽(+z)으로 두고 그리고, {@link #at}으로 옮기고 돌려서 놓는다.
 *
 * <p>좌표 y=0은 바닥을 딛고 선 발 높이, y=-1은 바닥 블록이다.
 */
final class Canvas {

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final StructureRotation[] ROTATIONS = {StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
        StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90};

    private final Shared shared;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int turns;

    Canvas(World world, int groundY, long seed, BiConsumer<Block, String> lootMarker) {
        this(new Shared(world, new Random(seed), lootMarker, new HashMap<>(), new HashSet<>()), 0, groundY, 0, 0);
    }

    private Canvas(Shared shared, int originX, int originY, int originZ, int turns) {
        this.shared = shared;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.turns = turns;
    }

    /** @param turns 시계 방향 90도 회전 수. 0이면 정면이 남, 1 서, 2 북, 3 동. */
    Canvas at(int x, int y, int z, int turns) {
        return new Canvas(shared, worldX(x, z), originY + y, worldZ(x, z), Math.floorMod(this.turns + turns, 4));
    }

    Random random() {
        return shared.random;
    }

    boolean chance(int percent) {
        return shared.random.nextInt(100) < percent;
    }

    int between(int min, int max) {
        return shared.random.nextInt(min, max + 1);
    }

    String any(String... options) {
        return options[shared.random.nextInt(options.length)];
    }

    Block block(int x, int y, int z) {
        return shared.world.getBlockAt(worldX(x, z), originY + y, worldZ(x, z));
    }

    boolean empty(int x, int y, int z) {
        return block(x, y, z).isEmpty();
    }

    void set(int x, int y, int z, String data) {
        Block block = block(x, y, z);
        BlockData parsed = shared.cache.computeIfAbsent(data, key -> Bukkit.createBlockData("minecraft:" + key));
        if (turns != 0) {
            parsed = parsed.clone();
            parsed.rotate(ROTATIONS[turns]);
        }
        if (parsed instanceof Leaves leaves) {
            leaves.setPersistent(true);
        }
        block.setBlockData(parsed, false);
        if (connects(parsed)) {
            shared.joints.add(block);
        }
    }

    void set(int x, int y, int z, Mix mix) {
        set(x, y, z, mix.at(blend(worldX(x, z), originY + y, worldZ(x, z))));
    }

    /** 비어 있을 때만 놓는다. */
    void add(int x, int y, int z, String data) {
        if (empty(x, y, z)) {
            set(x, y, z, data);
        }
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, String data) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(x, y, z, data);
                }
            }
        }
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, Mix mix) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(x, y, z, mix);
                }
            }
        }
    }

    void loot(int x, int y, int z, String facing) {
        set(x, y, z, "barrel[facing=" + facing + "]");
        shared.lootMarker.accept(block(x, y, z), "zone");
    }

    void door(int x, int y, int z, String type, boolean open) {
        String state = "[facing=north,open=" + open + ",half=";
        set(x, y, z, type + state + "lower]");
        set(x, y + 1, z, type + state + "upper]");
    }

    void sign(int x, int y, int z, String wood, DyeColor color, String... lines) {
        set(x, y, z, wood + "_wall_sign[facing=south]");
        Sign sign = (Sign) block(x, y, z).getState();
        for (int i = 0; i < lines.length; i++) {
            sign.getSide(Side.FRONT).line(i, Component.text(lines[i]));
        }
        sign.getSide(Side.FRONT).setColor(color);
        sign.setWaxed(true);
        sign.update(true, false);
    }

    /** 벽면에 붙는 큰 글자. z는 벽 앞쪽 거리. */
    void text(double x, double y, double z, float scale, int color, String line) {
        double dx = x - 0.5;
        double dz = z - 0.5;
        double wx = originX + 0.5 + switch (turns) {
            case 0 -> dx;
            case 1 -> -dz;
            case 2 -> -dx;
            default -> dz;
        };
        double wz = originZ + 0.5 + switch (turns) {
            case 0 -> dz;
            case 1 -> dx;
            case 2 -> -dz;
            default -> -dx;
        };
        Location spot = new Location(shared.world, wx, originY + y, wz, turns * 90f, 0);
        shared.world.spawn(spot, TextDisplay.class, display -> {
            display.text(Component.text(line, TextColor.color(color)));
            display.setBackgroundColor(Color.fromARGB(0));
            display.setLineWidth(1000);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
            display.setPersistent(true);
        });
    }

    /** 바닥에 잔해를 흩뿌린다. 바닥이 없거나 이미 무언가 있는 칸은 건너뛴다. */
    void rubble(int x0, int z0, int x1, int z1, int y, int pieces) {
        for (int i = 0; i < pieces; i++) {
            int x = between(x0, x1);
            int z = between(z0, z1);
            if (empty(x, y, z) && block(x, y - 1, z).getType().isOccluding()) {
                set(x, y, z, Mix.RUBBLE.at(random().nextDouble()));
            }
        }
    }

    /** 물리 갱신 없이 놓은 울타리, 유리판, 담장을 이웃과 잇는다. 마지막에 한 번 부른다. */
    void connect() {
        for (Block block : shared.joints) {
            BlockData data = block.getBlockData();
            if (data instanceof Wall wall) {
                int joined = 0;
                for (BlockFace face : SIDES) {
                    boolean join = joins(block, face);
                    joined += join ? 1 : 0;
                    wall.setHeight(face, join ? Wall.Height.LOW : Wall.Height.NONE);
                }
                boolean straight = joined == 2 && wall.getHeight(BlockFace.NORTH) == wall.getHeight(BlockFace.SOUTH);
                wall.setUp(!straight || !block.getRelative(BlockFace.UP).isEmpty());
                block.setBlockData(wall, false);
            } else if (connects(data)) {
                MultipleFacing pane = (MultipleFacing) data;
                for (BlockFace face : SIDES) {
                    pane.setFace(face, joins(block, face));
                }
                block.setBlockData(pane, false);
            }
        }
    }

    private static boolean joins(Block block, BlockFace face) {
        BlockData other = block.getRelative(face).getBlockData();
        return connects(other) || !(other instanceof Leaves)
                && other.isFaceSturdy(face.getOppositeFace(), BlockSupport.FULL);
    }

    private static boolean connects(BlockData data) {
        return data instanceof Wall
                || data instanceof MultipleFacing faces && faces.getAllowedFaces().size() == SIDES.length
                && !faces.getAllowedFaces().contains(BlockFace.UP);
    }

    private int worldX(int x, int z) {
        return originX + switch (turns) {
            case 0 -> x;
            case 1 -> -z;
            case 2 -> -x;
            default -> z;
        };
    }

    private int worldZ(int x, int z) {
        return originZ + switch (turns) {
            case 0 -> z;
            case 1 -> x;
            case 2 -> -z;
            default -> -x;
        };
    }

    /** 얼룩이 뭉쳐 보이도록 완만한 잡음에 낱칸 난수를 섞는다. */
    private double blend(int x, int y, int z) {
        double patch = 0;
        double fx = Math.floorMod(x, 3) / 3.0;
        double fy = Math.floorMod(y, 3) / 3.0;
        double fz = Math.floorMod(z, 3) / 3.0;
        for (int corner = 0; corner < 8; corner++) {
            int dx = corner & 1;
            int dy = corner >> 1 & 1;
            int dz = corner >> 2;
            patch += (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz)
                    * hash(Math.floorDiv(x, 3) + dx, Math.floorDiv(y, 3) + dy, Math.floorDiv(z, 3) + dz);
        }
        double value = patch * 0.62 + shared.random.nextDouble() * 0.38;
        return Math.clamp((value - 0.5) * 1.75 + 0.5, 0, 0.9999);
    }

    private static double hash(int x, int y, int z) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L;
        h = (h ^ h >>> 13) * 0x5bd1e995L;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65536.0;
    }

    private record Shared(World world, Random random, BiConsumer<Block, String> lootMarker,
                          Map<String, BlockData> cache, Set<Block> joints) {
    }
}
