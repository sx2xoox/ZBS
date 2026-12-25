package zbs.plugin.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import net.kyori.adventure.text.Component;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.ItemDef;

/** 설정의 아이템 이름과 실제 ItemStack 사이를 오간다. 종류와 장전 수는 아이템 자체에 저장한다. */
public final class ItemFactory {

    private final Supplier<GameConfig> config;
    private final NamespacedKey idKey;
    private final NamespacedKey roundsKey;
    private final NamespacedKey damageKey;
    private final NamespacedKey speedKey;

    public ItemFactory(Plugin plugin, Supplier<GameConfig> config) {
        this.config = config;
        this.idKey = new NamespacedKey(plugin, "item");
        this.roundsKey = new NamespacedKey(plugin, "rounds");
        this.damageKey = new NamespacedKey(plugin, "melee_damage");
        this.speedKey = new NamespacedKey(plugin, "melee_speed");
    }

    /** 요청한 수량을 최대 중첩 수에 맞춰 나눠 만든다. 없는 이름이면 빈 목록. */
    public List<ItemStack> create(String id, int amount) {
        GunDef gun = config.get().guns().get(id);
        ItemDef item = config.get().items().get(id);
        if (gun == null && item == null) {
            return List.of();
        }
        ItemStack template = gun != null ? gun(gun) : item(item);
        List<ItemStack> stacks = new ArrayList<>();
        for (int left = amount; left > 0; left -= template.getMaxStackSize()) {
            stacks.add(template.asQuantity(Math.min(left, template.getMaxStackSize())));
        }
        return stacks;
    }

    private ItemStack gun(GunDef gun) {
        ItemStack stack = base(gun.spec().id(), gun.name(), gun.material(), gun.model(), 1);
        stack.editPersistentDataContainer(data -> data.set(roundsKey, PersistentDataType.INTEGER, 0));
        return stack;
    }

    private ItemStack item(ItemDef def) {
        ItemStack stack = base(def.id(), def.name(), def.material(), def.model(), def.maxStack());
        stack.editMeta(meta -> {
            if (def.food() != null) {
                var food = meta.getFood();
                food.setNutrition(def.food().nutrition());
                food.setSaturation(def.food().saturation());
                meta.setFood(food);
            }
            if (def.melee() != null) {
                meta.setUnbreakable(true);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
                // 맨손 기본값이 피해 1, 공격 속도 4이므로 그 차이를 더한다.
                modify(meta, Attribute.ATTACK_DAMAGE, damageKey, def.melee().damage() - 1);
                modify(meta, Attribute.ATTACK_SPEED, speedKey, def.melee().attackSpeed() - 4);
            }
        });
        return stack;
    }

    private static void modify(ItemMeta meta, Attribute attribute, NamespacedKey key, double amount) {
        meta.addAttributeModifier(attribute, new AttributeModifier(key, amount,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    private ItemStack base(String id, String name, Material material, NamespacedKey model, int maxStack) {
        ItemStack stack = ItemStack.of(material);
        stack.editMeta(meta -> {
            meta.itemName(Component.text(name));
            meta.setItemModel(model);
            meta.setMaxStackSize(maxStack);
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        });
        return stack;
    }

    public String idOf(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null
                : stack.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    /** 총이 아니면 null. */
    public GunDef gunOf(ItemStack stack) {
        String id = idOf(stack);
        return id == null ? null : config.get().guns().get(id);
    }

    /** 조준 중에는 총을 화면 가운데로 가져온 모델로 바꾼다. */
    public void setAiming(ItemStack stack, GunDef gun, boolean aiming) {
        NamespacedKey model = aiming ? new NamespacedKey(gun.model().getNamespace(), gun.model().getKey() + "_aim")
                : gun.model();
        if (!model.equals(stack.getData(DataComponentTypes.ITEM_MODEL))) {
            stack.setData(DataComponentTypes.ITEM_MODEL, model);
        }
    }

    public int rounds(ItemStack gun) {
        return gun.getPersistentDataContainer().getOrDefault(roundsKey, PersistentDataType.INTEGER, 0);
    }

    public void setRounds(ItemStack gun, int rounds) {
        gun.editPersistentDataContainer(data -> data.set(roundsKey, PersistentDataType.INTEGER, rounds));
    }

    public int count(PlayerInventory inventory, String id) {
        int total = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (id.equals(idOf(stack))) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /** 최대 amount개를 빼고 실제로 뺀 수를 돌려준다. */
    public int take(PlayerInventory inventory, String id, int amount) {
        int left = amount;
        for (int slot = 0; slot < inventory.getStorageContents().length && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!id.equals(idOf(stack))) {
                continue;
            }
            int used = Math.min(left, stack.getAmount());
            left -= used;
            inventory.setItem(slot, used == stack.getAmount() ? null : stack.asQuantity(stack.getAmount() - used));
        }
        return amount - left;
    }
}
