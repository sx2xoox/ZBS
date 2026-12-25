package zbs.plugin.hud;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import zbs.core.noise.NoiseBus;
import zbs.core.noise.NoiseEvent;
import zbs.core.noise.NoiseMeter;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.Messages;
import zbs.plugin.item.ItemFactory;
import zbs.plugin.weapon.WeaponService;

/** 액션바 한 줄에 탄약·재장전·소음을 표시한다. 보여줄 것이 없으면 비워 둔다. */
public final class Hud {

    /** 액션바는 클라이언트에서 약 3초 뒤 사라지므로 내용이 같아도 그 전에 다시 보낸다. */
    private static final int REFRESH_TICKS = 30;

    private final Supplier<GameConfig> config;
    private final ItemFactory items;
    private final WeaponService weapons;
    private final Messages messages;
    private final Map<UUID, View> views = new HashMap<>();

    public Hud(Supplier<GameConfig> config, ItemFactory items, WeaponService weapons, Messages messages,
               NoiseBus noise) {
        this.config = config;
        this.items = items;
        this.weapons = weapons;
        this.messages = messages;
        noise.subscribe(this::onNoise);
    }

    public void forget(Player player) {
        views.remove(player.getUniqueId());
    }

    public void update(Player player, long now) {
        if (weapons.showingNotice(player, now)) {
            return;
        }
        View view = view(player.getUniqueId());
        Component line = line(player, view.noise.radius(now), now);
        boolean changed = !line.equals(view.shown);
        if (changed || (now >= view.refreshAt && !line.equals(Component.empty()))) {
            player.sendActionBar(line);
            view.shown = line;
            view.refreshAt = now + REFRESH_TICKS;
        }
    }

    private Component line(Player player, double noiseRadius, long now) {
        Component weapon = weaponPart(player, now);
        Component noise = noiseRadius < 1 ? Component.empty()
                : messages.get(noiseRadius >= config.get().settings().noiseWarnRadius() ? "hud.noise-loud"
                        : "hud.noise", "radius", Math.round(noiseRadius));
        if (weapon.equals(Component.empty())) {
            return noise;
        }
        return noise.equals(Component.empty()) ? weapon
                : Component.textOfChildren(weapon, messages.get("hud.separator"), noise);
    }

    private Component weaponPart(Player player, long now) {
        ItemStack held = player.getInventory().getItemInMainHand();
        GunDef gun = items.gunOf(held);
        if (gun == null) {
            return Component.empty();
        }
        double seconds = weapons.reloadSecondsLeft(player, now);
        if (seconds >= 0) {
            return messages.get("hud.reloading", "seconds", String.format(Locale.ROOT, "%.1f", seconds));
        }
        int loaded = items.rounds(held);
        return messages.get(loaded == 0 ? "hud.empty" : "hud.ammo", "loaded", loaded,
                "reserve", items.count(player.getInventory(), gun.spec().ammoId()));
    }

    private void onNoise(NoiseEvent event) {
        if (event.source() != null && Bukkit.getPlayer(event.source()) != null) {
            view(event.source()).noise.record(event.profile().radius(), Bukkit.getCurrentTick());
        }
    }

    private View view(UUID player) {
        return views.computeIfAbsent(player, id -> new View(new NoiseMeter(config.get().settings().noiseHoldTicks())));
    }

    private static final class View {
        private final NoiseMeter noise;
        private Component shown = Component.empty();
        private long refreshAt;

        View(NoiseMeter noise) {
            this.noise = noise;
        }
    }
}
