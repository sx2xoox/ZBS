package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/** 대기실 겸 사격장. */
public final class Range {

    private final Canvas c;

    public Range(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        c.fill(-18, -2, -16, 18, -1, 34, "smooth_stone");
        c.walls(-18, 0, -16, 18, 7, 34, "light_gray_concrete");
        c.fill(-18, 8, -16, 18, 8, 34, "gray_concrete");
        c.walls(-17, 0, -15, 17, 0, 33, "green_terracotta");
        c.fill(-17, -1, 0, 17, -1, 33, "gray_concrete");
        c.clear(-16, 0, -14, 16, 7, 32);
        for (int z = -12; z <= 30; z += 7) {
            for (int x : new int[] {-10, 0, 10}) {
                c.fill(x, 8, z, x + 1, 8, z, "sea_lantern");
            }
        }
        // 사격선 칸막이
        for (int x = -12; x <= 12; x += 8) {
            c.fill(x, 0, 0, x, 2, 0, "stripped_spruce_wood");
            if (x < 12) {
                c.fill(x + 1, 0, 0, x + 3, 0, 0, "spruce_slab[type=top]");
            }
        }
        // 거리 표시선
        for (int z = 10; z <= 30; z += 10) {
            c.fill(-16, -1, z, 16, -1, z, "white_concrete");
        }
        // 증강을 시험할 벽과 단
        c.fill(-14, 0, 14, -10, 2, 14, "bricks");
        c.fill(10, 0, 8, 14, 1, 11, "polished_andesite");
        c.fill(-17, 0, -8, -17, 4, -8, "light_gray_concrete");
        c.glow(-15, 3, -13, 15, 31, 5, 15);
        c.text(0.5, 4.5, -14.9, 6, 0x262925, "AUG-SHOOT");
    }

    public Location stand() {
        return c.spot(0, 0, -6, 0);
    }

    public List<Location> targets() {
        return List.of(c.spot(-12, 0, 10, 180), c.spot(-6, 0, 10, 180), c.spot(0, 0, 18, 180),
                c.spot(6, 0, 18, 180), c.spot(8, 0, 18, 180), c.spot(-4, 0, 28, 180), c.spot(12, 0, 28, 180),
                c.spot(-12, 0, 18, 180));
    }
}
