package zbs.plugin.arena.build;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
public final class Canvas {

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final StructureRotation[] ROTATIONS = {StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
        StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90};

    private final Shared shared;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int turns;

    public Canvas(World world, int groundY) {
        this(new Shared(world, new HashMap<>(), new HashSet<>()), 0, groundY, 0, 0);
    }

    private Canvas(Shared shared, int originX, int originY, int originZ, int turns) {
        this.shared = shared;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.turns = turns;
    }

    /** @param turns 시계 방향 90도 회전 수. 0이면 정면이 남, 1 서, 2 북, 3 동. */
    public Canvas at(int x, int y, int z, int turns) {
        return new Canvas(shared, worldX(x, z), originY + y, worldZ(x, z), Math.floorMod(this.turns + turns, 4));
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

    /** 보이지 않는 조명을 격자로 띄운다. 빈 칸에만 놓인다. */
    void glow(int x0, int y, int z0, int x1, int z1, int step, int level) {
        for (int x = x0; x <= x1; x += step) {
            for (int z = z0; z <= z1; z += step) {
                add(x, y, z, "light[level=" + level + "]");
            }
        }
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

    /** 놓인 블록을 지운다. */
    void clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y0, z0, x1, y1, z1, "air");
    }

    /** 속이 빈 네모난 벽. 바닥과 천장은 없다. */
    void walls(int x0, int y0, int z0, int x1, int y1, int z1, String data) {
        fill(x0, y0, z0, x1, y1, z0, data);
        fill(x0, y0, z1, x1, y1, z1, data);
        fill(x0, y0, z0, x0, y1, z1, data);
        fill(x1, y0, z0, x1, y1, z1, data);
    }

    Location spot(double x, double y, double z, float yaw) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        return new Location(shared.world, worldX(bx, bz) + 0.5, originY + y, worldZ(bx, bz) + 0.5,
                yaw + turns * 90f, 0);
    }

    /** 물리 갱신 없이 놓은 울타리, 유리판, 담장을 이웃과 잇는다. 마지막에 한 번 부른다. */
    public void connect() {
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

    private record Shared(World world, Map<String, BlockData> cache, Set<Block> joints) {
    }
}
