package zbs.plugin.config;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;

/** 총이 아닌 아이템. food와 melee는 해당하지 않으면 null. */
public record ItemDef(String id, String name, Material material, NamespacedKey model, int maxStack, Food food,
                      Melee melee) {

    public record Food(int nutrition, float saturation) {
    }

    public record Melee(double damage, double attackSpeed) {
    }
}
