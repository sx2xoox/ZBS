package zbs.plugin.arena.build;

/** 땅, 바위, 나무처럼 반듯하지 않은 것. 같은 자리에는 늘 같은 모양이 나온다. */
final class Nature {

    private Nature() {
    }

    /** 부드럽게 이어지는 0~1의 얼룩. */
    static double noise(double x, double z, double scale, int seed) {
        double sx = x / scale;
        double sz = z / scale;
        int ix = (int) Math.floor(sx);
        int iz = (int) Math.floor(sz);
        double fx = ease(sx - ix);
        double fz = ease(sz - iz);
        double top = hash(ix, iz, seed) * (1 - fx) + hash(ix + 1, iz, seed) * fx;
        double low = hash(ix, iz + 1, seed) * (1 - fx) + hash(ix + 1, iz + 1, seed) * fx;
        return top * (1 - fz) + low * fz;
    }

    /** 반 바퀴 돌려도 같은 얼룩. 두 팀의 땅이 똑같아진다. */
    static double even(int x, int z, double scale, int seed) {
        return (noise(x, z, scale, seed) + noise(-1 - x, -1 - z, scale, seed)) / 2;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    static double hash(int x, int z, int seed) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ seed * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return (h >>> 40 & 0xFFFFFF) / (double) 0x1000000;
    }

    /** 바닥 위로 height만큼 쌓는다. 반 칸이 남으면 반 블록을 얹어 매끈하게 한다. */
    static void heap(Canvas c, int x, int y, int z, double height, String body, String slab) {
        int full = (int) Math.floor(height);
        if (full > 0) {
            c.fill(x, y, z, x, y + full - 1, z, body);
        }
        if (height - full >= 0.5) {
            c.set(x, y + full, z, slab);
        }
    }

    /** 울퉁불퉁한 바위. */
    static void boulder(Canvas c, int x, int z, double wide, double deep, double height, int seed, String body,
                        String slab) {
        for (int dx = (int) -wide - 1; dx <= wide + 1; dx++) {
            for (int dz = (int) -deep - 1; dz <= deep + 1; dz++) {
                double r = Math.hypot(dx / wide, dz / deep) + (noise(dx, dz, 2.6, seed) - 0.5) * 0.5;
                if (r < 1) {
                    heap(c, x + dx, 0, z + dz, Math.max(0.5, height * Math.pow(1 - r * r, 0.6)), body, slab);
                }
            }
        }
    }

    /** 층이 지는 침엽수. */
    static void spruce(Canvas c, int x, int z, int height, int seed) {
        double reach = 2.6 + hash(x, z, seed);
        for (int y = 3; y <= height + 1; y++) {
            double left = (height + 2 - y) / (height - 1.0);
            double r = Math.max(0.6, reach * left + ((height - y) % 2 == 0 ? 0.5 : -0.7));
            disc(c, x, y, z, r, seed + y, "spruce_leaves");
        }
        c.fill(x, 0, z, x, height, z, "spruce_log");
    }

    /** 둥근 활엽수. */
    static void oak(Canvas c, int x, int z, int height, int seed) {
        for (int y = -2; y <= 2; y++) {
            disc(c, x, height + y, z, Math.sqrt(Math.max(0.3, 9 - y * y * 1.9)), seed + y, "oak_leaves");
        }
        c.fill(x, 0, z, x, height, z, "oak_log");
    }

    private static void disc(Canvas c, int x, int y, int z, double radius, int seed, String leaves) {
        int reach = (int) Math.ceil(radius);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (Math.hypot(dx, dz) <= radius + (hash(x + dx, z + dz, seed) - 0.5) * 0.7) {
                    c.add(x + dx, y, z + dz, leaves);
                }
            }
        }
    }

    /** x축으로 누운 통나무를 쌓은 더미. 층마다 한 줄씩 준다. */
    static void logs(Canvas c, int x, int z, int length, int rows, int layers, String wood) {
        for (int y = 0; y < layers; y++) {
            for (int row = y; row < rows - y; row++) {
                // 끝이 가지런하지 않다.
                int shift = (int) (hash(row, y, x * 31 + z) * 2);
                c.fill(x + shift, y, z + row, x + length - 1 + shift, y, z + row, wood + "[axis=x]");
            }
        }
    }
}
