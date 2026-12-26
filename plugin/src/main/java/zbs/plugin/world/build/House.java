package zbs.plugin.world.build;

import zbs.plugin.world.build.Interior.Use;

/** 박공지붕 단층집. 정면에 처마와 기둥, 뒤에 굴뚝이 있다. */
final class House {

    private House() {
    }

    static void raise(Canvas c, int w, int d, Mix wall, String roof) {
        for (int x = 0; x < w; x++) {
            for (int z = -d + 1; z <= 0; z++) {
                boolean outer = x == 0 || x == w - 1 || z == 0 || z == -d + 1;
                boolean inner = !outer && (x == 1 || x == w - 2 || z == -1 || z == -d + 2);
                c.set(x, -1, z, Mix.WOOD_FLOOR);
                c.set(x, -2, z, Mix.RETAINING);
                for (int y = 0; y < 4; y++) {
                    if (outer) {
                        c.set(x, y, z, y == 0 ? Mix.RETAINING : wall);
                    } else if (inner) {
                        c.set(x, y, z, Mix.PLASTER);
                    } else {
                        c.set(x, y, z, "air");
                    }
                }
            }
        }
        // 용마루는 x축. 앞뒤로 한 칸, 옆으로 한 칸 처마를 뺀다.
        int rows = (d + 2) / 2;
        for (int row = 0; row <= rows; row++) {
            int front = 1 - row;
            int back = -d + row;
            for (int x = -1; x <= w; x++) {
                boolean gable = x == 0 || x == w - 1;
                for (int z = back + 1; z < front && gable; z++) {
                    c.set(x, 3 + row, z, wall);
                }
                boolean hole = x > 1 && x < w - 2 && c.chance(5);
                if (front > back) {
                    String tile = x == -1 || x == w ? "stone_brick" : roof;
                    c.set(x, 3 + row, front, hole ? "air" : tile + "_stairs[facing=north]");
                    c.set(x, 3 + row, back, hole ? "air" : tile + "_stairs[facing=south]");
                } else if (front == back) {
                    c.set(x, 3 + row, front, roof + "_slab");
                }
            }
        }
        for (int x : new int[] {0, w - 1}) {
            for (int y = 0; y < 3; y++) {
                c.set(x, y, 1, Mix.TRIM);
            }
        }
        c.damp(1, w - 2, 1, 0);
        int door = w / 2;
        for (int z = 0; z >= -1; z--) {
            c.set(door, 0, z, "air");
            c.set(door, 1, z, "air");
        }
        if (c.chance(55)) {
            c.door(door, 0, 0, "spruce_door", true);
        }
        c.set(door, 2, 1, "spruce_slab[type=top]");
        c.set(door - 1, 2, 1, "spruce_slab[type=top]");
        c.set(door + 1, 2, 1, "spruce_slab[type=top]");
        Facade.window(c, 2, 1, 2, 2, "spruce_slab");
        Facade.window(c, w - 4, 1, c.between(1, 2), 2, "spruce_slab");
        Canvas right = c.at(w - 1, 0, 0, 3);
        Canvas left = c.at(0, 0, -d + 1, 1);
        Canvas back = c.at(w - 1, 0, -d + 1, 2);
        Facade.window(right, d / 2 - 1, 1, 2, 2, "spruce_slab");
        Facade.window(left, c.between(2, d - 5), 1, 2, 1, "spruce_slab");
        Facade.airConditioner(right, d - 3, 1);
        Facade.pipe(back, 2, 0, 3);
        Facade.vines(left, d / 2, 3, 4);
        Interior.furnish(c, Use.APARTMENT, 2, -d + 3, w - 3, -2, 0);
        c.set(door, 0, -2, "air");
        c.set(door, 1, -2, "air");
        for (int y = 0; y < rows + 5; y++) {
            back.set(w - 4, y, 1, Mix.BRICK);
        }
        back.set(w - 4, rows + 5, 1, "campfire[lit=false]");
    }
}
