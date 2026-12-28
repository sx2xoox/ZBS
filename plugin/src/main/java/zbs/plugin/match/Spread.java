package zbs.plugin.match;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;
import zbs.plugin.arena.Arena;

/** 개인전 시작 위치. 서로 가장 멀고 보이지 않는 곳을 고른다. */
final class Spread {

    private static final double EYE = 1.62;
    /** 가장 먼 곳의 이 비율 안에서 서로 보이지 않는 자리를 찾는다. */
    private static final double NEAR_BEST = 0.7;
    private static final int TRIES = 60;
    /** 걷는 거리와 견줄 때 직선 거리에 곱하는 값. */
    private static final double STRAIGHT = 1.5;

    List<Location> pick(Arena arena, int count) {
        Ground ground = Ground.of(arena);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Integer> chosen = new ArrayList<>();
        int[] far = new int[ground.size()];
        Arrays.fill(far, Integer.MAX_VALUE);
        // 아무 데서나 가장 먼 곳을 첫 자리로 삼아 가장자리부터 채운다.
        int[] start = far.clone();
        ground.spread(ground.rooms()[random.nextInt(ground.rooms().length)], start);
        add(ground, chosen, far, best(ground, start, chosen));
        while (chosen.size() < count) {
            add(ground, chosen, far, best(ground, far, chosen));
        }
        List<Location> starts = new ArrayList<>();
        for (int cell : chosen) {
            Location at = ground.spot(cell);
            Vector inward = arena.middle().toVector().subtract(at.toVector()).setY(0);
            starts.add(inward.lengthSquared() < 1 ? at : at.setDirection(inward));
        }
        return starts;
    }

    private static void add(Ground ground, List<Integer> chosen, int[] far, int cell) {
        chosen.add(cell);
        ground.spread(cell, far);
    }

    /** 멀면서 이미 고른 자리에서 보이지 않는 칸. 그런 칸이 없으면 가장 먼 칸. */
    private static int best(Ground ground, int[] far, List<Integer> chosen) {
        // 벽 하나를 사이에 두고 붙는 일이 없게 직선 거리도 함께 본다.
        double[] apart = new double[far.length];
        for (int room : ground.rooms()) {
            Location at = ground.cell(room).getLocation();
            apart[room] = Math.min(far[room], STRAIGHT * chosen.stream()
                    .mapToDouble(other -> ground.cell(other).getLocation().distance(at)).min().orElse(far[room]));
        }
        int[] order = IntStream.of(ground.rooms()).boxed().sorted((a, b) -> Double.compare(apart[b], apart[a]))
                .mapToInt(i -> i).toArray();
        int limit = 0;
        while (limit < order.length && apart[order[limit]] >= apart[order[0]] * NEAR_BEST) {
            limit++;
        }
        for (int i = 0; i < TRIES && !chosen.isEmpty(); i++) {
            // 앞쪽(먼 칸)부터 차례로 훑는다.
            int cell = order[(int) ((long) i * limit / TRIES)];
            if (chosen.stream().noneMatch(other -> sees(ground.cell(cell), ground.cell(other)))) {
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
}
