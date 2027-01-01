package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;

/**
 * 숲속 제재소. 동서 112칸, 남북 104칸.
 *
 * <p>길은 셋이다. 가운데 큰 톱질 창고와 그 다락, 창고 양옆의 원목 야적장, 개울 건너 통나무집과 숲길.
 */
public final class Sawmill {

    private static final int X = 56;
    private static final int Z = 52;
    private static final int LOFT = 5;
    private static final String BOARD = "spruce_planks";
    private static final String BEAM = "stripped_spruce_log";

    private final Canvas c;

    public Sawmill(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        land();
        for (int turn : new int[] {0, 2}) {
            Canvas half = turn == 0 ? c : c.at(-1, 0, -1, 2);
            hall(half);
            yard(half);
            dryingShed(half);
            cabin(half, turn == 0);
            creek(half);
            tower(half);
            gate(half);
        }
        roof();
        trees();
        Parts.seal(c, -X - 1, -Z - 1, X, Z, -2, 26);
    }

    // ── 땅과 숲

    /** 개울 한가운데의 x. 동쪽 것만 적고 서쪽은 돌려서 얻는다. */
    private static double stream(int z) {
        return 31 + 3.2 * Math.sin(z / 10.0) + 1.4 * Math.sin(z / 4.3 + 1);
    }

    private static double toStream(int x, int z) {
        return Math.min(Math.abs(x - stream(z)), Math.abs(-1 - x - stream(-1 - z)));
    }

    private void land() {
        for (int x = -X - 8; x < X + 8; x++) {
            for (int z = -Z - 8; z < Z + 8; z++) {
                c.fill(x, -4, z, x, -2, z, "dirt");
                double hill = hill(x, z);
                double away = toStream(x, z);
                if (away < 2.6) {
                    c.set(x, -3, z, "gravel");
                    c.set(x, -2, z, "water");
                    c.clear(x, -1, z, x, -1, z);
                    if (hill > 0) {
                        // 맵 밖에서는 바위 틈으로 흘러든다.
                        c.fill(x, 1, z, x, (int) hill, z, "stone");
                    }
                    continue;
                }
                if (away < 3.8) {
                    c.set(x, -1, z, hill > 0 ? "stone" : "coarse_dirt");
                } else {
                    boolean mud = Math.hypot((x + 0.5) / 27, (z + 0.5) / 36) + Nature.even(x, z, 6, 4) * 0.4 < 1.1;
                    boolean shade = Nature.even(x, z, 9, 6) > 0.5;
                    c.set(x, -1, z, mud ? "packed_mud" : shade ? "podzol" : "grass_block");
                }
                if (hill > 0) {
                    int top = (int) hill;
                    boolean rock = Nature.noise(x, z, 5, 7) > 0.55;
                    c.fill(x, 0, z, x, top, z, rock ? "stone" : "dirt");
                    c.set(x, top, z, rock ? "stone" : "grass_block");
                }
            }
        }
    }

    /** 맵을 두르는 언덕. 안쪽은 0이다. */
    private static double hill(int x, int z) {
        double wobble = Nature.noise(x, z, 8, 11) * 5;
        double edge = Math.max(Math.abs(x + 0.5) - (X - 5), Math.abs(z + 0.5) - (Z - 4)) + wobble - 2.5;
        return edge <= 0 ? 0 : 2 + edge * 0.7 + Nature.noise(x, z, 5, 12) * 3;
    }

    /** 숲. 건물과 길을 피해 빈 땅에만 심는다. */
    private void trees() {
        for (int gx = -X - 6; gx < X + 6; gx += 6) {
            for (int gz = -Z - 6; gz < Z + 6; gz += 6) {
                int x = gx + (int) (Nature.hash(gx, gz, 1) * 5);
                int z = gz + (int) (Nature.hash(gx, gz, 2) * 5);
                if (Math.abs(x + 0.5) < 10 && Math.abs(z + 0.5) > 40 && Math.abs(z + 0.5) < 48) {
                    // 시작 위치
                    continue;
                }
                double hill = hill(x, z);
                int ground = hill > 0 ? (int) hill + 1 : 0;
                Material soil = c.block(x, ground - 1, z).getType();
                if (soil != Material.GRASS_BLOCK && soil != Material.PODZOL || !roomy(x, ground, z)) {
                    continue;
                }
                Canvas spot = c.at(x, ground, z, 0);
                double pick = Nature.hash(gx, gz, 3);
                if (hill > 0 || pick < 0.62) {
                    Nature.spruce(spot, 0, 0, 9 + (int) (Nature.hash(gx, gz, 4) * 6), gx * 31 + gz);
                } else if (pick < 0.8) {
                    Nature.oak(spot, 0, 0, 6 + (int) (Nature.hash(gx, gz, 4) * 2), gx * 31 + gz);
                } else if (pick < 0.9) {
                    Nature.boulder(spot, 0, 0, 2, 1.7, 2, gx * 31 + gz, "stone", "stone_slab");
                }
            }
        }
        // 뭉쳐 자라는 고사리와 풀
        for (int x = -X; x < X; x++) {
            for (int z = -Z; z < Z; z++) {
                Material soil = c.block(x, -1, z).getType();
                boolean green = soil == Material.GRASS_BLOCK || soil == Material.PODZOL;
                if (green && Nature.noise(x, z, 5, 21) > 0.62 && Nature.hash(x, z, 22) > 0.45) {
                    c.add(x, 0, z, soil == Material.PODZOL ? "fern" : "short_grass");
                }
            }
        }
    }

    private boolean roomy(int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (y == 0 && (!c.empty(x + dx, 0, z + dz) || !c.empty(x + dx, 3, z + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    // ── 가운데 창고

    /** 남쪽 절반. 기둥만 세운 트인 벽에 판자를 군데군데 댔다. */
    private static void hall(Canvas h) {
        h.fill(-18, -1, 0, 17, -1, 10, BOARD);
        for (int x : new int[] {-18, -11, -4, 3, 10, 17}) {
            h.fill(x, 0, 10, x, 8, 10, "spruce_log");
        }
        h.fill(-18, 0, 5, -18, 8, 5, "spruce_log");
        h.fill(17, 0, 5, 17, 8, 5, "spruce_log");
        // 아래쪽 판자벽. 칸마다 높이가 다르다.
        h.fill(-17, 0, 10, -12, 2, 10, BOARD);
        h.clear(-15, 1, 10, -14, 2, 10);
        h.fill(-3, 0, 10, 2, 0, 10, BOARD);
        h.fill(11, 0, 10, 13, 2, 10, BOARD);
        // 위쪽 판자벽과 들보
        h.fill(-18, 4, 10, 17, 4, 10, BEAM + "[axis=x]");
        h.fill(-18, 8, 10, 17, 8, 10, BEAM + "[axis=x]");
        for (int x = -17; x <= 16; x++) {
            if (Math.floorMod(x + 4, 7) != 0) {
                h.set(x, 7, 10, "dark_oak_planks");
                if (Math.floorMod(x + 4, 7) > 4) {
                    h.fill(x, 5, 10, x, 6, 10, "dark_oak_planks");
                }
            }
        }
        // 다락. 벽을 따라 폭 4칸이고 양 끝에서 건너편과 이어진다.
        h.fill(-17, LOFT - 1, 6, 16, LOFT - 1, 9, BOARD);
        h.fill(-17, LOFT - 1, 6, 16, LOFT - 1, 6, BEAM + "[axis=x]");
        h.fill(-17, LOFT - 1, 0, -14, LOFT - 1, 5, BOARD);
        h.fill(13, LOFT - 1, 0, 16, LOFT - 1, 5, BOARD);
        for (int x = -13; x <= 11; x++) {
            if (x < -8 || x > -5) {
                h.set(x, LOFT, 6, "spruce_fence");
            }
        }
        Parts.crate(h.at(0, LOFT, 0, 0), 2, 8, 2, 1);
        Parts.crate(h.at(0, LOFT, 0, 0), -12, 8, 1, 2);
        // 다락 계단
        h.clear(5, LOFT - 1, 7, 9, LOFT - 1, 9);
        Parts.openStairs(h, 5, 0, 7, 9, LOFT, "spruce");
        // 톱질 줄. 통나무가 톱날을 지나 판자가 된다.
        h.fill(-12, 0, 1, -3, 0, 2, "polished_deepslate");
        h.fill(-12, 1, 1, -6, 1, 2, "spruce_log[axis=x]");
        h.fill(0, 0, 1, 9, 0, 2, "polished_deepslate");
        h.fill(4, 1, 1, 9, 1, 1, "spruce_slab");
        h.set(-3, 1, 1, "stonecutter[facing=west]");
        h.set(0, 1, 2, "stonecutter[facing=west]");
        h.fill(-15, 0, 4, -14, 1, 6, "stripped_spruce_wood");
        // 톱밥
        for (int x = -4; x <= 3; x++) {
            for (int z = 3; z <= 5; z++) {
                if (Nature.hash(x, z, 40) > 0.35) {
                    h.set(x, -1, z, "smooth_sandstone");
                }
            }
        }
        for (int x : new int[] {-13, -1, 12}) {
            h.set(x, 7, 4, "lantern[hanging=true]");
            h.fill(x, 8, 4, x, 9, 4, "iron_chain");
        }
        h.glow(-15, 3, 2, 15, 8, 6, 12);
        h.glow(-15, 6, 7, 15, 8, 6, 12);
    }

    /** 완만한 맞배지붕. 반 블록으로 한 칸 걸러 오른다. */
    private void roof() {
        for (int z = 12; z >= 0; z--) {
            int half = 12 - z;
            int y = 8 + half / 2;
            String slab = "dark_oak_slab[type=" + (half % 2 == 0 ? "bottom" : "top") + "]";
            for (int turn : new int[] {0, 2}) {
                Canvas h = turn == 0 ? c : c.at(-1, 0, -1, 2);
                h.fill(-20, y, z, 19, y, z, slab);
                if (z <= 9) {
                    // 양 끝 세모 벽
                    h.fill(-18, 8, z, -18, y - 1, z, z % 3 == 0 ? BEAM : BOARD);
                    h.fill(17, 8, z, 17, y - 1, z, z % 3 == 0 ? BEAM : BOARD);
                }
            }
        }
        // 처마 끝의 두꺼운 널과 환기 지붕
        c.fill(-20, 14, -1, 19, 14, 0, BEAM + "[axis=x]");
        c.fill(-6, 15, -2, 5, 15, 1, "dark_oak_planks");
        c.fill(-7, 16, -3, 6, 16, 2, "dark_oak_slab");
        // 바깥으로 내민 원목 기중기
        c.fill(18, 8, -1, 24, 8, 0, BEAM + "[axis=x]");
        c.fill(-25, 8, -1, -19, 8, 0, BEAM + "[axis=x]");
        c.fill(23, 5, 0, 23, 7, 0, "iron_chain");
        c.fill(-24, 5, -1, -24, 7, -1, "iron_chain");
        c.fill(22, 4, -3, 23, 4, 3, "spruce_log[axis=z]");
        c.fill(-24, 4, -4, -23, 4, 2, "spruce_log[axis=z]");
    }

    // ── 바깥

    /** 원목 야적장. 더미 사이로 다닌다. */
    private static void yard(Canvas h) {
        Nature.logs(h, 6, 17, 9, 5, 3, "spruce_log");
        Nature.logs(h, 9, 26, 8, 4, 2, "stripped_oak_log");
        Nature.logs(h.at(-6, 0, 24, 1), 0, 0, 8, 4, 2, "spruce_log");
        Nature.logs(h.at(23, 0, 12, 1), 0, 0, 7, 3, 2, "oak_log");
        // 깎은 판자 묶음
        for (int[] at : new int[][] {{-4, 15}, {20, 23}, {0, 34}}) {
            h.fill(at[0], 0, at[1], at[0] + 2, 0, at[1] + 1, "spruce_slab[type=top]");
            h.fill(at[0], 1, at[1], at[0] + 2, 1, at[1] + 1, "birch_planks");
        }
        logTruck(h.at(12, 0, 34, 0));
        // 그루터기
        for (int[] at : new int[][] {{-12, 31}, {24, 30}, {-20, 38}, {40, 30}, {45, 8}}) {
            h.add(at[0], 0, at[1], "stripped_oak_log");
        }
        Parts.crate(h, -14, 14, 2, 2);
        Parts.drums(h, 19, 6, "red");
    }

    /** 원목을 실은 트럭. 앞은 동쪽이다. */
    private static void logTruck(Canvas t) {
        for (int z : new int[] {0, 3}) {
            for (int x : new int[] {0, 1, 4, 5, 10}) {
                t.set(x, 0, z, "black_concrete");
            }
        }
        t.fill(0, 1, 0, 8, 1, 3, "polished_deepslate_slab");
        t.fill(2, 0, 1, 8, 0, 2, "gray_concrete");
        t.fill(0, 2, 0, 7, 2, 3, "spruce_log[axis=x]");
        t.fill(0, 3, 1, 7, 3, 2, "spruce_log[axis=x]");
        for (int x : new int[] {0, 7}) {
            t.fill(x, 2, 0, x, 3, 0, "polished_deepslate");
            t.fill(x, 2, 3, x, 3, 3, "polished_deepslate");
        }
        t.fill(9, 1, 0, 11, 1, 3, "green_terracotta");
        t.fill(9, 2, 0, 10, 2, 3, "gray_stained_glass");
        t.fill(9, 3, 0, 10, 3, 3, "smooth_stone_slab");
        t.fill(11, 0, 1, 11, 0, 2, "light_gray_concrete");
    }

    /** 판자를 말리는 지붕만 있는 헛간. */
    private static void dryingShed(Canvas h) {
        for (int x : new int[] {-25, -19, -13}) {
            for (int z : new int[] {19, 26}) {
                h.fill(x, 0, z, x, z == 19 ? 4 : 3, z, "spruce_log");
            }
        }
        // 한쪽으로 기운 지붕
        for (int z = 18; z <= 27; z++) {
            int half = 27 - z;
            h.fill(-26, 4 + half / 4, z, -12, 4 + half / 4, z,
                    "dark_oak_slab[type=" + (half % 4 < 2 ? "bottom" : "top") + "]");
        }
        for (int x : new int[] {-24, -18}) {
            for (int y = 0; y < 3; y++) {
                h.fill(x, y, 21, x + 3, y, 22, y % 2 == 0 ? "birch_planks" : "birch_slab[type=top]");
            }
            h.fill(x + 1, 0, 24, x + 3, 1, 24, "birch_planks");
        }
    }

    /** 개울 건너 통나무집. 앞문과 뒷문, 창 넷, 사다리 없는 다락 계단이 있다. */
    private static void cabin(Canvas h, boolean first) {
        Canvas b = h.at(-49, 0, 8, 0);
        String log = first ? "spruce_log" : "oak_log";
        b.fill(0, -1, 0, 12, -1, 9, "dark_oak_planks");
        for (int y = 0; y < 4; y++) {
            b.fill(0, y, 0, 12, y, 0, log + "[axis=x]");
            b.fill(0, y, 9, 12, y, 9, log + "[axis=x]");
            b.fill(0, y, 1, 0, y, 8, log + "[axis=z]");
            b.fill(12, y, 1, 12, y, 8, log + "[axis=z]");
        }
        // 통나무 끝이 엇갈려 나온 모서리
        for (int x : new int[] {0, 12}) {
            for (int z : new int[] {-1, 10}) {
                b.set(x, 1, z, log + "[axis=z]");
                b.set(x, 3, z, log + "[axis=z]");
            }
        }
        // 지붕. 용마루가 x를 따라간다.
        for (int i = 0; i < 6; i++) {
            b.fill(-1, 4 + i, i - 1, 13, 4 + i, i - 1, "dark_oak_stairs[facing=south]");
            b.fill(-1, 4 + i, 10 - i, 13, 4 + i, 10 - i, "dark_oak_stairs[facing=north]");
            if (i > 0) {
                for (int x : new int[] {0, 12}) {
                    b.fill(x, 3 + i, i, x, 3 + i, 9 - i, BOARD);
                }
            }
        }
        b.fill(0, 4, 0, 12, 4, 0, BOARD);
        b.fill(0, 4, 9, 12, 4, 9, BOARD);
        for (int x : new int[] {0, 12}) {
            b.clear(x, 5, 4, x, 6, 5);
        }
        // 문과 창
        b.clear(12, 0, 4, 12, 2, 5);
        b.clear(3, 0, 0, 4, 2, 0);
        b.clear(8, 0, 9, 9, 2, 9);
        for (int x : new int[] {7, 9}) {
            b.clear(x, 1, 0, x, 2, 0);
        }
        b.clear(3, 1, 9, 4, 2, 9);
        b.clear(0, 1, 6, 0, 2, 7);
        // 동쪽 툇마루
        b.fill(13, -1, 1, 15, -1, 8, BOARD);
        for (int z : new int[] {1, 8}) {
            b.fill(15, 0, z, 15, 3, z, "spruce_log");
        }
        b.fill(13, 4, 0, 16, 4, 9, "dark_oak_slab[type=bottom]");
        b.fill(15, 0, 2, 15, 0, 3, "spruce_fence");
        b.fill(15, 0, 6, 15, 0, 7, "spruce_fence");
        // 다락 바닥과 계단
        b.fill(1, 3, 1, 5, 3, 8, BOARD);
        b.fill(6, 3, 1, 6, 3, 8, BEAM + "[axis=z]");
        b.clear(5, 4, 1, 11, 6, 3);
        for (int i = 0; i < 4; i++) {
            b.fill(10 - i, i, 1, 10 - i, i, 2, "spruce_stairs[facing=west]");
        }
        b.clear(6, 4, 1, 7, 5, 2);
        // 벽난로와 굴뚝
        b.fill(0, 0, 3, 0, 10, 4, "cobblestone");
        b.fill(1, 0, 3, 1, 2, 4, "cobblestone");
        b.set(1, 0, 3, "campfire[lit=true]");
        b.set(7, 0, 5, "spruce_fence");
        b.set(7, 1, 5, "spruce_slab");
        b.set(8, 0, 5, "spruce_stairs[facing=east]");
        b.set(8, 3, 5, "lantern[hanging=true]");
        b.fill(8, 4, 5, 8, 7, 5, "iron_chain");
        b.fill(2, 0, 7, 4, 0, 8, first ? "green_terracotta" : "orange_terracotta");
        b.glow(3, 2, 3, 10, 7, 4, 11);
        b.glow(3, 5, 4, 3, 4, 1, 9);
        // 장작더미
        Nature.logs(b.at(5, 0, -4, 0), 0, 0, 4, 2, 1, "spruce_log");
        Nature.logs(b.at(5, 0, -3, 0), 0, 0, 4, 1, 1, "oak_log");
    }

    /** 개울을 건너는 통나무 다리와 징검돌. */
    private static void creek(Canvas h) {
        for (int z : new int[] {-22, 4, 27}) {
            int x = (int) Math.round(stream(z));
            h.fill(x - 5, -1, z, x + 5, -1, z + 2, BEAM + "[axis=x]");
            h.fill(x - 4, 0, z - 1, x + 4, 0, z - 1, "spruce_fence");
            h.fill(x - 4, 0, z + 3, x + 4, 0, z + 3, "spruce_fence");
            h.clear(x - 1, 0, z + 3, x + 1, 0, z + 3);
        }
        for (int z : new int[] {-36, -9, 16, 40}) {
            int x = (int) Math.round(stream(z));
            h.set(x - 2, -2, z, "stone");
            h.set(x - 2, -1, z, "stone_slab");
            h.fill(x, -2, z + 1, x + 1, -2, z + 1, "stone");
            h.fill(x, -1, z + 1, x + 1, -1, z + 1, "stone_slab");
            h.set(x + 3, -1, z, "stone_slab[type=top]");
        }
        // 물가 바위
        for (int z : new int[] {-29, -3, 12, 34}) {
            int x = (int) Math.round(stream(z)) + (z % 2 == 0 ? 6 : -6);
            Nature.boulder(h, x, z, 2.2, 1.9, 2.4, z + 60, "stone", "stone_slab");
        }
    }

    /** 산불 감시대. 높이 6칸. */
    private static void tower(Canvas h) {
        Canvas t = h.at(38, 0, 30, 0);
        for (int x : new int[] {0, 5}) {
            for (int z : new int[] {0, 5}) {
                t.fill(x, 0, z, x, 9, z, "spruce_log");
            }
        }
        t.fill(0, 5, 0, 5, 5, 5, BOARD);
        t.walls(0, 6, 0, 5, 6, 5, "spruce_fence");
        for (int x : new int[] {0, 5}) {
            for (int z : new int[] {0, 5}) {
                t.fill(x, 6, z, x, 9, z, "spruce_log");
            }
        }
        for (int i = 0; i < 4; i++) {
            t.fill(i - 1, 10 + i / 2, i - 1, 6 - i, 10 + i / 2, 6 - i,
                    "dark_oak_slab[type=" + (i % 2 == 0 ? "bottom" : "top") + "]");
        }
        // 비스듬한 버팀목
        for (int i = 1; i < 5; i++) {
            t.set(i, i, 5, "spruce_fence");
            t.set(5, i, i, "spruce_fence");
        }
        Parts.openStairs(t, -6, 0, 2, 3, 6, "spruce");
        t.clear(0, 6, 2, 0, 7, 3);
    }

    /** 시작 위치를 가리는 정문과 관리소. */
    private static void gate(Canvas h) {
        for (int x : new int[] {-9, 8}) {
            h.fill(x, 0, 38, x + 1, 6, 39, "spruce_log");
        }
        h.fill(-11, 7, 38, 11, 7, 38, BEAM + "[axis=x]");
        h.fill(-11, 7, 39, 11, 7, 39, BEAM + "[axis=x]");
        h.fill(-5, 5, 38, 4, 6, 38, "dark_oak_planks");
        h.text(0, 5.3, 39.05, 5, 0xEDE7D6, "큰솔 제재소");
        h.at(-1, 0, 76, 2).text(0, 5.3, 39.05, 5, 0xEDE7D6, "큰솔 제재소");
        // 통나무 담
        for (int x = -20; x <= 19; x++) {
            if (x < -9 && x > -17 || x > 9 && x < 16) {
                h.fill(x, 0, 38, x, 1 + (int) (Nature.hash(x, 3, 9) * 2), 38, "stripped_spruce_log");
            }
        }
        Parts.crate(h, -4, 36, 3, 3);
        h.fill(-1, 0, 36, 5, 2, 36, "stripped_spruce_log[axis=x]");
        Nature.logs(h, 1, 40, 4, 2, 1, "spruce_log");
        Parts.barrier(h, -28, 34, -25, 34);
    }

    public List<Location> north() {
        return List.of(c.spot(-6, 0, -44, 0), c.spot(4, 0, -44, 0), c.spot(-3, 0, -46, 0), c.spot(1, 0, -46, 0));
    }

    public List<Location> south() {
        return List.of(c.spot(5, 0, 43, 180), c.spot(-5, 0, 43, 180), c.spot(2, 0, 45, 180),
                c.spot(-2, 0, 45, 180));
    }

    public Location middle() {
        return c.spot(0, 18, 14, 180);
    }
}
