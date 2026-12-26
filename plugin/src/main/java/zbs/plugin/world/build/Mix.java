package zbs.plugin.world.build;

import java.util.HashMap;
import java.util.Map;

/**
 * 한 면의 재질. 면은 body 한 가지로 채우고, worn은 비가 흐르거나 물이 새는 자리에만 놓는다.
 * 무작위로 섞지 않는다. 낡은 자리는 {@link Canvas#wear}가 정한다.
 */
record Mix(String body, String worn) {

    static final Mix ROAD = new Mix("gray_concrete", "gray_concrete_powder");
    static final Mix PAVING = new Mix("polished_andesite", "andesite");
    static final Mix CORNER = new Mix("coarse_dirt", "coarse_dirt");
    static final Mix TILE = new Mix("white_concrete", "light_gray_concrete_powder");
    static final Mix CONCRETE = new Mix("light_gray_concrete", "tuff");
    static final Mix PALE = new Mix("light_gray_concrete_powder", "light_gray_concrete");
    static final Mix DARK = new Mix("stone_bricks", "mossy_stone_bricks");
    static final Mix BRICK = new Mix("bricks", "granite");
    static final Mix BROWN = new Mix("mud_bricks", "packed_mud");
    static final Mix OLIVE = new Mix("green_terracotta", "moss_block");
    static final Mix TRIM = new Mix("polished_andesite", "andesite");
    static final Mix OCHRE = new Mix("mushroom_stem", "light_gray_concrete_powder");
    static final Mix PLASTER = new Mix("calcite", "light_gray_concrete_powder");
    static final Mix FLOOR = new Mix("smooth_stone", "stone");
    static final Mix WOOD_FLOOR = new Mix("spruce_planks", "spruce_planks");
    static final Mix RETAINING = new Mix("stone_bricks", "mossy_stone_bricks");
    static final Mix COPPER = new Mix("terracotta", "brown_terracotta");
    static final Mix STATION_WALL = new Mix("stone_bricks", "mossy_stone_bricks");
    static final Mix STATION_FLOOR = new Mix("polished_andesite", "andesite");
    static final Mix STEEL = new Mix("polished_deepslate", "polished_deepslate");

    private static final Map<String, String> WORN = new HashMap<>();

    static {
        for (Mix mix : new Mix[] {ROAD, PAVING, TILE, CONCRETE, PALE, DARK, BRICK, BROWN, OLIVE, OCHRE, COPPER}) {
            WORN.put(mix.body, mix.worn);
        }
    }

    /** 이 블록이 낡으면 되는 블록. 낡을 재질이 아니면 null. */
    static String wornOf(String body) {
        return WORN.get(body);
    }
}
