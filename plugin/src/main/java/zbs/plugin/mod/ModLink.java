package zbs.plugin.mod;

import java.io.IOException;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import zbs.core.net.ModMessage;
import zbs.core.weapon.WeaponSpec.FireMode;
import zbs.core.weapon.WeaponSpec.ReloadStyle;
import zbs.plugin.config.GameConfig;
import zbs.plugin.weapon.WeaponService;

/** 클라이언트 모드와의 연결. 모드가 없는 접속은 이 채널을 등록하지 않으므로 바닐라 조작으로 남는다. */
public final class ModLink implements Listener, PluginMessageListener {

    private final Plugin plugin;
    private final Supplier<GameConfig> config;
    private final WeaponService weapons;

    public ModLink(Plugin plugin, Supplier<GameConfig> config, WeaponService weapons) {
        this.plugin = plugin;
        this.config = config;
        this.weapons = weapons;
        var messenger = plugin.getServer().getMessenger();
        messenger.registerIncomingPluginChannel(plugin, ModMessage.CHANNEL, this);
        messenger.registerOutgoingPluginChannel(plugin, ModMessage.CHANNEL);
        weapons.onReloadChange((player, active) -> send(player, new ModMessage.Reloading(active)));
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent event) {
        if (event.getChannel().equals(ModMessage.CHANNEL)) {
            send(event.getPlayer(), new ModMessage.Hello(ModMessage.PROTOCOL));
            send(event.getPlayer(), guns());
        }
    }

    /** 설정을 다시 읽은 뒤 총기 수치를 새로 알린다. */
    public void resendGuns() {
        ModMessage.Guns guns = guns();
        Bukkit.getOnlinePlayers().stream()
                .filter(player -> player.getListeningPluginChannels().contains(ModMessage.CHANNEL))
                .forEach(player -> send(player, guns));
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        ModMessage message;
        try {
            message = ModMessage.decode(data);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        switch (message) {
            case ModMessage.Hello hello when hello.protocol() == ModMessage.PROTOCOL -> {
                weapons.useMod(player);
                plugin.getLogger().info(player.getName() + " 모드 연결됨");
            }
            case ModMessage.Aim aim -> weapons.aim(player, aim.active());
            case ModMessage.Shot shot -> weapons.requestShot(player, shot);
            default -> {
            }
        }
    }

    private ModMessage.Guns guns() {
        return new ModMessage.Guns(config.get().guns().values().stream()
                .map(gun -> new ModMessage.Gun(gun.spec().id(), gun.spec().fireMode() == FireMode.AUTO,
                        gun.spec().fireIntervalTicks(), gun.spec().reloadStyle() == ReloadStyle.SINGLE,
                        gun.aimSlow(), gun.spec().recoil()))
                .toList());
    }

    private void send(Player player, ModMessage message) {
        player.sendPluginMessage(plugin, ModMessage.CHANNEL, ModMessage.encode(message));
    }
}
