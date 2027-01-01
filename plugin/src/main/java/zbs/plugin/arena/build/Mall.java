package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/**
 * 문 닫은 쇼핑몰. 동서 112칸, 남북 80칸, 두 층.
 *
 * <p>길은 넷이다. 유리 돔 아래 광장을 지나는 1층 통로, 난간을 따라 도는 2층, 서로 뚫린 가게들, 맨 바깥의 직원
 * 복도. 양 끝 출입구 홀에서 모두 갈라진다.
 */
public final class Mall {

    private static final int X = 56;
    private static final int Z = 40;
    private static final int UP = 6;
    private static final int TOP = 12;
    private static final int AISLE = 9;
    private static final int SHOP = 27;
    private static final double ROTUNDA = 17.5;
    private static final String FLOOR = "smooth_quartz";
    private static final String WALL = "white_concrete";
    private static final String BASE = "polished_andesite";
    private static final String LAMP = "sea_lantern";
    /** 한쪽 줄의 가게 칸막이. 광장이 가운데를 도려낸다. */
    private static final int[] SPLITS = {-46, -32, -18, 17, 31, 45};

    private final Canvas c;

    public Mall(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        shell();
        for (int turn : new int[] {0, 2}) {
            Canvas half = turn == 0 ? c : c.at(-1, 0, -1, 2);
            shops(half, turn == 0);
            staffCorridor(half);
            entrance(half, turn == 0 ? "동문" : "서문");
            escalators(half);
        }
        rotunda();
        aisle();
        lights();
        Parts.seal(c, -X - 1, -Z - 1, X, Z, -1, 24);
    }

    private static boolean round(int x, int z, double radius) {
        return Math.hypot(x + 0.5, z + 0.5) < radius;
    }

    /** 바닥, 바깥벽, 2층 바닥, 지붕. 2층 가운데는 뚫려 있다. */
    private void shell() {
        c.fill(-X, -3, -Z, X - 1, -1, Z - 1, FLOOR);
        c.walls(-X, 0, -Z, X - 1, TOP, Z - 1, WALL);
        c.walls(-X, 0, -Z, X - 1, 0, Z - 1, BASE);
        c.fill(-X + 1, UP - 1, -Z + 1, X - 2, UP - 1, Z - 2, "smooth_stone");
        c.fill(-X, TOP, -Z, X - 1, TOP, Z - 1, WALL);
        c.fill(-X, TOP + 1, -Z, X - 1, TOP + 1, Z - 1, "smooth_stone_slab");
        // 통로 바닥 무늬
        c.fill(-46, -1, -AISLE, 45, -1, AISLE - 1, WALL);
        for (int z : new int[] {-AISLE, -5, 4, AISLE - 1}) {
            c.fill(-46, -1, z, 45, -1, z, "light_gray_concrete");
        }
        // 통로 위 구멍. 다리 넷만 남는다.
        c.clear(-46, UP - 1, -4, 45, UP - 1, 3);
        for (int x : new int[] {-46, -26, 22, 42}) {
            c.fill(x, UP - 1, -4, x + 3, UP - 1, 3, "smooth_stone");
        }
    }

    // ── 가게

    private static void shops(Canvas h, boolean first) {
        for (int floor = 0; floor < 2; floor++) {
            int y = floor * UP;
            int high = y + 4;
            // 뒷벽과 칸막이
            h.fill(-46, y, SHOP, 45, high, SHOP, WALL);
            for (int x : SPLITS) {
                h.fill(x, y, AISLE + 1, x, high, SHOP, WALL);
                h.fill(x, y, AISLE, x, high, AISLE, BASE);
                // 옆 가게로 가는 문
                if (x != -46 && x != 45) {
                    int door = floor == 0 ? 20 : 14;
                    h.clear(x, y, door, x, y + 2, door + 2);
                }
            }
            // 앞면. 위 간판 띠와 유리, 넓은 문
            String[] bands = first
                    ? new String[] {"red_terracotta", "cyan_terracotta", "orange_terracotta", "green_terracotta"}
                    : new String[] {"yellow_terracotta", "green_terracotta", "cyan_terracotta", "brown_terracotta"};
            String[][] names = first ? new String[][] {{"옷가게", "문구사", "오락실", "분식"}, {"서점", "음반", "신발", "안경"}}
                    : new String[][] {{"빵집", "장난감", "전자", "약국"}, {"가구", "찻집", "사진관", "운동구"}};
            int[] starts = {-46, -32, 17, 31};
            for (int i = 0; i < 4; i++) {
                int x = starts[i];
                h.fill(x + 1, high, AISLE, x + 13, high, AISLE, bands[(i + floor) % 4]);
                h.fill(x + 1, y, AISLE, x + 13, high - 1, AISLE, "glass_pane");
                h.fill(x + 1, y, AISLE, x + 13, y, AISLE, BASE);
                int door = i % 2 == 0 ? x + 3 : x + 8;
                h.clear(door, y, AISLE, door + 3, y + 2, AISLE);
                int broken = i % 2 == 0 ? x + 9 : x + 3;
                h.clear(broken, y + 1, AISLE, broken + 1, y + 2, AISLE);
                // 간판은 통로 쪽을 본다.
                h.at(0, 0, 0, 2).text(-(x + 7) + 0.5, high - 0.02, -AISLE + 1.06, 3.6f, 0xF4F4F0,
                        names[floor][i]);
                // 뒷문
                int back = x + 5 + i % 2 * 3;
                h.clear(back, y, SHOP, back + 1, y + 2, SHOP);
                // 벽을 두르는 색 띠와 벽 선반
                String tone = bands[(i + floor) % 4];
                h.fill(x + 1, y + 3, SHOP, x + 13, y + 3, SHOP, tone);
                for (int z = 11; z <= 25; z += 1) {
                    for (int side : new int[] {x, x + 14}) {
                        if (!h.empty(side, y + 3, z)) {
                            h.set(side, y + 3, z, tone);
                        }
                    }
                }
                for (int shelf : new int[] {x + 1, x + 10}) {
                    h.fill(shelf, y + 1, SHOP - 1, shelf + 2, y + 1, SHOP - 1, "spruce_slab[type=top]");
                    h.fill(shelf, y + 2, SHOP - 1, shelf + 2, y + 2, SHOP - 1, "spruce_slab[type=top]");
                }
                goods(h.at(x + 1, y, AISLE + 1, 0), (i + floor * 4 + (first ? 0 : 3)) % 7, bands[(i + floor) % 4]);
            }
        }
    }

    /** 가게 속. 폭 13, 깊이 17의 빈 칸에 놓는다. 문과 문 사이 길은 비워 둔다. */
    private static void goods(Canvas s, int kind, String accent) {
        switch (kind) {
            case 0 -> { // 옷걸이와 거울 기둥
                for (int z : new int[] {3, 7}) {
                    for (int x : new int[] {1, 8}) {
                        s.fill(x, 0, z, x + 3, 0, z, "spruce_fence");
                        s.fill(x, 1, z, x + 3, 1, z, x == 1 ? "white_wool" : "light_gray_wool");
                    }
                }
                s.fill(6, 0, 5, 6, 4, 5, "light_gray_stained_glass");
                s.fill(2, 0, 13, 5, 0, 13, accent);
            }
            case 1 -> { // 책장
                for (int x : new int[] {1, 4, 9}) {
                    s.fill(x, 0, 3, x, 1, 7, "bookshelf");
                    s.fill(x, 2, 3, x, 2, 7, "spruce_slab");
                }
                s.fill(1, 0, 14, 4, 2, 14, "bookshelf");
                s.fill(8, 0, 13, 10, 0, 13, "stripped_spruce_wood");
            }
            case 2 -> { // 오락기
                for (int x : new int[] {1, 3, 9, 11}) {
                    for (int z : new int[] {3, 7}) {
                        s.fill(x, 0, z, x, 1, z, "black_concrete");
                        s.set(x, 1, z, "gray_stained_glass");
                        s.set(x, 0, z + 1, "smooth_stone_slab");
                        s.set(x, 2, z, x < 5 ? "orange_terracotta" : "cyan_terracotta");
                    }
                }
                s.fill(4, 0, 13, 8, 0, 14, "green_terracotta");
            }
            case 3 -> { // 음식점 식탁과 주방
                for (int[] at : new int[][] {{2, 3}, {9, 4}, {3, 7}, {9, 8}}) {
                    s.set(at[0], 0, at[1], "spruce_fence");
                    s.set(at[0], 1, at[1], "smooth_quartz_slab");
                    s.set(at[0] - 1, 0, at[1], "spruce_stairs[facing=west]");
                    s.set(at[0] + 1, 0, at[1], "spruce_stairs[facing=east]");
                }
                s.fill(1, 0, 12, 7, 0, 12, "smooth_quartz");
                s.fill(1, 1, 12, 5, 1, 12, "smooth_quartz_slab");
                s.fill(10, 0, 14, 11, 1, 14, "light_gray_concrete");
            }
            case 4 -> { // 진열 선반
                for (int z : new int[] {3, 6, 13}) {
                    s.fill(1, 0, z, 4, 1, z, WALL);
                    s.fill(8, 0, z, 11, 1, z, WALL);
                    s.fill(1, 1, z, 4, 1, z, accent);
                    s.fill(8, 2, z, 11, 2, z, "smooth_stone_slab");
                }
            }
            case 5 -> { // 가구 전시. 소파와 탁자, 침대 머리판
                s.fill(1, 0, 3, 4, 0, 3, "stripped_spruce_wood");
                s.fill(1, 0, 4, 4, 0, 4, accent);
                s.set(2, 0, 6, "spruce_slab");
                s.set(3, 0, 6, "spruce_slab");
                s.fill(9, 0, 5, 11, 0, 8, "white_wool");
                s.fill(9, 0, 9, 11, 1, 9, "stripped_spruce_wood");
                s.fill(2, 0, 13, 4, 2, 13, "stripped_spruce_wood");
            }
            default -> { // 계산대와 유리 진열장
                for (int x : new int[] {1, 9}) {
                    s.fill(x, 0, 3, x + 2, 0, 3, BASE);
                    s.fill(x, 1, 3, x + 2, 1, 3, "light_gray_stained_glass");
                    s.fill(x, 0, 7, x + 2, 0, 7, BASE);
                    s.fill(x, 1, 7, x + 2, 1, 7, "light_gray_stained_glass");
                }
                s.fill(5, 0, 5, 6, 1, 6, accent);
                s.fill(2, 0, 13, 7, 0, 13, "stripped_spruce_wood");
            }
        }
    }

    /** 가게 뒤 직원 복도. 두 층 모두 길게 이어지고 가운데 계단으로 오르내린다. */
    private static void staffCorridor(Canvas h) {
        for (int floor = 0; floor < 2; floor++) {
            int y = floor * UP;
            h.fill(-54, y - 1, SHOP + 1, 53, y - 1, Z - 2, "light_gray_concrete");
            // 창고 칸
            for (int x : new int[] {-34, -10, 9, 33}) {
                h.fill(x, y, 33, x, y + 4, Z - 2, "light_gray_concrete");
                h.clear(x, y, 34, x, y + 2, 35);
            }
            for (int x : new int[] {-28, 20}) {
                h.fill(x, y, 33, x + 6, y + 4, 33, "light_gray_concrete");
                h.clear(x + 2, y, 33, x + 3, y + 2, 33);
            }
            h.fill(-54, y + 1, Z - 2, 53, y + 1, Z - 2, "green_terracotta");
        }
        for (int[] at : new int[][] {{-42, 35}, {-18, 29}, {-6, 36}, {4, 29}, {15, 36}, {38, 30}}) {
            Parts.crate(h, at[0], at[1], 2, 2);
            Parts.crate(h.at(0, UP, 0, 0), at[0] + 5, at[1], 2, 2);
        }
        h.fill(-4, UP - 1, 31, 1, UP - 1, 33, "air");
        Parts.openStairs(h, -4, 0, 31, 33, UP, "polished_andesite");
        Parts.rail(h, -4, UP, 30, 1, 30);
        Parts.rail(h, -4, UP, 34, 1, 34);
    }

    /** 양 끝 출입구 홀. 시작 위치다. 동쪽 것을 그린다. */
    private static void entrance(Canvas h, String name) {
        // 통로로 나가는 벽. 넓은 문 셋이 있다.
        for (int floor = 0; floor < 2; floor++) {
            int y = floor * UP;
            h.fill(46, y, -AISLE, 46, y + 4, AISLE - 1, WALL);
            h.fill(46, y, -AISLE, 46, y, AISLE - 1, BASE);
            h.clear(46, y, -8, 46, y + 2, -6);
            h.clear(46, y, -2, 46, y + 2, 1);
            h.clear(46, y, 5, 46, y + 2, 7);
        }
        // 두 층이 트인 홀
        h.clear(47, UP - 1, -7, 54, UP - 1, 6);
        h.fill(47, UP, -8, 54, UP, -8, "iron_bars");
        h.fill(47, UP, 7, 54, UP, 7, "iron_bars");
        h.fill(47, UP - 1, -2, 48, UP - 1, 1, "smooth_stone");
        h.clear(46, UP, -8, 46, UP + 2, -6);
        h.fill(46, UP, -2, 46, UP + 2, 1, "gray_stained_glass");
        h.fill(47, UP - 1, -2, 48, UP - 1, 1, "air");
        // 바깥 유리문과 큰 창
        for (int z = -9; z <= 8; z++) {
            boolean frame = Math.floorMod(z, 3) == 0;
            h.fill(55, 0, z, 55, TOP - 2, z, frame ? BASE : "light_blue_stained_glass");
        }
        h.fill(55, 4, -9, 55, 4, 8, BASE);
        h.fill(55, UP + 2, -9, 55, UP + 2, 8, BASE);
        // 홀에서 2층으로 오르는 계단. 양옆 벽에 붙어 있다.
        Canvas up = h.at(52, 0, 9, 1);
        Parts.openStairs(up, 0, 0, -2, 0, UP, "polished_andesite");
        h.clear(52, UP - 1, 9, 54, UP + 2, 14);
        Canvas down = h.at(52, 0, -10, 3);
        Parts.openStairs(down, 0, 0, 0, 2, UP, "polished_andesite");
        h.clear(52, UP - 1, -15, 54, UP + 2, -10);
        // 안내대와 의자
        h.fill(49, 0, -2, 49, 0, 1, BASE);
        h.fill(49, 1, -2, 49, 1, 1, "smooth_quartz_slab");
        h.fill(48, 0, -5, 48, 1, -5, "stripped_spruce_wood");
        h.fill(48, 0, 4, 48, 1, 4, "stripped_spruce_wood");
        h.at(0, 0, 0, 3).text(1, 3.4, 47.06, 5, 0x262925, name);
    }

    /** 통로 한가운데의 에스컬레이터. 다리에 닿는다. */
    private static void escalators(Canvas h) {
        // 서쪽 다리(-26)로 오른다. 반대쪽은 돌린 것이 맡는다.
        for (int z : new int[] {-3, 1}) {
            Canvas e = h.at(-32, 0, 0, 0);
            for (int i = 0; i < UP; i++) {
                e.fill(i, i, z, i, i, z + 1, "polished_deepslate_stairs[facing=east]");
                if (i > 0) {
                    e.fill(i, i - 1, z, i, i - 1, z + 1, "polished_deepslate");
                }
            }
        }
        for (int i = 0; i < UP; i++) {
            h.fill(-32 + i, 0, -1, -32 + i, i, 0, "light_gray_concrete");
            h.fill(-32 + i, i + 1, -1, -32 + i, i + 1, 0, "polished_andesite_slab");
        }
        h.clear(-32, 0, -1, -32, 1, 0);
    }

    // ── 가운데 광장

    /** 유리 돔 아래 둥근 광장. 가게 앞줄을 둥글게 도려낸다. */
    private void rotunda() {
        int reach = 24;
        for (int x = -reach; x < reach; x++) {
            for (int z = -reach; z < reach; z++) {
                double r = Math.hypot(x + 0.5, z + 0.5);
                if (r >= ROTUNDA + 5) {
                    continue;
                }
                // 1층은 난간 밑까지, 2층은 난간 뒤 복도까지 비운다.
                c.clear(x, 0, z, x, UP - 2, z);
                c.clear(x, UP, z, x, TOP - 1, z);
                c.set(x, -1, z, (int) (r / 3.5) % 2 == 0 ? WALL : "light_gray_concrete");
                if (r < ROTUNDA) {
                    c.clear(x, UP - 1, z, x, UP - 1, z);
                } else {
                    c.set(x, UP - 1, z, r < ROTUNDA + 1 ? BASE : "smooth_stone");
                    if (r < ROTUNDA + 1) {
                        c.set(x, UP, z, "glass_pane");
                    }
                }
                if (r < ROTUNDA + 1) {
                    dome(x, z, r);
                }
            }
        }
        // 광장을 두른 벽의 남은 틈을 둥글게 막고 뒤쪽 가게와 문으로 잇는다.
        for (int x = -reach; x < reach; x++) {
            for (int z = -reach; z < reach; z++) {
                double r = Math.hypot(x + 0.5, z + 0.5);
                boolean aisle = z >= -AISLE && z < AISLE;
                if (aisle || r < ROTUNDA + 5 || r >= ROTUNDA + 6.1) {
                    continue;
                }
                boolean gap = Math.abs(x + 0.5) < 3 || Math.abs(Math.abs(x + 0.5) - 12) < 2;
                for (int y : new int[] {0, UP}) {
                    c.fill(x, y, z, x, y + 4, z, gap ? "air" : WALL);
                    c.set(x, y + 4, z, "orange_terracotta");
                    if (!gap) {
                        c.set(x, y, z, BASE);
                    } else {
                        c.set(x, y + 3, z, WALL);
                    }
                }
            }
        }
        // 광장 벽에 남은 큰 포스터 자리와 벽등
        for (int turn : new int[] {0, 2}) {
            Canvas h = turn == 0 ? c : c.at(-1, 0, -1, 2);
            for (int y : new int[] {0, UP}) {
                h.fill(-15, y, 24, 14, y + 4, 24, WALL);
                h.fill(-15, y + 3, 24, 14, y + 3, 24, "orange_terracotta");
                h.clear(-3, y, 24, 2, y + 2, 24);
                for (int x : new int[] {-12, 9}) {
                    h.clear(x, y, 24, x + 2, y + 2, 24);
                }
                for (int x : new int[] {-10, 5}) {
                    h.fill(x, y, 26, x + 4, y, 26, "smooth_quartz");
                    h.fill(x, y + 1, 26, x + 4, y + 2, 26, "cyan_terracotta");
                }
                h.clear(-1, y, SHOP, 0, y + 2, SHOP);
            }
        }
        // 기둥
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * (i + 0.5) / 12;
            int x = (int) Math.floor(Math.cos(a) * (ROTUNDA + 0.8));
            int z = (int) Math.floor(Math.sin(a) * (ROTUNDA + 0.8));
            c.fill(x, 0, z, x, TOP - 1, z, FLOOR);
            c.set(x, 0, z, BASE);
            c.set(x, UP - 1, z, BASE);
        }
        fountain();
    }

    private void dome(int x, int z, double r) {
        double h = 7 * Math.sqrt(Math.max(0, 1 - Math.pow(r / (ROTUNDA + 1), 2)));
        int y = TOP + (int) Math.floor(h);
        c.clear(x, TOP, z, x, TOP + 1, z);
        double angle = Math.toDegrees(Math.atan2(z + 0.5, x + 0.5)) + 360;
        double off = Math.abs(angle % 30 - 15) - 15;
        boolean rib = Math.abs(off) * Math.PI / 180 * r < 0.6 || r < 1.5 || r > ROTUNDA - 0.2;
        String skin = rib ? WALL : "light_blue_stained_glass";
        // 바깥쪽은 가파르니 아래 칸까지 채운다.
        double outer = 7 * Math.sqrt(Math.max(0, 1 - Math.pow((r + 1) / (ROTUNDA + 1), 2)));
        c.fill(x, TOP + (int) Math.floor(outer), z, x, y, z, skin);
    }

    /** 말라붙은 분수와 나무 화분, 둥근 의자. */
    private void fountain() {
        for (int x = -6; x < 6; x++) {
            for (int z = -6; z < 6; z++) {
                double r = Math.hypot(x + 0.5, z + 0.5);
                if (r < 5.6) {
                    c.set(x, 0, z, r > 4.5 ? FLOOR : r > 2.2 ? "smooth_quartz_slab" : FLOOR);
                }
                if (r < 2.2) {
                    c.fill(x, 1, z, x, 2, z, "cyan_terracotta");
                }
                if (r < 3.3) {
                    c.set(x, 3, z, r < 2.2 ? FLOOR : "smooth_quartz_slab[type=top]");
                }
            }
        }
        c.fill(-1, 4, -1, 0, 5, 0, "cyan_terracotta");
        c.fill(-1, 6, -1, 0, 6, 0, "smooth_quartz_slab");
        for (int[] at : new int[][] {{11, 7}, {-12, -8}, {11, -8}, {-12, 7}}) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    double r = Math.hypot(x, z);
                    if (r < 2.5) {
                        c.set(at[0] + x, 0, at[1] + z, r > 1.6 ? "stripped_spruce_wood" : "podzol");
                    }
                }
            }
            Nature.oak(c.at(at[0], 1, at[1], 0), 0, 0, 5, at[0] * 7 + at[1]);
        }
    }

    /** 통로의 간이 판매대, 긴 의자, 화분. */
    private void aisle() {
        for (int turn : new int[] {0, 2}) {
            Canvas h = turn == 0 ? c : c.at(-1, 0, -1, 2);
            // 바퀴 달린 판매대
            for (int[] at : new int[][] {{-42, 1}, {-22, -4}, {38, -5}}) {
                h.fill(at[0], 0, at[1], at[0] + 2, 0, at[1] + 1, "stripped_spruce_wood");
                h.fill(at[0], 1, at[1], at[0], 2, at[1], "spruce_fence");
                h.fill(at[0] + 2, 1, at[1], at[0] + 2, 2, at[1], "spruce_fence");
                h.fill(at[0], 3, at[1], at[0] + 2, 3, at[1] + 1, "smooth_quartz_slab");
                h.fill(at[0] + 1, 3, at[1], at[0] + 1, 3, at[1] + 1, "waxed_cut_copper_slab");
                h.set(at[0] + 1, 1, at[1], "red_terracotta");
            }
            for (int x : new int[] {-38, 32}) {
                h.fill(x, 0, 5, x + 3, 0, 6, FLOOR);
                h.fill(x, 1, 5, x + 3, 1, 5, "azalea_leaves");
            }
            // 2층 난간과 엄폐물
            for (int x = -46; x <= 45; x++) {
                boolean bridge = x >= -46 && x <= -43 || x >= -26 && x <= -23 || x >= 22 && x <= 25
                        || x >= 42 && x <= 45;
                if (!round(x, 4, ROTUNDA + 5) && !bridge) {
                    h.add(x, UP, 4, "glass_pane");
                    h.set(x, UP - 1, 4, BASE);
                }
            }
            for (int x : new int[] {-46, -43, -23, 22, 42, 45}) {
                h.fill(x, UP, 0, x, UP, 3, "glass_pane");
            }
            h.fill(-26, UP, 3, -26, UP, 3, "glass_pane");
            for (int x : new int[] {-36, 28, 36}) {
                h.fill(x, UP, 6, x + 1, UP + 1, 6, "stripped_spruce_wood");
            }
        }
        // 다리로 드나드는 가장자리는 연다.
        for (int x : new int[] {-46, 42}) {
            c.clear(x, UP, -5, x + 3, UP, -5);
            c.clear(x, UP, 4, x + 3, UP, 4);
        }
        // 떨어진 천장 판
        for (int[] at : new int[][] {{-30, -7}, {-14, 5}, {13, -6}, {29, 6}}) {
            c.set(at[0], 0, at[1], "smooth_stone_slab");
            c.set(at[0] + 1, 0, at[1], "smooth_stone_slab");
        }
    }

    private void lights() {
        for (int x = -44; x <= 43; x += 7) {
            for (int z : new int[] {-31, -17, 16, 30}) {
                if (round(x, z, ROTUNDA + 6)) {
                    continue;
                }
                for (int y : new int[] {UP - 1, TOP}) {
                    if (!c.empty(x, y, z)) {
                        c.fill(x, y, z, x + 1, y, z, LAMP);
                    }
                }
            }
            // 통로 천장의 긴 채광창
            if (!round(x, 0, ROTUNDA + 4) && !round(x + 4, 0, ROTUNDA + 4)) {
                c.fill(x, TOP, -3, x + 4, TOP, 2, "light_blue_stained_glass");
                c.clear(x, TOP + 1, -3, x + 4, TOP + 1, 2);
            }
        }
        for (int y : new int[] {3, UP + 3}) {
            c.glow(-53, y, -37, 53, 37, 6, 13);
        }
    }

    public List<Location> west() {
        return List.of(c.spot(-52, 0, -4, -90), c.spot(-52, 0, 3, -90), c.spot(-54, 0, -2, -90),
                c.spot(-54, 0, 1, -90));
    }

    public List<Location> east() {
        return List.of(c.spot(51, 0, 3, 90), c.spot(51, 0, -4, 90), c.spot(53, 0, 1, 90), c.spot(53, 0, -2, 90));
    }

    public Location middle() {
        return c.spot(0, UP + 3, 12, 180);
    }
}
