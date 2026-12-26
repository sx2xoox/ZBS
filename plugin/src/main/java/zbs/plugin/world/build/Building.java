package zbs.plugin.world.build;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.DyeColor;
import zbs.plugin.world.build.Interior.Use;

/**
 * 철근콘크리트 상가 건물. 외벽 두 겹 사이에 창을 묻고 기둥과 처마를 밖으로 뺀다.
 * 뒤쪽 계단실로 모든 층과 옥상까지 걸어 올라갈 수 있다.
 */
final class Building {

    private static final int GROUND_HEIGHT = 5;
    private static final int FLOOR_HEIGHT = 4;
    private static final int STAIR_X = 3;

    private final Canvas c;
    private final Plan plan;
    private final int w;
    private final int d;
    private final int[] floors;
    private final int top;

    /**
     * @param shops   1층 점포. 왼쪽부터 폭을 나눠 쓴다.
     * @param upper   2층 이상의 용도
     * @param roof    옥상 구성. tank, vents, antenna, laundry, railing
     * @param escape  비상계단을 달 면. 0 정면, 1 왼쪽, 3 오른쪽, 음수면 없음
     */
    record Plan(int width, int depth, int floors, Mix wall, Mix trim, List<Shop> shops, Use upper, List<String> roof,
                int escape) {
    }

    /** @param front shutter, torn, window */
    record Shop(Use use, String front, String cloth, String stripe, String... sign) {
    }

    private Building(Canvas c, Plan plan) {
        this.c = c;
        this.plan = plan;
        this.w = plan.width();
        this.d = plan.depth();
        this.floors = new int[plan.floors()];
        for (int i = 1; i < floors.length; i++) {
            floors[i] = GROUND_HEIGHT + (i - 1) * FLOOR_HEIGHT;
        }
        this.top = GROUND_HEIGHT + (floors.length - 1) * FLOOR_HEIGHT;
    }

    static void raise(Canvas c, Plan plan) {
        new Building(c, plan).build();
    }

    private void build() {
        shell();
        Canvas right = c.at(w - 1, 0, 0, 3);
        Canvas left = c.at(0, 0, -d + 1, 1);
        Canvas back = c.at(w - 1, 0, -d + 1, 2);
        face(c, w, true);
        face(right, d, false);
        face(left, d, false);
        face(back, w, false);
        rooms();
        stairs();
        shopFronts();
        roof();
        if (plan.escape() >= 0) {
            Canvas side = plan.escape() == 0 ? c : plan.escape() == 1 ? left : right;
            int length = plan.escape() == 0 ? w : d;
            clearFor(side, length / 2 - 4);
            Facade.fireEscape(side, length / 2 - 3, floors, top);
        }
        for (Canvas side : List.of(c, right, left)) {
            int length = side == c ? w : d;
            for (int i = 0; i < 2; i++) {
                Facade.vines(side, c.between(1, length - 2), c.between(top / 2, top), c.between(3, top));
            }
        }
    }

    /** 벽돌 건물은 1층만 석재로 둘러 거리와 이어지게 한다. */
    private Mix base() {
        return plan.wall() == Mix.BRICK || plan.wall() == Mix.BROWN ? Mix.DARK : plan.wall();
    }

    private void shell() {
        for (int x = 0; x < w; x++) {
            for (int z = -d + 1; z <= 0; z++) {
                boolean outer = x == 0 || x == w - 1 || z == 0 || z == -d + 1;
                boolean inner = !outer && (x == 1 || x == w - 2 || z == -1 || z == -d + 2);
                c.set(x, -1, z, Mix.FLOOR);
                for (int y = 0; y < top; y++) {
                    if (outer) {
                        c.set(x, y, z, y < GROUND_HEIGHT - 1 ? base() : plan.wall());
                    } else if (inner) {
                        c.set(x, y, z, Mix.PLASTER);
                    } else {
                        c.set(x, y, z, "air");
                    }
                }
                for (int level = 1; level < floors.length && !outer; level++) {
                    c.set(x, floors[level] - 1, z, plan.upper() == Use.APARTMENT ? Mix.WOOD_FLOOR : Mix.FLOOR);
                }
                c.set(x, top - 1, z, outer ? plan.wall() : Mix.CONCRETE);
            }
        }
    }

    /** 기둥 간격은 면마다 다르게 끊고 창도 칸마다 다르게 낸다. */
    private void face(Canvas side, int length, boolean front) {
        List<Integer> columns = new ArrayList<>(List.of(0));
        while (length - 1 - columns.getLast() > 7) {
            columns.add(columns.getLast() + side.between(4, 6));
        }
        columns.add(length - 1);
        for (int column : columns) {
            int from = front && column != 0 && column != length - 1 ? GROUND_HEIGHT : 0;
            for (int y = from; y < top; y++) {
                boolean corner = column == 0 || column == length - 1;
                side.set(column, y, 1, corner && (y < GROUND_HEIGHT || base() == plan.wall()) ? plan.trim() : plan.wall());
            }
        }
        for (int level = 1; level < floors.length; level++) {
            int y = floors[level];
            boolean band = level == 1 || side.chance(45);
            for (int x = 0; x < length && band; x++) {
                if (!side.chance(7)) {
                    side.add(x, y - 1, 1, "stone_brick_stairs[facing=north,half=top]");
                }
            }
            for (int i = 0; i + 1 < columns.size(); i++) {
                bay(side, columns.get(i) + 1, columns.get(i + 1) - 1, y, front);
            }
        }
        for (int x = -1; x <= length; x++) {
            if (!side.chance(5)) {
                side.set(x, top - 1, 1, "stone_brick_stairs[facing=north,half=top]");
                side.set(x, top, 1, side.chance(80) ? "smooth_stone_slab" : "stone_brick_slab");
            }
        }
        side.damp(1, length - 2, 0, 0);
        if (side.chance(75)) {
            Facade.pipe(side, columns.get(columns.size() / 2) + 1, front ? GROUND_HEIGHT + 1 : 0, top - 2);
        }
    }

    private void bay(Canvas side, int x0, int x1, int y, boolean front) {
        int room = x1 - x0 + 1;
        if (room < 2 || !front && side.chance(28)) {
            return;
        }
        int width = Math.min(room, side.between(2, 3));
        int x = x0 + (room - width > 0 ? side.between(0, room - width) : 0);
        if (front && room >= 4 && side.chance(18)) {
            balcony(side, x0, x1, y);
            return;
        }
        Facade.window(side, x, y + 1, width, 2, "smooth_stone_slab");
        if (side.chance(front ? 42 : 25)) {
            int unit = x + width <= x1 ? x + width : x - 1 >= x0 ? x - 1 : x;
            Facade.airConditioner(side, unit, unit == x ? y - 1 : y + side.between(0, 1));
        }
    }

    /** 방범창을 두른 발코니. */
    private void balcony(Canvas side, int x0, int x1, int y) {
        for (int x = x0; x <= x1; x++) {
            side.set(x, y - 1, 1, "stone_bricks");
            side.set(x, y - 1, 2, "smooth_stone_slab[type=top]");
            for (int h = 0; h < 3; h++) {
                side.add(x, y + h, 2, side.chance(8) ? "air" : "iron_bars");
                boolean opening = x > x0 && x < x1 && h < 2;
                if (opening) {
                    side.set(x, y + h, 0, "air");
                    side.set(x, y + h, -1, side.chance(35) ? "gray_stained_glass_pane" : "air");
                }
            }
            side.set(x, y + 2, 1, "smooth_stone_slab[type=top]");
        }
    }

    private void rooms() {
        int partition = -d + 6;
        for (int level = 1; level < floors.length; level++) {
            int y = floors[level];
            int height = FLOOR_HEIGHT - 1;
            for (int x = 2; x <= w - 3; x++) {
                c.fill(x, y, partition, x, y + height - 1, partition, Mix.PLASTER);
            }
            int units = Math.max(1, (w - 4) / 6);
            int span = (w - 4 + 1) / units;
            for (int unit = 0; unit < units; unit++) {
                int x0 = 2 + unit * span;
                int x1 = unit == units - 1 ? w - 3 : x0 + span - 2;
                if (unit < units - 1) {
                    c.fill(x1 + 1, y, partition + 1, x1 + 1, y + height - 1, -2, Mix.PLASTER);
                    if (c.chance(35)) {
                        breach(x1 + 1, y, c.between(partition + 2, -4));
                    }
                }
                Interior.furnish(c, plan.upper(), x0, partition + 1, x1, -2, y);
                int door = (x0 + x1) / 2;
                clear(door, y, partition);
                clear(door, y, partition + 1);
                if (c.chance(45)) {
                    c.door(door, y, partition, "spruce_door", true);
                }
            }
        }
    }

    private void breach(int x, int y, int z) {
        for (int dz = 0; dz < 2; dz++) {
            clear(x, y, z + dz);
        }
        c.add(x, y, z, "cobblestone_slab");
    }

    private void clear(int x, int y, int z) {
        c.set(x, y, z, "air");
        c.set(x, y + 1, z, "air");
    }

    /** 층마다 같은 자리에 겹쳐 놓은 계단. 옥상 계단실까지 이어진다. */
    private void stairs() {
        int z = -d + 3;
        for (int level = 0; level < floors.length; level++) {
            int rise = (level + 1 < floors.length ? floors[level + 1] : top) - floors[level];
            for (int step = 0; step < rise; step++) {
                int y = floors[level] + step;
                c.set(STAIR_X + step, y, z, "stone_brick_stairs[facing=east]");
                for (int h = y + 1; h < floors[level] + rise; h++) {
                    c.set(STAIR_X + step, h, z, "air");
                }
            }
        }
        // 옥상 계단실
        int x1 = STAIR_X + FLOOR_HEIGHT + 1;
        for (int x = STAIR_X - 1; x <= x1; x++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean wall = x == STAIR_X - 1 || x == x1 || dz == -1 || dz == 2;
                for (int y = top; y < top + 3; y++) {
                    c.set(x, y, z + dz, wall ? plan.wall().body() : "air");
                }
                c.set(x, top + 3, z + dz, "smooth_stone_slab");
            }
        }
        clear(x1, top, z + 1);
        c.set(x1 + 1, top + 2, z + 1, "stone_brick_stairs[facing=west,half=top]");
        if (c.chance(60)) {
            c.set(STAIR_X + 2, top + 2, z + 1, "waxed_copper_bulb[lit=false]");
        }
    }

    private void shopFronts() {
        int partition = -d + 6;
        c.fill(2, 0, partition, w - 3, GROUND_HEIGHT - 2, partition, Mix.PLASTER);
        int count = plan.shops().size();
        int span = (w - 2 + 1) / count;
        for (int i = 0; i < count; i++) {
            Shop shop = plan.shops().get(i);
            int x0 = 1 + i * span;
            int x1 = i == count - 1 ? w - 2 : x0 + span - 2;
            for (int y = 0; y < GROUND_HEIGHT - 1; y++) {
                c.set(x0 - 1, y, 1, plan.trim());
                if (i > 0) {
                    c.fill(x0 - 1, y, partition, x0 - 1, y, -1, Mix.PLASTER);
                }
            }
            Interior.furnish(c, shop.use(), Math.max(2, x0), partition + 1, Math.min(w - 3, x1), -2, 0);
            int door = (Math.max(2, x0) + Math.min(w - 3, x1)) / 2;
            int left = Math.max(2, x0);
            int width = Math.min(w - 3, x1) - left + 1;
            switch (shop.front()) {
                case "window" -> Facade.shopWindow(c, left, width, door);
                case "torn" -> Facade.shutter(c, left, width, true);
                default -> Facade.shutter(c, left, width, false);
            }
            if (!shop.front().equals("shutter")) {
                clear(door, 0, -2);
                clear(door, 0, -3);
            }
            clear(door, 0, partition);
            clear(door, 0, partition + 1);
            Facade.awning(c, x0, x1 - x0 + 1, 3, shop.cloth(), shop.stripe());
            c.set(door, 4, 1, shop.cloth());
            c.sign(door, 4, 2, "birch", DyeColor.BLACK, shop.sign());
        }
    }

    private void roof() {
        List<String> kit = plan.roof();
        Roof.parapet(c, w, d, top, plan.wall(), kit.contains("railing"));
        if (kit.contains("tank")) {
            Roof.waterTank(c, w - 7, -d + 3, top);
        }
        if (kit.contains("vents")) {
            Roof.vents(c, 3, -5, top);
        }
        if (kit.contains("laundry")) {
            Roof.laundry(c, w - 8, -5, top);
        }
        if (kit.contains("antenna")) {
            Roof.antenna(c, STAIR_X + 1, -d + 3, top + 4, 6);
        }
        Roof.weather(c, w, d, top);
        c.heap(2, -5, w - 3, -2, top);
        clear(STAIR_X + FLOOR_HEIGHT + 1, top, -d + 4);
        clear(STAIR_X + FLOOR_HEIGHT + 2, top, -d + 4);
        if (c.chance(50)) {
            c.loot(w - 3, top, -3, "up");
        }
    }

    private void clearFor(Canvas side, int from) {
        for (int x = from; x <= from + 8; x++) {
            for (int y = 0; y < top - 1; y++) {
                for (int z = 1; z <= 3; z++) {
                    side.set(x, y, z, "air");
                }
            }
        }
    }
}
