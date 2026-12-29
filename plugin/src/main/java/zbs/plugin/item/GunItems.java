package zbs.plugin.item;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerTextures;
import zbs.core.match.Side;
import zbs.plugin.config.GunDef;

/** 손에 들 총과 팀 조끼. 총의 종류는 아이템에 적혀 있고 모드가 그것을 읽는다. */
public final class GunItems {

    private final NamespacedKey gunKey;

    public GunItems(Plugin plugin) {
        gunKey = new NamespacedKey(plugin, "gun");
    }

    public ItemStack gun(GunDef gun) {
        ItemStack stack = model(Material.IRON_NUGGET, gun.id());
        stack.editMeta(meta -> {
            meta.itemName(Component.text(gun.spec().name()));
            meta.setMaxStackSize(1);
            meta.getPersistentDataContainer().set(gunKey, PersistentDataType.STRING, gun.id());
        });
        return stack;
    }

    public static ItemStack model(Material material, String name) {
        ItemStack stack = ItemStack.of(material);
        stack.editMeta(meta -> meta.setItemModel(new NamespacedKey("zbs", name)));
        return stack;
    }

    public static ItemStack vest(Material piece, Side side) {
        ItemStack stack = ItemStack.of(piece);
        stack.editMeta(LeatherArmorMeta.class, meta -> {
            meta.setColor(color(side));
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.values());
        });
        return stack;
    }

    /** 모드에 든 봇 스킨. */
    public static ResolvableProfile soldier(Side side) {
        return ResolvableProfile.resolvableProfile().skinPatch(skin -> skin
                .body(Key.key("zbs", side == Side.OLIVE ? "entity/bot_olive" : "entity/bot_rust"))
                .model(PlayerTextures.SkinModel.CLASSIC)).build();
    }

    public static Color color(Side side) {
        return side == Side.OLIVE ? Color.fromRGB(0x71864F) : Color.fromRGB(0xB8602A);
    }
}
