package zbs.plugin.death;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.Messages;

/**
 * 사망한 자리에 소지품이 든 시체를 남긴다. 누구나 열어 가져갈 수 있다.
 *
 * <p>시체 개체는 월드에, 내용물은 corpses.yml에 저장한다. 개체만 남거나 기한이 지난 것은
 * 청크가 열릴 때 치운다.
 */
public final class CorpseService implements Listener {

    private static final int SIZE = 54;

    private final Plugin plugin;
    private final Supplier<GameConfig> config;
    private final Messages messages;
    private final NamespacedKey corpseKey;
    private final File file;
    private final Map<UUID, Corpse> corpses = new HashMap<>();

    public CorpseService(Plugin plugin, Supplier<GameConfig> config, Messages messages) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.corpseKey = new NamespacedKey(plugin, "corpse");
        this.file = new File(plugin.getDataFolder(), "corpses.yml");
        load();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        event.setDroppedExp(0);
        if (event.getKeepInventory()) {
            return;
        }
        List<ItemStack> loot = event.getDrops().stream().filter(s -> s != null && !s.isEmpty()).toList();
        if (loot.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        int minutes = config.get().settings().corpseMinutes();
        Corpse corpse = new Corpse(UUID.randomUUID(), player.getName(),
                System.currentTimeMillis() + minutes * 60_000L);
        // 다른 플러그인이 드랍을 늘려 칸이 모자라면 남는 것은 바닥에 떨어진다.
        List<ItemStack> overflow = new ArrayList<>(corpse.inventory.addItem(loot.toArray(ItemStack[]::new)).values());
        event.getDrops().clear();
        event.getDrops().addAll(overflow);
        corpses.put(corpse.id, corpse);
        Location at = restingPlace(player.getLocation());
        spawn(corpse, player, at);
        save();
        player.sendMessage(messages.get("notice.corpse-self", "x", at.getBlockX(), "y", at.getBlockY(),
                "z", at.getBlockZ(), "minutes", minutes));
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        UUID id = idOf(event.getRightClicked());
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        Corpse corpse = corpses.get(id);
        if (corpse != null) {
            event.getPlayer().openInventory(corpse.inventory);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof Corpse corpse && corpses.containsKey(corpse.id)) {
            if (corpse.inventory.isEmpty()) {
                corpses.remove(corpse.id);
                removeEntities(corpse.id);
            }
            save();
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            UUID id = idOf(entity);
            if (id != null && !corpses.containsKey(id)) {
                entity.remove();
            }
        }
    }

    /** 기한이 지난 시체를 치운다. 1초에 한 번이면 충분하다. */
    public void expire() {
        long now = System.currentTimeMillis();
        List<Corpse> expired = corpses.values().stream().filter(c -> c.expiresAt <= now).toList();
        for (Corpse corpse : expired) {
            corpses.remove(corpse.id);
            List.copyOf(corpse.inventory.getViewers()).forEach(viewer -> viewer.closeInventory());
            removeEntities(corpse.id);
        }
        if (!expired.isEmpty()) {
            save();
        }
    }

    private void spawn(Corpse corpse, Player player, Location at) {
        at.getWorld().spawn(at, Mannequin.class, body -> {
            tag(body, corpse.id);
            body.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            body.setDescription(null);
            body.setPose(Pose.SLEEPING, true);
            body.setInvulnerable(true);
            body.setImmovable(true);
            body.setSilent(true);
            body.setCollidable(false);
        });
        // 누운 몸은 클릭 판정이 거의 없어서 따로 둔다.
        at.getWorld().spawn(at, Interaction.class, box -> {
            tag(box, corpse.id);
            box.setInteractionWidth(1.8f);
            box.setInteractionHeight(0.7f);
            box.setResponsive(true);
        });
    }

    /** 공중이나 허공에서 죽었으면 아래 바닥까지 내린다. */
    private static Location restingPlace(Location death) {
        Location at = death.clone();
        at.setPitch(0);
        int floor = at.getWorld().getMinHeight();
        while (at.getBlockY() > floor && at.clone().subtract(0, 0.1, 0).getBlock().isPassable()) {
            at.setY(Math.ceil(at.getY()) - 1);
        }
        if (at.getBlockY() <= floor) {
            at.setY(Math.max(floor + 1, at.getWorld().getHighestBlockYAt(at) + 1));
        }
        return at;
    }

    private void removeEntities(UUID corpseId) {
        for (var world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntitiesByClasses(Mannequin.class, Interaction.class)) {
                if (corpseId.equals(idOf(entity))) {
                    entity.remove();
                }
            }
        }
    }

    private void tag(Entity entity, UUID id) {
        entity.getPersistentDataContainer().set(corpseKey, PersistentDataType.STRING, id.toString());
    }

    private UUID idOf(Entity entity) {
        String value = entity.getPersistentDataContainer().get(corpseKey, PersistentDataType.STRING);
        return value == null ? null : UUID.fromString(value);
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection entry = yaml.getConfigurationSection(key);
            Corpse corpse = new Corpse(UUID.fromString(key), entry.getString("name"), entry.getLong("expires-at"));
            corpse.inventory.setContents(ItemStack.deserializeItemsFromBytes(
                    Base64.getDecoder().decode(entry.getString("items"))));
            corpses.put(corpse.id, corpse);
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Corpse corpse : corpses.values()) {
            ConfigurationSection entry = yaml.createSection(corpse.id.toString());
            entry.set("name", corpse.name);
            entry.set("expires-at", corpse.expiresAt);
            entry.set("items", Base64.getEncoder().encodeToString(
                    ItemStack.serializeItemsAsBytes(corpse.inventory.getContents())));
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "corpses.yml 저장 실패", e);
        }
    }

    private final class Corpse implements InventoryHolder {
        private final UUID id;
        private final String name;
        private final long expiresAt;
        private final Inventory inventory;

        Corpse(UUID id, String name, long expiresAt) {
            this.id = id;
            this.name = name;
            this.expiresAt = expiresAt;
            this.inventory = Bukkit.createInventory(this, SIZE, messages.get("notice.corpse-title", "name", name));
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
