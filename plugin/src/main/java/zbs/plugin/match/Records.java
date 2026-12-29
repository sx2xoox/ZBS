package zbs.plugin.match;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import zbs.core.match.Career;
import zbs.core.net.ModMessage;

/** 사람마다의 전적을 파일에 남긴다. */
public final class Records {

    /** 한 번에 보내는 사람 수. */
    private static final int SHOWN = 200;

    private final Path file;
    private final Logger logger;
    private final Map<UUID, Career> careers = new HashMap<>();

    public Records(Path file, Logger logger) {
        this.file = file;
        this.logger = logger;
        if (Files.exists(file)) {
            load();
        }
    }

    private void load() {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file.toFile());
            for (String id : yaml.getKeys(false)) {
                ConfigurationSection entry = yaml.getConfigurationSection(id);
                ConfigurationSection guns = entry.getConfigurationSection("guns");
                Map<String, Integer> kills = new HashMap<>();
                if (guns != null) {
                    guns.getKeys(false).forEach(gun -> kills.put(gun, guns.getInt(gun)));
                }
                careers.put(UUID.fromString(id), new Career(entry.getString("name", "?"), entry.getInt("matches"),
                        entry.getInt("wins"), entry.getInt("kills"), entry.getInt("deaths"), entry.getInt("heads"),
                        kills));
            }
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException | NullPointerException e) {
            // 읽지 못한 파일을 새 기록으로 덮어쓰지 않게 옆으로 치운다.
            careers.clear();
            Path aside = file.resolveSibling("records-broken-" + System.currentTimeMillis() + ".yml");
            logger.warning("전적 파일을 읽지 못해 " + aside.getFileName() + "로 옮기고 새로 시작함: " + e.getMessage());
            try {
                Files.move(file, aside);
            } catch (IOException failed) {
                logger.warning("전적 파일을 옮기지 못함: " + failed.getMessage());
            }
        }
    }

    /** 끝난 경기 하나의 성적을 더하고 저장한다. */
    void add(Map<UUID, Career> match) {
        match.forEach((id, career) -> careers.merge(id, career, Career::plus));
        YamlConfiguration yaml = new YamlConfiguration();
        careers.forEach((id, career) -> {
            ConfigurationSection entry = yaml.createSection(id.toString());
            entry.set("name", career.name());
            entry.set("matches", career.matches());
            entry.set("wins", career.wins());
            entry.set("kills", career.kills());
            entry.set("deaths", career.deaths());
            entry.set("heads", career.heads());
            entry.createSection("guns", career.guns());
        });
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        try {
            Files.writeString(fresh, yaml.saveToString());
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.warning("전적을 저장하지 못함: " + e.getMessage());
        }
    }

    /** 앞선 사람부터. */
    ModMessage.Ranking ranking() {
        List<ModMessage.Rank> ranks = careers.values().stream().sorted(Career.ORDER).limit(SHOWN)
                .map(c -> new ModMessage.Rank(c.name(), c.matches(), c.wins(), c.kills(), c.deaths(), c.heads(),
                        c.favorite())).toList();
        return new ModMessage.Ranking(ranks);
    }
}
