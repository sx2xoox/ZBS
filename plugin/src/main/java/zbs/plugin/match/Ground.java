package zbs.plugin.match;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.stream.IntStream;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.util.BoundingBox;
import zbs.plugin.arena.Arena;

/** 맵에서 걸어 다닐 수 있는 바닥. 한 번 훑어 두고 시작 위치와 봇의 길에 쓴다. */
final class Ground {

    private static final BlockFace[] WAYS = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    /** 뛰어서 오를 수 있는 높이. 울타리는 넘지 못한다. */
    private static final double JUMP = 1.2;
    /** 딛고 설 만한 너비. 창살 위는 걷지 않는다. */
    private static final double WIDE = 0.5;
    private static final int DROP = 4;
    private static final double DIAGONAL = Math.sqrt(2);
    private static final Map<String, Ground> KNOWN = new HashMap<>();

    private final List<Block> cells = new ArrayList<>();
    private final Map<Block, Integer> index = new LinkedHashMap<>();
    private final List<Double> heights = new ArrayList<>();
    private final int[][] links;
    private final int[][] corners;
    private final int[][] drops;
    private final int[] rooms;

    static Ground of(Arena arena) {
        return KNOWN.computeIfAbsent(arena.id(), id -> new Ground(arena));
    }

    /** 한 칸씩만 오르내려, 들어가면 나올 수 없는 구덩이는 들어가지 않는다. */
    private Ground(Arena arena) {
        Block origin = arena.north().getFirst().getBlock();
        add(origin, floor(origin));
        List<int[]> near = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            near.add(around(i));
        }
        links = near.toArray(int[][]::new);
        corners = IntStream.range(0, cells.size()).mapToObj(this::cut).toArray(int[][]::new);
        drops = IntStream.range(0, cells.size()).mapToObj(this::down).toArray(int[][]::new);
        // 지붕처럼 시작 위치보다 높은 곳은 서 있기 좋은 곳에서 뺀다.
        int top = Math.max(origin.getY(), arena.south().getFirst().getBlockY()) + 1;
        rooms = IntStream.range(0, cells.size()).filter(i -> roomy(cells.get(i), top)).toArray();
    }

    private void add(Block cell, double height) {
        index.put(cell, cells.size());
        cells.add(cell);
        heights.add(height);
    }

    private int[] around(int from) {
        Block cell = cells.get(from);
        List<Integer> near = new ArrayList<>();
        for (BlockFace way : WAYS) {
            for (int up = 1; up >= -1; up--) {
                Block to = cell.getRelative(way).getRelative(0, up, 0);
                Integer known = index.get(to);
                double height = known != null ? heights.get(known) : floor(to);
                if (Double.isNaN(height) || Math.abs(height - heights.get(from)) > JUMP
                        || up > 0 && !cell.getRelative(0, 2, 0).isPassable()
                        || up < 0 && !to.getRelative(0, 2, 0).isPassable()) {
                    continue;
                }
                if (known == null) {
                    add(to, height);
                }
                near.add(index.get(to));
                break;
            }
        }
        return near.stream().mapToInt(n -> n).toArray();
    }

    /** 양옆이 모두 트인 모서리는 비스듬히 지나간다. */
    private int[] cut(int from) {
        Block cell = cells.get(from);
        List<Integer> near = new ArrayList<>();
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                Integer to = index.get(cell.getRelative(x, 0, z));
                if (to != null && index.containsKey(cell.getRelative(x, 0, 0))
                        && index.containsKey(cell.getRelative(0, 0, z))) {
                    near.add(to);
                }
            }
        }
        return near.stream().mapToInt(n -> n).toArray();
    }

    /** 턱 아래로 뛰어내릴 수 있는 칸. 모두 걸어서 다시 나올 수 있는 곳이다. */
    private int[] down(int from) {
        Block cell = cells.get(from);
        List<Integer> below = new ArrayList<>();
        for (BlockFace way : WAYS) {
            Block edge = cell.getRelative(way);
            if (!edge.getRelative(BlockFace.UP).isPassable()) {
                continue;
            }
            for (int deep = 0; deep <= DROP && edge.getRelative(0, -deep, 0).isPassable(); deep++) {
                Integer to = index.get(edge.getRelative(0, -deep, 0));
                if (to != null) {
                    if (deep > 1) {
                        below.add(to);
                    }
                    break;
                }
            }
        }
        return below.stream().mapToInt(n -> n).toArray();
    }

    private boolean roomy(Block cell, int top) {
        if (cell.getY() > top || cell.isLiquid() || !cell.getRelative(BlockFace.DOWN).getType().isOccluding()) {
            return false;
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!index.containsKey(cell.getRelative(x, 0, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 이 칸에 섰을 때 발의 높이. 설 수 없으면 NaN. */
    private static double floor(Block feet) {
        if (!feet.isPassable() || !feet.getRelative(BlockFace.UP).isPassable()) {
            return Double.NaN;
        }
        Block below = feet.getRelative(BlockFace.DOWN);
        if (below.isPassable()) {
            return Double.NaN;
        }
        double top = Double.NaN;
        Collection<BoundingBox> boxes = below.getCollisionShape().getBoundingBoxes();
        for (BoundingBox box : boxes) {
            if (box.getWidthX() >= WIDE && box.getWidthZ() >= WIDE && box.getMinX() <= 0.5 && box.getMaxX() >= 0.5
                    && box.getMinZ() <= 0.5 && box.getMaxZ() >= 0.5 && !(box.getMaxY() <= top)) {
                top = box.getMaxY();
            }
        }
        return below.getY() + top;
    }

    int size() {
        return cells.size();
    }

    int[] rooms() {
        return rooms;
    }

    Block cell(int cell) {
        return cells.get(cell);
    }

    /** 칸 가운데에 선 발의 자리. */
    Location spot(int cell) {
        Location at = cells.get(cell).getLocation().add(0.5, 0, 0.5);
        at.setY(heights.get(cell));
        return at;
    }

    /** 이 자리에서 가장 가까운 칸. 근처에 없으면 -1. */
    int nearest(Location at) {
        Block block = at.getBlock();
        int best = -1;
        double distance = Double.MAX_VALUE;
        for (int x = -2; x <= 2; x++) {
            for (int y = -3; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    Integer cell = index.get(block.getRelative(x, y, z));
                    if (cell != null && spot(cell).distance(at) < distance) {
                        best = cell;
                        distance = spot(cell).distance(at);
                    }
                }
            }
        }
        return best;
    }

    /** from에서 걸어가는 거리로 far를 줄인다. */
    void spread(int from, int[] far) {
        Deque<Integer> queue = new ArrayDeque<>(List.of(from));
        far[from] = 0;
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int next : links[cell]) {
                if (far[next] > far[cell] + 1) {
                    far[next] = far[cell] + 1;
                    queue.add(next);
                }
            }
        }
    }

    /** 몇 걸음 안의 칸들. 가까운 것부터. */
    List<Integer> within(int from, int steps) {
        Map<Integer, Integer> seen = new LinkedHashMap<>(Map.of(from, 0));
        Deque<Integer> queue = new ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            if (seen.get(cell) == steps) {
                break;
            }
            for (int next : links[cell]) {
                if (seen.putIfAbsent(next, seen.get(cell) + 1) == null) {
                    queue.add(next);
                }
            }
        }
        return new ArrayList<>(seen.keySet());
    }

    private record Step(int cell, double guess) {
    }

    /** from을 뺀 길. 갈 수 없으면 비어 있다. 증강으로 세운 벽은 돌아간다. */
    Deque<Integer> path(int from, int to) {
        Map<Integer, Integer> came = new HashMap<>();
        Map<Integer, Double> cost = new HashMap<>(Map.of(from, 0.0));
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Double.compare(a.guess, b.guess));
        open.add(new Step(from, 0));
        while (!open.isEmpty()) {
            int cell = open.poll().cell;
            if (cell == to) {
                Deque<Integer> path = new ArrayDeque<>();
                for (int at = to; at != from; at = came.get(at)) {
                    path.addFirst(at);
                }
                return path;
            }
            for (int[] ways : new int[][] {links[cell], corners[cell], drops[cell]}) {
                for (int next : ways) {
                    double walked = cost.get(cell) + (ways == corners[cell] ? DIAGONAL : 1);
                    if (walked < cost.getOrDefault(next, Double.MAX_VALUE) && clear(next)) {
                        cost.put(next, walked);
                        came.put(next, cell);
                        open.add(new Step(next, walked + flat(next, to)));
                    }
                }
            }
        }
        return new ArrayDeque<>();
    }

    /** 지금도 비어 있는지. */
    boolean clear(int cell) {
        Block block = cells.get(cell);
        return block.isPassable() && block.getRelative(BlockFace.UP).isPassable();
    }

    private double flat(int a, int b) {
        Block from = cells.get(a);
        Block to = cells.get(b);
        return Math.hypot(from.getX() - to.getX(), from.getZ() - to.getZ());
    }
}
