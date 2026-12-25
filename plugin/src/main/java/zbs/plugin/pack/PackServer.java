package zbs.plugin.pack;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import zbs.plugin.config.Messages;
import zbs.plugin.config.Settings;

/** 플러그인에 든 리소스팩을 직접 내려준다. 별도 호스팅이 필요 없다. */
public final class PackServer implements Listener, AutoCloseable {

    private static final UUID PACK_ID = UUID.fromString("6d2f7b0a-51c4-4b1e-9d0e-2a5b7c1f3e88");

    private final Settings.Pack settings;
    private final Messages messages;
    private final String hash;
    private final HttpServer server;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public PackServer(Plugin plugin, Settings.Pack settings, Messages messages) throws IOException {
        this.settings = settings;
        this.messages = messages;
        byte[] pack;
        try (InputStream in = plugin.getResource("zbs-pack.zip")) {
            pack = in.readAllBytes();
        }
        this.hash = sha1(pack);
        this.server = HttpServer.create(new InetSocketAddress(settings.port()), 0);
        server.setExecutor(workers);
        server.createContext("/" + hash + ".zip", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, pack.length);
                exchange.getResponseBody().write(pack);
            }
        });
        server.start();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(PACK_ID,
                URI.create("http://" + host(player) + ":" + settings.port() + "/" + hash + ".zip"), hash);
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest().packs(info)
                .required(settings.required())
                .prompt(messages.get(settings.required() ? "notice.pack-required" : "notice.pack-prompt"))
                .build());
    }

    private String host(Player player) {
        if (!settings.publicHost().isEmpty()) {
            return settings.publicHost();
        }
        InetSocketAddress typed = player.getVirtualHost();
        String host = typed == null ? "127.0.0.1" : typed.getHostString();
        // SRV 레코드로 접속하면 이름 끝에 점이 붙는다.
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }

    @Override
    public void close() {
        server.stop(0);
        workers.shutdownNow();
    }

    private static String sha1(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
