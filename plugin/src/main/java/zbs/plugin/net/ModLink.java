package zbs.plugin.net;

import java.io.IOException;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import zbs.core.augment.Augment;
import zbs.core.net.ModMessage;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.SoundCue;

/** 클라이언트 모드와의 연결. */
public final class ModLink implements Listener, PluginMessageListener {

    private final Plugin plugin;
    private final Supplier<GameConfig> config;
    private Consumer<Player> connected = player -> { };
    private BiConsumer<Player, ModMessage> received = (player, message) -> { };

    public ModLink(Plugin plugin, Supplier<GameConfig> config) {
        this.plugin = plugin;
        this.config = config;
        var messenger = plugin.getServer().getMessenger();
        messenger.registerIncomingPluginChannel(plugin, ModMessage.CHANNEL, this);
        messenger.registerOutgoingPluginChannel(plugin, ModMessage.CHANNEL);
    }

    public void listen(Consumer<Player> onConnected, BiConsumer<Player, ModMessage> onReceived) {
        connected = onConnected;
        received = onReceived;
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent event) {
        if (event.getChannel().equals(ModMessage.CHANNEL)) {
            send(event.getPlayer(), new ModMessage.Hello(ModMessage.PROTOCOL));
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        ModMessage message;
        try {
            message = ModMessage.decode(data);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        if (!(message instanceof ModMessage.Hello hello)) {
            received.accept(player, message);
        } else if (hello.protocol() == ModMessage.PROTOCOL) {
            send(player, catalog());
            connected.accept(player);
        }
    }

    public ModMessage.Catalog catalog() {
        GameConfig loaded = config.get();
        List<ModMessage.Gun> guns = loaded.guns().values().stream()
                .map(gun -> new ModMessage.Gun(gun.id(), gun.spec().name(),
                        gun.casing() == null ? "" : gun.casing().getKey().asString(),
                        gun.fire().stream().map(ModLink::cue).toList(),
                        gun.reload().stream().map(c -> new ModMessage.TimedCue(c.at(), cue(c.cue()))).toList()))
                .toList();
        List<ModMessage.Card> cards = loaded.augments().values().stream()
                .map(def -> new ModMessage.Card(def.augment().id(), def.augment().tier(), def.name(), def.effect(),
                        pressed(def.augment()), def.augment() == Augment.DASH
                                ? loaded.tuning().ticks(Augment.DASH, "cooldown") * 50 : 0,
                        switch (def.augment()) {
                            case DASH, DOUBLE_JUMP, WALL_KICK -> loaded.tuning().get(def.augment(), "power");
                            default -> 0;
                        }))
                .toList();
        return new ModMessage.Catalog(guns, cards);
    }

    private static boolean pressed(Augment augment) {
        return switch (augment) {
            case DASH, BARRICADE, JUMP_PAD, SMOKE, FLASHBANG, DECOY -> true;
            default -> false;
        };
    }

    private static ModMessage.Cue cue(SoundCue cue) {
        return new ModMessage.Cue(cue.sound(), cue.volume(), cue.pitch(), cue.jitter());
    }

    public void send(Player player, ModMessage message) {
        player.sendPluginMessage(plugin, ModMessage.CHANNEL, ModMessage.encode(message));
    }
}
