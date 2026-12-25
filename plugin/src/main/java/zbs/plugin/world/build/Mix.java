package zbs.plugin.world.build;

/** 한 면에 섞어 쓰는 블록 묶음. 가운데 적힌 블록이 많이, 양 끝이 드물게 나온다. */
record Mix(String... blocks) {

    static final Mix ROAD = new Mix("gray_concrete", "deepslate", "gray_concrete_powder",
            "gray_concrete_powder", "gray_concrete_powder", "gray_concrete_powder", "deepslate", "gray_concrete");
    static final Mix PAVING = new Mix("stone", "andesite", "polished_andesite", "polished_andesite",
            "polished_andesite", "andesite", "smooth_stone");
    static final Mix TILE = new Mix("smooth_stone", "light_gray_concrete", "light_gray_concrete", "light_gray_concrete",
            "light_gray_concrete", "light_gray_concrete", "polished_diorite");
    static final Mix CORNER = new Mix("coarse_dirt", "moss_block", "gravel", "mossy_cobblestone");
    static final Mix CONCRETE = new Mix("mossy_stone_bricks", "cracked_stone_bricks", "stone", "andesite",
            "stone", "andesite", "stone", "stone_bricks", "tuff");
    static final Mix PALE = new Mix("andesite", "light_gray_concrete_powder", "diorite", "calcite",
            "mushroom_stem", "calcite", "diorite", "light_gray_concrete_powder", "stone");
    static final Mix DARK = new Mix("mossy_stone_bricks", "tuff", "tuff_bricks", "tuff", "polished_tuff",
            "tuff", "stone", "cobbled_deepslate");
    static final Mix BRICK = new Mix("mossy_cobblestone", "granite", "bricks", "bricks", "bricks", "bricks",
            "granite", "brown_terracotta");
    static final Mix OLIVE = new Mix("moss_block", "green_terracotta", "green_terracotta", "green_terracotta",
            "green_terracotta", "green_terracotta", "packed_mud");
    static final Mix TRIM = new Mix("cracked_stone_bricks", "stone_bricks", "polished_andesite", "polished_andesite",
            "stone_bricks", "andesite", "polished_tuff");
    static final Mix OCHRE = new Mix("tuff", "andesite", "light_gray_concrete_powder",
            "light_gray_concrete_powder", "mushroom_stem", "light_gray_concrete_powder", "light_gray_concrete",
            "andesite", "cracked_stone_bricks");
    static final Mix PLASTER = new Mix("andesite", "light_gray_concrete_powder", "calcite", "mushroom_stem", "calcite",
            "mushroom_stem", "calcite", "diorite");
    static final Mix FLOOR = new Mix("andesite", "polished_andesite", "smooth_stone", "polished_andesite",
            "stone");
    static final Mix WOOD_FLOOR = new Mix("dark_oak_planks", "spruce_planks", "spruce_planks",
            "spruce_planks", "dark_oak_planks");
    static final Mix RETAINING = new Mix("mossy_cobblestone", "cobblestone", "stone_bricks", "andesite",
            "cobblestone", "stone", "mossy_stone_bricks", "tuff");
    static final Mix COPPER = new Mix("brown_terracotta", "terracotta", "terracotta", "terracotta", "terracotta",
            "terracotta", "waxed_cut_copper");
    static final Mix STATION_WALL = new Mix("mossy_cobblestone", "mossy_stone_bricks", "tuff_bricks", "stone_bricks",
            "cracked_stone_bricks", "stone_bricks", "tuff", "andesite", "mossy_stone_bricks");
    static final Mix STATION_FLOOR = new Mix("andesite", "stone", "polished_andesite", "polished_andesite",
            "polished_andesite", "stone_bricks");
    static final Mix STEEL = new Mix("polished_blackstone", "polished_deepslate", "polished_deepslate", "deepslate",
            "polished_blackstone");
    static final Mix RUBBLE = new Mix("tuff_slab", "cobblestone_slab", "andesite_slab", "cobblestone",
            "stone_brick_slab", "gravel", "brick_slab");

    /** @param t 0 이상 1 미만 */
    String at(double t) {
        return blocks[Math.clamp((int) (t * blocks.length), 0, blocks.length - 1)];
    }
}
