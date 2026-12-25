package zbs.plugin.loot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import zbs.core.loot.LootTable;
import zbs.core.loot.RefillClock;
import zbs.core.zone.ZoneResolver;
import zbs.plugin.config.GameConfig;
import zbs.plugin.item.ItemFactory;

/**
 * 전리품 상자. 표시와 리젠 시각을 블록 자체에 저장하므로, 구조물을 복사해 붙이면 표시도 함께 따라간다.
 * 여는 순간에만 채운다.
 */
public final class LootService implements Listener {

    /** 상자가 놓인 구역의 확률표를 쓴다는 표시. */
    public static final String BY_ZONE = "zone";

    private final Supplier<GameConfig> config;
    private final Supplier<ZoneResolver> zones;
    private final ItemFactory items;
    private final NamespacedKey tableKey;
    private final NamespacedKey readyKey;

    public LootService(Plugin plugin, Supplier<GameConfig> config, Supplier<ZoneResolver> zones, ItemFactory items) {
        this.config = config;
        this.zones = zones;
        this.items = items;
        this.tableKey = new NamespacedKey(plugin, "loot_table");
        this.readyKey = new NamespacedKey(plugin, "loot_ready");
    }

    /** @param table 확률표 이름 또는 {@link #BY_ZONE}. 상자가 아니면 false */
    public boolean mark(Block block, String table) {
        if (!(block.getState() instanceof Container container)
                || container.getInventory().getHolder() instanceof DoubleChest) {
            return false;
        }
        container.getPersistentDataContainer().set(tableKey, PersistentDataType.STRING, table);
        container.getPersistentDataContainer().set(readyKey, PersistentDataType.LONG, 0L);
        return container.update();
    }

    public boolean unmark(Block block) {
        if (!(block.getState() instanceof Container container)
                || !container.getPersistentDataContainer().has(tableKey)) {
            return false;
        }
        container.getPersistentDataContainer().remove(tableKey);
        container.getPersistentDataContainer().remove(readyKey);
        return container.update();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Container container)) {
            return;
        }
        PersistentDataContainer data = container.getPersistentDataContainer();
        LootTable table = tableFor(container, data.get(tableKey, PersistentDataType.STRING));
        if (table == null) {
            return;
        }
        RefillClock clock = new RefillClock(data.getOrDefault(readyKey, PersistentDataType.LONG, 0L));
        if (clock.claim(System.currentTimeMillis(), config.get().refillMillis())) {
            data.set(readyKey, PersistentDataType.LONG, clock.readyAtMillis());
            fill(event.getInventory(), table);
        }
    }

    private LootTable tableFor(Container container, String marker) {
        if (marker == null) {
            return null;
        }
        String id = !marker.equals(BY_ZONE) ? marker
                : zones.get().at(container.getWorld().getName(), container.getX(), container.getZ())
                        .map(zone -> zone.lootTable()).orElse("");
        return config.get().loot().get(id);
    }

    private void fill(Inventory inventory, LootTable table) {
        List<ItemStack> stacks = new ArrayList<>();
        for (LootTable.Drop drop : table.roll(ThreadLocalRandom.current())) {
            stacks.addAll(items.create(drop.item(), drop.amount()));
        }
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) {
            slots.add(i);
        }
        Collections.shuffle(slots, ThreadLocalRandom.current());
        inventory.clear();
        for (int i = 0; i < stacks.size() && i < slots.size(); i++) {
            inventory.setItem(slots.get(i), stacks.get(i));
        }
    }
}
