package zbs.plugin;

import java.io.IOException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import zbs.core.noise.NoiseBus;
import zbs.core.zone.BoxZoneResolver;
import zbs.core.zone.ZoneResolver;
import zbs.plugin.command.ZbsCommand;
import zbs.plugin.config.ConfigException;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.Messages;
import zbs.plugin.death.CorpseService;
import zbs.plugin.hud.Hud;
import zbs.plugin.item.ItemFactory;
import zbs.plugin.loot.LootService;
import zbs.plugin.mod.ModLink;
import zbs.plugin.pack.PackServer;
import zbs.plugin.weapon.WeaponListener;
import zbs.plugin.weapon.WeaponService;
import zbs.plugin.world.MovementNoise;
import zbs.plugin.world.build.SampleMap;
import zbs.plugin.world.WorldGuard;
import zbs.plugin.zombie.ZombieDirector;
import zbs.plugin.zombie.ZombieFactory;
import zbs.plugin.zombie.ZombieListener;

/** 각 기능을 만들어 서로 연결하고, 하나의 틱 작업으로 순서대로 돌린다. */
public final class ZbsPlugin extends JavaPlugin implements Listener {

    private static final double PLAYER_HEAD_FRACTION = 0.25;

    private final NoiseBus noise = new NoiseBus();
    private GameConfig config;
    private ZoneResolver zones;
    private Messages messages;
    private ItemFactory items;
    private WeaponService weapons;
    private ZombieFactory zombieFactory;
    private ZombieDirector zombies;
    private LootService loot;
    private CorpseService corpses;
    private Hud hud;
    private MovementNoise movement;
    private ModLink mod;
    private PackServer pack;

    @Override
    public void onEnable() {
        for (String file : GameConfig.FILES) {
            if (!getDataFolder().toPath().resolve(file).toFile().exists()) {
                saveResource(file, false);
            }
        }
        try {
            apply(GameConfig.load(getDataFolder().toPath()));
        } catch (ConfigException e) {
            getLogger().severe("설정 오류로 시작하지 않음: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        messages = new Messages(config.messages());
        items = new ItemFactory(this, this::config);
        zombieFactory = new ZombieFactory(this);
        zombies = new ZombieDirector(this::config, () -> zones, noise, zombieFactory);
        weapons = new WeaponService(this, this::config, items, noise, messages, this::headFraction);
        loot = new LootService(this, this::config, () -> zones, items);
        corpses = new CorpseService(this, this::config, messages);
        hud = new Hud(this::config, items, weapons, messages, noise);
        movement = new MovementNoise(this::config, noise);

        mod = new ModLink(this, this::config, weapons);

        listen(this, mod, new WeaponListener(weapons, items), new ZombieListener(zombieFactory), loot, corpses, movement,
                new WorldGuard(this::config));
        startPackServer();
        SampleMap.reopen(loot::mark);
        registerCommand("zbs", "서버 관리", new ZbsCommand(this));
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 1, 1);
    }

    @Override
    public void onDisable() {
        if (zombies != null) {
            zombies.removeAll();
        }
        if (corpses != null) {
            corpses.save();
        }
        if (pack != null) {
            pack.close();
        }
    }

    private void tick() {
        long now = Bukkit.getCurrentTick();
        for (Player player : Bukkit.getOnlinePlayers()) {
            weapons.tick(player, now);
            if (now % 10 == 0) {
                movement.sample(player);
            }
            if (now % 2 == 0) {
                hud.update(player, now);
            }
        }
        zombies.tick(now);
        if (now % 20 == 0) {
            corpses.expire();
        }
    }

    /** 전부 유효할 때만 교체한다. 실패하면 예외를 던지고 이전 설정을 그대로 쓴다. */
    public void reloadGameConfig() {
        apply(GameConfig.load(getDataFolder().toPath()));
        messages.replace(config.messages());
        zombies.reconfigure();
        mod.resendGuns();
    }

    private void apply(GameConfig loaded) {
        config = loaded;
        zones = new BoxZoneResolver(loaded.zones());
    }

    private void startPackServer() {
        if (!config.settings().pack().enabled()) {
            return;
        }
        try {
            pack = new PackServer(this, config.settings().pack(), messages);
            listen(pack);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "리소스팩 서버를 열지 못함 (포트 " + config.settings().pack().port()
                    + "). 총기 모델이 보이지 않음.", e);
        }
    }

    private void listen(Listener... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }

    private double headFraction(Entity entity) {
        String type = zombieFactory.typeOf(entity);
        var def = type == null ? null : config.zombies().get(type);
        return def == null ? PLAYER_HEAD_FRACTION : def.spec().headFraction();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        hud.forget(event.getPlayer());
    }

    /** 테스트 구역에서 죽으면 테스트 구역 입구에서 다시 시작한다. */
    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        World world = event.getPlayer().getWorld();
        if (world.getName().equals(SampleMap.WORLD)) {
            event.setRespawnLocation(world.getSpawnLocation());
        }
    }

    public GameConfig config() {
        return config;
    }

    public NoiseBus noise() {
        return noise;
    }

    public ItemFactory items() {
        return items;
    }

    public ZombieDirector zombies() {
        return zombies;
    }

    public LootService loot() {
        return loot;
    }
}
