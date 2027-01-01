package zbs.plugin;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import zbs.plugin.arena.Arenas;
import zbs.plugin.command.ZbsCommand;
import zbs.plugin.config.ConfigException;
import zbs.plugin.config.GameConfig;
import zbs.plugin.match.Match;
import zbs.plugin.match.Records;
import zbs.plugin.net.ModLink;

/** 증강 라운드 총격전. */
public final class ZbsPlugin extends JavaPlugin implements Listener {

    /** 접속한 뒤 모드가 답하기를 기다리는 시간(틱). */
    private static final int MOD_WAIT = 200;

    /** 예전에 배포한 설정 파일의 SHA-256. 기본 설정을 바꿔 배포할 때 이전 것을 더한다. */
    private static final Set<String> SHIPPED = Set.of(
            // 1.0.0~1.2.0, 1.3.0~1.5.0 config.yml
            "03539530108288840850f659b25bf8cc4e9b9f3cc1d5cd6e1edaa9a2f6a13f21",
            "478832f42cab4a770c0a9264afc0c4796628caa413cfe3fd84d1491ebaf7e5c6",
            // 1.6.0, 1.7.0 config.yml
            "2e34a882b10b8c431ed3eff3d2d09ecbb01cc5c75097f874062fe4adee021cd6",
            // 1.8.0 config.yml
            "e0e70f8b01215e706ac39c2e44bd8bc6d50d7003db0d8837157912690246c6e4",
            // 1.9.0~1.12.0 config.yml
            "527348ade822cb43dd2b3954ded2095c43a344ad472dee6a7f5353c9864c7843",
            // 1.0.0, 1.1.0 weapons.yml
            "20f3ab85ee958ad2041c027f9002ad1a51ad011b50f0f73bdf284e50d994daa4",
            // 1.2.0 weapons.yml
            "4fe3d00252efd6b70d15fadd90c0745f45775b5b677a953e1dbe56ec9600ffba");

    private GameConfig config;
    private Arenas arenas;
    private Match match;
    private ModLink link;

    @Override
    public void onEnable() {
        for (String file : GameConfig.FILES) {
            Path saved = getDataFolder().toPath().resolve(file);
            if (!Files.exists(saved) || untouched(saved)) {
                saveResource(file, true);
            }
        }
        try {
            config = GameConfig.load(getDataFolder().toPath());
        } catch (ConfigException e) {
            getLogger().severe("설정 오류로 시작하지 않음: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        arenas = new Arenas();
        link = new ModLink(this, this::config);
        match = new Match(this, this::config, arenas, link::send,
                new Records(getDataFolder().toPath().resolve("records.yml"), getLogger()));
        link.listen(match::join, match::receive);
        listen(this, link, new Guard(this::match));
        registerCommand("zbs", "경기 관리", new ZbsCommand(this));
        Bukkit.getScheduler().runTaskTimer(this, match::tick, 1, 1);
    }

    /** 예전 판이 만든 그대로인 파일. 서버 주인이 고쳤으면 건드리지 않는다. */
    private static boolean untouched(Path file) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            return SHIPPED.contains(HexFormat.of().formatHex(hash));
        } catch (IOException | NoSuchAlgorithmException e) {
            return false;
        }
    }

    @Override
    public void onDisable() {
        if (match != null) {
            match.close();
        }
    }

    /** 전부 유효할 때만 교체한다. 실패하면 예외를 던지고 이전 설정을 그대로 쓴다. */
    public void reloadGameConfig() {
        config = GameConfig.load(getDataFolder().toPath());
        match.all().forEach(fighter -> link.send(fighter.player(), link.catalog()));
    }

    private void listen(Listener... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }

    @EventHandler
    public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
        event.setSpawnLocation(arenas.lobby());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.joinMessage(null);
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (player.isOnline() && match.fighter(player) == null) {
                player.kick(Component.text("ZBS 런처로 게임을 켜야 접속할 수 있습니다."));
            }
        }, MOD_WAIT);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        event.quitMessage(null);
        match.leave(event.getPlayer());
    }

    public GameConfig config() {
        return config;
    }

    public Arenas arenas() {
        return arenas;
    }

    public Match match() {
        return match;
    }
}
