package zbs.plugin.world.build;

import java.util.List;
import org.bukkit.DyeColor;
import zbs.plugin.world.build.Building.Plan;
import zbs.plugin.world.build.Building.Shop;
import zbs.plugin.world.build.Interior.Use;

/** 시안 2. 모퉁이 편의점을 낀 구도심 교차로. */
final class Downtown {

    private static final int WEST = 47;
    private static final int EAST = 164;
    private static final int NORTH = -76;
    private static final int SOUTH = 58;
    /** 남북 도로의 가운데. */
    static final int CROSS = 112;

    private final Canvas c;

    Downtown(Canvas canvas) {
        this.c = canvas;
    }

    void build() {
        ground();
        cornerStore(c.at(89, 0, -10, 0));
        // 편의점 서쪽, 동서 도로를 바라보는 줄
        Building.raise(c.at(71, 0, -11, 0), new Plan(17, 16, 5, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.STORE, "shutter", "brown_terracotta", "light_gray_terracotta", "", "한일정육", "", ""),
                        new Shop(Use.HARDWARE, "torn", "mud_bricks", "gray_terracotta", "", "삼우전파사", "수리 매입", "")),
                Use.APARTMENT, List.of("railing", "antenna", "tank"), -1));
        Building.raise(c.at(52, 0, -12, 0), new Plan(16, 14, 3, Mix.OCHRE, Mix.TRIM,
                List.of(new Shop(Use.CLINIC, "window", "green_terracotta", "white_terracotta", "", "구도심의원", "내과 외과", "")),
                Use.OFFICE, List.of("vents", "laundry"), -1));
        // 편의점 북쪽, 남북 도로를 바라보는 줄
        Building.raise(c.at(102, 0, -25, 3), new Plan(19, 16, 4, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.STORE, "torn", "white_terracotta", "red_terracotta", "", "명성세탁", "", ""),
                        new Shop(Use.OFFICE, "window", "gray_terracotta", "brown_terracotta", "", "대한부동산", "월세 전세", "")),
                Use.APARTMENT, List.of("tank", "vents", "antenna"), 0));
        Building.raise(c.at(101, 0, -47, 3), new Plan(17, 14, 3, Mix.BROWN, Mix.TRIM,
                List.of(new Shop(Use.HARDWARE, "window", "blue_terracotta", "white_terracotta", "", "우진상사", "", "")),
                Use.APARTMENT, List.of("railing", "laundry"), -1));
        // 길 건너 동쪽
        Building.raise(c.at(122, 0, -11, 0), new Plan(18, 15, 3, Mix.DARK, Mix.TRIM,
                List.of(new Shop(Use.POLICE, "window", "blue_terracotta", "white_terracotta", "", "구도심파출소", "", "")),
                Use.OFFICE, List.of("antenna", "vents", "railing"), 3));
        Building.raise(c.at(122, 0, -50, 1), new Plan(20, 15, 4, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.STORE, "torn", "yellow_terracotta", "brown_terracotta", "", "중앙식당", "백반", ""),
                        new Shop(Use.STORE, "shutter", "light_gray_terracotta", "gray_terracotta", "", "임대", "", "")),
                Use.APARTMENT, List.of("tank", "laundry"), -1));
        // 남쪽. 정면이 북쪽이라 오른쪽 끝을 기준으로 놓는다.
        Building.raise(c.at(101, 0, 12, 2), new Plan(18, 15, 4, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.CLINIC, "torn", "white_terracotta", "green_terracotta", "", "온누리약국", "처방 조제", ""),
                        new Shop(Use.OFFICE, "window", "brown_terracotta", "gray_terracotta", "", "서광학원", "3층", "")),
                Use.OFFICE, List.of("antenna", "tank"), 1));
        Building.raise(c.at(139, 0, 12, 2), new Plan(17, 14, 5, Mix.BROWN, Mix.TRIM,
                List.of(new Shop(Use.APARTMENT, "window", "light_gray_terracotta", "gray_terracotta", "", "한양맨션", "", "")),
                Use.APARTMENT, List.of("railing", "laundry", "vents"), -1));
        backRow();
        parkingLot();
        street();
    }

    /** 거리 뒤로 겹쳐 보이는 건물들. 하늘선이 비지 않게 높이를 어긋나게 둔다. */
    private void backRow() {
        Building.raise(c.at(66, 0, -34, 0), new Plan(18, 14, 4, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.HARDWARE, "torn", "gray_terracotta", "brown_terracotta", "", "삼성공업사", "", "")),
                Use.OFFICE, List.of("tank", "railing"), -1));
        Building.raise(c.at(48, 0, -38, 0), new Plan(15, 13, 5, Mix.DARK, Mix.TRIM,
                List.of(new Shop(Use.APARTMENT, "window", "white_terracotta", "gray_terracotta", "", "은하연립", "", "")),
                Use.APARTMENT, List.of("vents", "antenna"), -1));
        Building.raise(c.at(145, 0, -13, 0), new Plan(16, 15, 5, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.STORE, "shutter", "yellow_terracotta", "white_terracotta", "", "동방중화", "", ""),
                        new Shop(Use.STORE, "torn", "gray_terracotta", "red_terracotta", "", "꽃나라", "", "")),
                Use.APARTMENT, List.of("laundry", "railing"), -1));
        Building.raise(c.at(160, 0, 12, 2), new Plan(16, 14, 2, Mix.OCHRE, Mix.TRIM,
                List.of(new Shop(Use.HARDWARE, "torn", "blue_terracotta", "gray_terracotta", "", "교차로카센터", "정비", "")),
                Use.OFFICE, List.of("vents", "antenna"), -1));
        Building.raise(c.at(101, 0, 46, 3), new Plan(18, 15, 3, Mix.BRICK, Mix.TRIM,
                List.of(new Shop(Use.OFFICE, "window", "green_terracotta", "white_terracotta", "", "한빛인쇄", "", "")),
                Use.OFFICE, List.of("tank", "vents"), -1));
        Building.raise(c.at(122, 0, 32, 1), new Plan(17, 15, 4, Mix.BROWN, Mix.TRIM,
                List.of(new Shop(Use.STORE, "torn", "brown_terracotta", "white_terracotta", "", "형제쌀집", "", "")),
                Use.APARTMENT, List.of("laundry", "antenna"), -1));
    }

    private void ground() {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = NORTH; z <= SOUTH; z++) {
                c.set(x, -1, z, Mix.PAVING);
            }
        }
        // 네 귀퉁이의 빈터는 주차장, 바깥 둘레는 담장으로 막는다.
        Props.lot(c, WEST + 2, NORTH + 3, 84, -53);
        Props.lot(c, WEST + 2, 37, 82, SOUTH - 2);
        Props.lot(c, 86, 48, 103, SOUTH - 2);
        Props.lot(c, 142, NORTH + 3, EAST - 2, -33);
        Props.lot(c, 142, 31, EAST - 2, SOUTH - 2);
        for (int z : new int[] {NORTH, SOUTH}) {
            Props.fence(c, WEST, CROSS - 7, z);
            Props.fence(c, CROSS + 7, EAST, z);
        }
        Canvas side = c.at(0, 0, 0, 1);
        for (int x : new int[] {WEST, EAST}) {
            Props.fence(side, NORTH, -11, -x);
            Props.fence(side, 12, SOUTH, -x);
        }
        for (int[] bed : new int[][] {{66, -63}, {66, 47}, {153, -53}, {153, 44}, {54, -30}, {144, -30}, {84, 32}}) {
            Props.planter(c, bed[0], bed[1]);
        }
        Props.car(c.at(56, 0, NORTH + 11, 3), false, "polished_deepslate");
        Props.car(c.at(150, 0, SOUTH - 9, 1), true, "smooth_sandstone");
        for (int x = WEST; x <= EAST; x++) {
            for (int z = -10; z <= 11; z++) {
                boolean road = z >= -5 && z <= 6;
                c.set(x, -1, z, road ? Mix.ROAD : Mix.PAVING);
                if (z == -6 || z == 7) {
                    c.set(x, -1, z, Math.floorMod(x + z * 5, 41) < 3 ? Mix.CORNER : Mix.TRIM);
                    if (Math.abs(x - CROSS) > 7 && !c.chance(9)) {
                        c.set(x, 0, z, "smooth_stone_slab");
                    }
                }
            }
            if (Math.floorMod(x, 7) < 4 && Math.abs(x - CROSS) > 11 && !c.chance(6)) {
                c.set(x, -1, 0, "smooth_stone");
            }
        }
        for (int z = NORTH; z <= SOUTH; z++) {
            for (int x = CROSS - 10; x <= CROSS + 9; x++) {
                boolean crossing = z >= -5 && z <= 6;
                boolean road = Math.abs(x - CROSS) <= 5;
                if (road || !crossing) {
                    c.set(x, -1, z, road ? Mix.ROAD : Mix.PAVING);
                }
                if (Math.abs(x - CROSS) == 6 && (z < -8 || z > 9)) {
                    c.set(x, -1, z, Mix.TRIM);
                    if (!c.chance(9)) {
                        c.set(x, 0, z, "smooth_stone_slab");
                    }
                }
            }
            if (Math.floorMod(z, 7) < 4 && (z < -12 || z > 12) && !c.chance(6)) {
                c.set(CROSS, -1, z, "smooth_stone");
            }
        }
        // 닳은 횡단보도
        for (int i = -4; i <= 5; i += 2) {
            for (int along = 0; along < 3; along++) {
                for (int x : new int[] {CROSS - 10 + along, CROSS + 8 + along}) {
                    worn(x, i);
                }
                for (int z : new int[] {-10 + along, 9 + along}) {
                    worn(CROSS + i - 1, z);
                }
            }
        }
        // 노란 점자블록
        for (int[] pad : new int[][] {{-8, -7}, {7, -7}, {-8, 8}, {7, 8}}) {
            c.set(CROSS + pad[0], -1, pad[1], "yellow_terracotta");
            c.set(CROSS + pad[0] + 1, -1, pad[1], "yellow_concrete");
        }
    }

    private void worn(int x, int z) {
        if (!c.chance(16)) {
            c.set(x, -1, z, "white_concrete");
        }
    }

    /** 모서리를 깎은 단층 편의점. 폭과 깊이는 15와 13. */
    private void cornerStore(Canvas s) {
        int w = 15;
        int d = 13;
        for (int x = -1; x <= w; x++) {
            for (int z = -d; z <= 1; z++) {
                int ring = ring(x, z);
                boolean street = z >= -1 && x >= 0 || x >= w - 2 || x + z > 8;
                if (ring == 0) {
                    boolean beside = ring(x - 1, z) > 0 || ring(x + 1, z) > 0 || ring(x, z - 1) > 0 || ring(x, z + 1) > 0;
                    if (beside && street) {
                        s.set(x, 3, z, Math.floorMod(x - z, 4) == 0 ? "red_terracotta" : "white_terracotta");
                        s.set(x, 4, z, Math.floorMod(x - z, 4) < 2 ? "green_terracotta" : "white_terracotta");
                        s.set(x, 5, z, c.chance(85) ? "smooth_stone_slab" : "air");
                    }
                    continue;
                }
                s.set(x, -1, z, Mix.FLOOR);
                s.set(x, 5, z, ring == 1 ? Mix.CONCRETE : Mix.PAVING);
                boolean pillar = Math.floorMod(x - z, 5) == 0;
                for (int y = 0; y < 5; y++) {
                    if (ring == 1) {
                        boolean open = street && !pillar && y < 3;
                        if (open) {
                            s.set(x, y, z, "air");
                        } else {
                            s.set(x, y, z, y == 0 ? Mix.BRICK : Mix.PALE);
                        }
                    } else if (ring == 2 && street) {
                        s.set(x, y, z, y > 2 ? "light_gray_terracotta" : y == 0 && !door(x, z) ? "polished_andesite"
                                : door(x, z) || c.chance(42) ? "air" : "gray_stained_glass_pane");
                    } else {
                        s.set(x, y, z, "air");
                    }
                }
                if (ring == 1) {
                    s.set(x, 6, z, c.chance(80) ? "stone_brick_slab" : "air");
                }
            }
        }
        Interior.furnish(s, Use.STORE, 1, -d + 2, 10, -3, 0);
        for (int x = 9; x <= 11; x++) {
            for (int z = -4; z <= -1; z++) {
                if (door(x, z)) {
                    s.set(x, 0, z, "air");
                    s.set(x, 1, z, "air");
                }
            }
        }
        s.sign(5, 4, 2, "birch", DyeColor.GREEN, "", "새벽편의점", "24시", "");
        // 옥상 설비
        for (int x = 4; x < 8; x++) {
            for (int z = -8; z < -5; z++) {
                s.set(x, 6, z, "light_gray_concrete");
                s.set(x, 7, z, "iron_trapdoor[half=bottom,open=false]");
            }
        }
        s.set(9, 6, -8, "barrel[facing=up]");
        s.set(9, 6, -7, "terracotta");
        Roof.vents(s, 2, -4, 6);
        // 뒷방 사다리로 옥상에 오른다.
        for (int y = 0; y < 6; y++) {
            s.set(12, y, -11, "ladder[facing=south]");
            s.set(12, y, -12, Mix.PALE);
        }
        s.set(12, 6, -11, "air");
        s.set(12, 0, -10, "air");
        s.set(12, 1, -10, "air");
    }

    private static boolean door(int x, int z) {
        return x + z >= 6 && x + z <= 9 && x - z >= 12 && x - z <= 14;
    }

    /** 0은 바깥, 1은 외벽, 2는 유리 줄, 3부터 실내. */
    private static int ring(int x, int z) {
        for (int depth = 0; depth < 3; depth++) {
            if (outside(x - depth, z) || outside(x + depth, z) || outside(x, z - depth) || outside(x, z + depth)) {
                return depth;
            }
        }
        return 3;
    }

    private static boolean outside(int x, int z) {
        return x < 0 || x > 14 || z > 0 || z < -12 || x + z > 9;
    }

    /** 역 입구 뒤의 주차장. */
    private void parkingLot() {
        for (int x = 48; x <= 80; x++) {
            for (int z = 12; z <= 32; z++) {
                c.set(x, -1, z, Mix.ROAD);
                boolean line = x % 5 == 0 && (z < 19 || z > 25);
                if (line && !c.chance(30)) {
                    c.set(x, -1, z, "white_concrete");
                }
            }
        }
        for (int x = 48; x <= 80; x++) {
            if (x < 60 || x > 66) {
                c.set(x, 0, 33, Mix.RETAINING);
                if (!c.chance(30)) {
                    c.set(x, 1, 33, "iron_bars");
                }
            }
        }
        Props.car(c.at(56, 0, 19, 3), false, "mud_brick");
                c.loot(49, 0, 31, "up");
        Props.trash(c, 78, 30);
    }

    private void street() {
        Props.bus(c.at(86, 0, 1, 0));
        Props.car(c.at(137, 0, 0, 2), false, "smooth_quartz");
        Props.barrier(c, CROSS - 4, -24, 4);
        Props.barrier(c, CROSS + 1, -27, 4);
        Props.barrier(c, 100, -3, 5);
        Props.barrier(c, 97, 5, 4);
        Props.sandbags(c, 119, 126, -3);
        Props.sandbags(c.at(122, 0, 4, 1), 0, 4, 0);
        Props.barrier(c.at(EAST - 4, 0, -4, 1), 0, 0, 10);
        Props.barrier(c.at(CROSS + 5, 0, NORTH + 4, 2), 0, 0, 11);
        Props.railing(c, 78, -7, 7);
        Props.railing(c, 126, 8, 8);
        Props.railing(c, 60, -7, 6);
        int[][] lamps = {{58, -7, 1}, {84, -7, 0}, {104, -8, 1}, {120, -7, 0}, {146, -7, 2}, {158, -7, 1}};
        for (int[] lamp : lamps) {
            Props.streetLamp(c, lamp[0], lamp[1], lamp[2]);
        }
        Props.streetLamp(c.at(88, 0, 9, 2), 0, 0, 1);
        Props.streetLamp(c.at(119, 0, 9, 2), 0, 0, 0);
        Props.streetLamp(c.at(CROSS - 7, 0, -36, 3), 0, 0, 0);
        Props.streetLamp(c.at(CROSS + 7, 0, -54, 1), 0, 0, 1);
        int[] poles = {50, 69, 87, 120, 141, 160};
        for (int i = 0; i < poles.length; i++) {
            Props.pole(c, poles[i], -8, 10, true);
            if (i > 0) {
                Props.wire(c, poles[i - 1] + 1, poles[i] - 1, 9, -9);
                Props.wire(c, poles[i - 1] + 1, poles[i] - 1, 9, -7);
            }
        }
        Canvas north = c.at(CROSS + 8, 0, -14, 1);
        for (int i = 0; i < 3; i++) {
            Props.pole(north.at(0, 0, 0, 2), i * 20, 0, 10, true);
            if (i > 0) {
                Props.wire(north.at(0, 0, 0, 2), (i - 1) * 20 + 1, i * 20 - 1, 9, 1);
            }
        }
        Props.trash(c, 86, -9);
        Props.trash(c, 124, 10);
        Props.trash(c, 103, -22);
        Props.patch(c, 72, 2, 7, 3);
        Props.patch(c, 128, -4, 5, 3);
        Props.patch(c, 109, -40, 4, 6);
        Props.patch(c, 113, 24, 3, 7);
        for (int[] tree : new int[][] {{74, -8}, {127, -8}, {153, -8}, {92, 9}, {136, 9}}) {
            Props.planter(c, tree[0], tree[1]);
            Props.leaves(c, tree[0] + 1, tree[1] < 0 ? -5 : 6, 5);
            Props.leaves(c, tree[0] - 2, tree[1] < 0 ? -10 : 11, 4);
        }
        for (int[] drift : new int[][] {{58, -10}, {104, -10}, {119, 11}, {147, 11}, {110, -52}, {114, 40}}) {
            Props.leaves(c, drift[0], drift[1], 4);
        }
    }
}
