package zbs.plugin.arena.build;

/** 맵들이 함께 쓰는 부품. 앞뒤가 있는 것은 정면이 남쪽(+z)이다. */
final class Parts {

    private Parts() {
    }

    /** 벽에 낸 출입구. x축 방향 벽이면 z0과 z1이 벽 두께다. */
    static void opening(Canvas c, int x0, int z0, int x1, int z1, int height) {
        c.clear(x0, 0, z0, x1, height - 1, z1);
    }

    /**
     * 동쪽(+x)으로 오르는 계단. 반 칸씩 올라 뛰지 않고도 오른다.
     *
     * @param rise 오르는 높이. 길이도 같다
     */
    static void stairs(Canvas c, int x, int y, int z0, int z1, int rise, String block, String under) {
        for (int i = 0; i < rise; i++) {
            c.fill(x + i, y + i, z0, x + i, y + i, z1, block + "_stairs[facing=east]");
            if (i > 0) {
                c.fill(x + i, y, z0, x + i, y + i - 1, z1, under);
            }
        }
    }

    /** 밑이 뚫린 계단. 아래로 지나다닐 수 있다. */
    static void openStairs(Canvas c, int x, int y, int z0, int z1, int rise, String block) {
        for (int i = 0; i < rise; i++) {
            c.fill(x + i, y + i, z0, x + i, y + i, z1, block + "_stairs[facing=east]");
            if (i > 0) {
                c.fill(x + i, y + i - 1, z0, x + i, y + i - 1, z1, block + "_stairs[facing=west,half=top]");
            }
        }
    }

    /** 선적 컨테이너. 길이 12(x), 폭 4(z), 높이 4. 속은 폭 2, 높이 3이다. */
    static void container(Canvas c, String color, boolean westOpen, boolean eastOpen) {
        String wall = color + "_terracotta";
        String rib = color + "_concrete";
        c.fill(0, 0, 0, 11, 3, 3, wall);
        c.clear(1, 0, 1, 10, 2, 2);
        c.fill(1, -1, 1, 10, -1, 2, "spruce_planks");
        for (int x = 0; x < 12; x++) {
            // 골이 진 옆면. 두 칸마다 밝기가 바뀐다.
            if (x % 2 == 0) {
                c.fill(x, 1, 0, x, 2, 0, rib);
                c.fill(x, 1, 3, x, 2, 3, rib);
            }
        }
        for (int x : new int[] {0, 11}) {
            for (int z : new int[] {0, 3}) {
                c.fill(x, 0, z, x, 3, z, "polished_deepslate");
            }
        }
        end(c, 0, westOpen, rib, "west");
        end(c, 11, eastOpen, rib, "east");
    }

    private static void end(Canvas c, int x, boolean open, String panel, String facing) {
        if (open) {
            c.clear(x, 0, 1, x, 2, 2);
            return;
        }
        c.fill(x, 0, 1, x, 2, 2, panel);
        int out = facing.equals("east") ? x + 1 : x - 1;
        for (int y = 0; y < 3; y++) {
            c.add(out, y, 1, "iron_trapdoor[facing=" + facing + ",open=true,half=bottom]");
        }
    }

    /** 나무 화물 상자. */
    static void crate(Canvas c, int x, int z, int size, int height) {
        c.fill(x, 0, z, x + size - 1, height - 1, z + size - 1, "stripped_spruce_wood");
        for (int y = 0; y < height; y++) {
            c.set(x, y, z, "spruce_planks");
            c.set(x + size - 1, y, z + size - 1, "spruce_planks");
        }
    }

    /** 두 사람이 숨을 만한 높이 1.5칸의 콘크리트 방호벽. */
    static void barrier(Canvas c, int x0, int z0, int x1, int z1) {
        c.fill(x0, 0, z0, x1, 0, z1, "smooth_stone");
        c.fill(x0, 1, z0, x1, 1, z1, "smooth_stone_slab");
    }

    static void drums(Canvas c, int x, int z, String color) {
        for (int[] at : new int[][] {{0, 0}, {1, 0}, {0, 1}}) {
            c.set(x + at[0], 0, z + at[1], color + "_concrete");
            c.set(x + at[0], 1, z + at[1], "polished_andesite_slab");
        }
    }

    /** 앞을 동쪽(+x)으로 둔 승용차. 길이 7, 폭 3. */
    static void car(Canvas c, String paint) {
        for (int z = 0; z < 3; z++) {
            boolean side = z != 1;
            for (int x = 0; x < 7; x++) {
                boolean wheel = side && (x == 1 || x == 5);
                c.set(x, 0, z, wheel ? "black_concrete" : x == 0 || x == 6 ? "light_gray_concrete" : paint);
            }
            for (int x = 2; x < 5; x++) {
                c.set(x, 1, z, side || x != 3 ? "gray_stained_glass" : paint);
                c.set(x, 2, z, "smooth_stone_slab");
            }
            c.set(1, 1, z, "smooth_stone_slab");
            c.set(5, 1, z, "smooth_stone_slab");
        }
        c.set(7, 0, 0, "birch_button[face=wall,facing=east]");
        c.set(7, 0, 2, "birch_button[face=wall,facing=east]");
    }

    /** 채석장 덤프트럭. 앞은 동쪽(+x)이고 길이 11, 폭 5, 높이 6. 밑으로는 지나가지 못한다. */
    static void hauler(Canvas c) {
        String paint = "yellow_terracotta";
        c.fill(0, 1, 1, 10, 1, 3, "polished_deepslate");
        for (int x : new int[] {1, 7}) {
            for (int z : new int[] {0, 4}) {
                c.fill(x, 0, z, x + 2, 1, z, "black_concrete");
                c.set(x + 1, 0, z, "light_gray_concrete");
                c.fill(x, 2, z, x + 2, 2, z, paint);
            }
            c.fill(x, 0, 1, x + 2, 0, 3, "gray_concrete");
        }
        // 뒤로 갈수록 바닥이 낮아지는 짐칸
        c.fill(0, 2, 0, 6, 2, 4, paint);
        c.fill(0, 3, 0, 6, 4, 0, paint);
        c.fill(0, 3, 4, 6, 4, 4, paint);
        c.fill(6, 3, 0, 6, 5, 4, paint);
        c.fill(7, 5, 0, 9, 5, 4, "yellow_terracotta");
        c.fill(4, 3, 1, 5, 3, 3, "sandstone");
        c.fill(2, 3, 1, 3, 3, 3, "sandstone_slab");
        c.set(5, 4, 2, "sandstone_slab");
        // 운전석은 왼쪽에 치우쳐 있다.
        c.fill(7, 2, 0, 10, 2, 4, paint);
        c.fill(8, 3, 0, 9, 4, 2, "gray_stained_glass");
        c.fill(8, 3, 3, 8, 3, 4, "polished_deepslate");
        c.fill(10, 1, 0, 10, 1, 4, "light_gray_concrete");
        c.fill(10, 3, 0, 10, 3, 4, "iron_bars");
        c.set(10, 1, 0, "sea_lantern");
        c.set(10, 1, 4, "sea_lantern");
    }

    /** 천장에 줄지어 단 긴 등. x축을 따라간다. */
    static void lamps(Canvas c, int x0, int x1, int step, int y, int z, String lamp) {
        for (int x = x0; x <= x1; x += step) {
            c.set(x, y, z, lamp);
            c.set(x + 1, y, z, lamp);
        }
    }

    /** 허리 높이 난간. */
    static void rail(Canvas c, int x0, int y, int z0, int x1, int z1) {
        c.fill(x0, y, z0, x1, y, z1, "iron_bars");
    }

    /** 밖으로 나가지 못하게 막는 보이지 않는 벽과 천장. */
    static void seal(Canvas c, int x0, int z0, int x1, int z1, int bottom, int top) {
        for (int y = bottom; y <= top; y++) {
            for (int x = x0; x <= x1; x++) {
                c.add(x, y, z0, "barrier");
                c.add(x, y, z1, "barrier");
            }
            for (int z = z0; z <= z1; z++) {
                c.add(x0, y, z, "barrier");
                c.add(x1, y, z, "barrier");
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                c.add(x, top, z, "barrier");
            }
        }
    }
}
