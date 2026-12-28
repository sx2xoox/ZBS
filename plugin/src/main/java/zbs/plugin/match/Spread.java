package zbs.plugin.match;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import zbs.plugin.arena.Arena;

/** 개인전 시작 위치. 서로 가장 멀고 보이지 않는 곳을 고른다. */
final class Spread {

    private static final BlockFace[] WAYS = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final double EYE = 1.62;
    /** 가장 먼 곳의 이 비율 안에서 서로 보이지 않는 자리를 찾는다. */
    private static final double NEAR_BEST = 0.7;
    private static final int TRIES = 60;
    /** 걷는 거리와 견줄 때 직선 거리에 곱하는 값. */
    private static final double STRAIGHT = 1.5;

    /**
     * @param cells 걸어서 오갈 수 있는 칸
     * @param links 칸마다 이웃 칸의 번호
     * @param rooms 사방이 트여 서 있기 좋은 칸의 번호
     */
    private record Floor(List<Block> cells, int[][] links, int[] rooms) {
    }

    private final Map<String, Floor> floors = new HashMap<>();

    List<Location> pick(Arena arena, int count) {
        Floor floor = floors.computeIfAbsent(arena.id(), id -> floor(arena));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Integer> chosen = new ArrayList<>();
        int[] far = new int[floor.cells.size()];
        Arrays.fill(far, Integer.MAX_VALUE);
        // 아무 데서나 가장 먼 곳을 첫 자리로 삼아 가장자리부터 채운다.
        int[] start = far.clone();
        spread(floor, floor.rooms[random.nextInt(floor.rooms.length)], start);
        add(floor, chosen, far, best(floor, start, chosen));
        while (chosen.size() < count) {
            add(floor, chosen, far, best(floor, far, chosen));
        }
        List<Location> starts = new ArrayList<>();
        for (int cell : chosen) {
            Location at = floor.cells.get(cell).getLocation().add(0.5, 0, 0.5);
            Vector inward = arena.middle().toVector().subtract(at.toVector()).setY(0);
            starts.add(inward.lengthSquared() < 1 ? at : at.setDirection(inward));
        }
        return starts;
    }

    private static void add(Floor floor, List<Integer> chosen, int[] far, int cell) {
        chosen.add(cell);
        spread(floor, cell, far);
    }

    /** 멀면서 이미 고른 자리에서 보이지 않는 칸. 그런 칸이 없으면 가장 먼 칸. */
    private static int best(Floor floor, int[] far, List<Integer> chosen) {
        // 벽 하나를 사이에 두고 붙는 일이 없게 직선 거리도 함께 본다.
        double[] apart = new double[far.length];
        for (int room : floor.rooms) {
            Location at = floor.cells.get(room).getLocation();
            apart[room] = Math.min(far[room], STRAIGHT * chosen.stream()
                    .mapToDouble(other -> floor.cells.get(other).getLocation().distance(at)).min().orElse(far[room]));
        }
        int[] order = IntStream.of(floor.rooms).boxed().sorted((a, b) -> Double.compare(apart[b], apart[a]))
                .mapToInt(i -> i).toArray();
        int limit = 0;
        while (limit < order.length && apart[order[limit]] >= apart[order[0]] * NEAR_BEST) {
            limit++;
        }
        for (int i = 0; i < TRIES && !chosen.isEmpty(); i++) {
            // 앞쪽(먼 칸)부터 차례로 훑는다.
            int cell = order[(int) ((long) i * limit / TRIES)];
            if (chosen.stream().noneMatch(other -> sees(floor.cells.get(cell), floor.cells.get(other)))) {
                return cell;
            }
        }
        return order[0];
    }

    private static boolean sees(Block from, Block to) {
        Location eye = from.getLocation().add(0.5, EYE, 0.5);
        Vector way = to.getLocation().add(0.5, EYE, 0.5).toVector().subtract(eye.toVector());
        double length = way.length();
        return length < 1 || from.getWorld().rayTraceBlocks(eye, way.normalize(), length, FluidCollisionMode.NEVER,
                true) == null;
    }

    /** from에서 걸어가는 거리로 far를 줄인다. */
    private static void spread(Floor floor, int from, int[] far) {
        Deque<Integer> queue = new ArrayDeque<>(List.of(from));
        far[from] = 0;
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int next : floor.links[cell]) {
                if (far[next] > far[cell] + 1) {
                    far[next] = far[cell] + 1;
                    queue.add(next);
                }
            }
        }
    }

    /** 한 칸씩만 오르내려, 들어가면 나올 수 없는 구덩이에는 세우지 않는다. */
    private static Floor floor(Arena arena) {
        Block origin = arena.north().getFirst().getBlock();
        // 지붕처럼 시작 위치보다 높은 곳은 뺀다.
        int top = Math.max(origin.getY(), arena.south().getFirst().getBlockY()) + 1;
        Map<Block, Integer> index = new LinkedHashMap<>();
        List<int[]> links = new ArrayList<>();
        List<Block> cells = new ArrayList<>(List.of(origin));
        index.put(origin, 0);
        for (int i = 0; i < cells.size(); i++) {
            Block from = cells.get(i);
            List<Integer> near = new ArrayList<>();
            for (BlockFace way : WAYS) {
                for (int up = 1; up >= -1; up--) {
                    Block to = from.getRelative(way).getRelative(0, up, 0);
                    if (!stands(to) || up > 0 && !from.getRelative(0, 2, 0).isPassable()
                            || up < 0 && !to.getRelative(0, 2, 0).isPassable()) {
                        continue;
                    }
                    Integer known = index.putIfAbsent(to, cells.size());
                    if (known == null) {
                        cells.add(to);
                    }
                    near.add(index.get(to));
                    break;
                }
            }
            links.add(near.stream().mapToInt(n -> n).toArray());
        }
        int[] rooms = IntStream.range(0, cells.size()).filter(i -> {
            Block cell = cells.get(i);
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
        }).toArray();
        return new Floor(cells, links.toArray(int[][]::new), rooms);
    }

    private static boolean stands(Block feet) {
        return feet.isPassable() && feet.getRelative(BlockFace.UP).isPassable()
                && !feet.getRelative(BlockFace.DOWN).isPassable();
    }
}
