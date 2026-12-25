package zbs.plugin.zombie;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import zbs.plugin.config.ZombieDef;

/** 설정대로 좀비 개체를 만든다. */
public final class ZombieFactory {

    private static final double BASE_SPEED = 0.23;

    private final NamespacedKey typeKey;
    private final NamespacedKey armorKey;

    public ZombieFactory(Plugin plugin) {
        this.typeKey = new NamespacedKey(plugin, "zombie");
        this.armorKey = new NamespacedKey(plugin, "no_armor");
    }

    /** 이 플러그인의 좀비면 종류 이름, 아니면 null. */
    public String typeOf(Entity entity) {
        return entity.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
    }

    Zombie spawn(ZombieDef def, Location at) {
        Class<? extends Zombie> type = def.entity().getEntityClass().asSubclass(Zombie.class);
        return at.getWorld().spawn(at, type, SpawnReason.CUSTOM, false, mob -> prepare(mob, def));
    }

    private void prepare(Zombie mob, ZombieDef def) {
        mob.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, def.spec().id());
        mob.setPersistent(false);
        mob.setPersistenceRequired(true);
        mob.setSilent(true);
        mob.setAdult();
        mob.setCanPickupItems(false);
        mob.setShouldBurnInDay(false);
        mob.setCanBreakDoors(false);
        mob.setAggressive(def.armsRaised());
        Bukkit.getMobGoals().removeAllGoals(mob);

        set(mob, Attribute.MAX_HEALTH, def.spec().health());
        mob.setHealth(def.spec().health());
        set(mob, Attribute.MOVEMENT_SPEED, BASE_SPEED);
        set(mob, Attribute.ATTACK_DAMAGE, def.spec().damage());
        set(mob, Attribute.ARMOR, 0);
        set(mob, Attribute.SCALE, def.scale());
        set(mob, Attribute.KNOCKBACK_RESISTANCE, def.knockbackResistance());
        searchWidely(mob, false);

        EntityEquipment equipment = mob.getEquipment();
        equipment.clear();
        equipment.setChestplate(cloth(Material.LEATHER_CHESTPLATE, def.chest()));
        equipment.setLeggings(cloth(Material.LEATHER_LEGGINGS, def.legs()));
    }

    /**
     * 경로 탐색 최대 거리. 탐색 칸 수도 이 값에 비례하므로 넓을수록 비싸다.
     * 지상에서 매표 층을 거쳐 승강장까지 가는 길은 직선거리보다 훨씬 넓게 찾아야 나온다.
     */
    static void searchWidely(Zombie mob, boolean wide) {
        double range = wide ? 160 : 64;
        if (mob.getAttribute(Attribute.FOLLOW_RANGE).getBaseValue() != range) {
            set(mob, Attribute.FOLLOW_RANGE, range);
        }
    }

    private static void set(Zombie mob, Attribute attribute, double value) {
        mob.getAttribute(attribute).setBaseValue(value);
    }

    /** 겉모습만 바꾸는 옷. 방어력은 없앤다. */
    private ItemStack cloth(Material material, Color color) {
        if (color == null) {
            return null;
        }
        ItemStack stack = ItemStack.of(material);
        stack.editMeta(LeatherArmorMeta.class, meta -> {
            meta.setColor(color);
            meta.addAttributeModifier(Attribute.ARMOR,
                    new AttributeModifier(armorKey, 0, AttributeModifier.Operation.ADD_NUMBER));
        });
        return stack;
    }
}
