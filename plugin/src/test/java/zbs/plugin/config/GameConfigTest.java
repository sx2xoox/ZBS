package zbs.plugin.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 배포되는 기본 설정이 그대로 읽히는지, 틀린 값이 어디 있는지 알려주는지 확인한다. */
class GameConfigTest {

    @TempDir
    Path folder;

    @BeforeEach
    void copyDefaults() throws IOException {
        for (String file : GameConfig.FILES) {
            try (var in = getClass().getResourceAsStream("/" + file)) {
                Files.copy(in, folder.resolve(file));
            }
        }
    }

    @Test
    void shippedDefaultsAreValid() {
        GameConfig config = GameConfig.load(folder);
        assertEquals(Set.of("pistol", "shotgun", "smg", "rifle", "marksman"), config.guns().keySet());
        assertEquals(Set.of("walker", "runner", "screamer"), config.zombies().keySet());
        assertEquals(Set.of("tier1", "tier2", "tier3"), config.loot().keySet());
    }

    @Test
    void everyGunDoublesHeadshotDamage() {
        GameConfig.load(folder).guns().values()
                .forEach(gun -> assertEquals(2.0, gun.spec().headshotMultiplier(), gun.name()));
    }

    @Test
    void walkerDiesToOneOrTwoHeadshotsFromAnyGun() {
        GameConfig config = GameConfig.load(folder);
        double health = config.zombies().get("walker").spec().health();
        config.guns().values().forEach(gun -> assertTrue(
                gun.spec().damage() * gun.spec().pellets() * 2 * 2 >= health,
                gun.name()));
    }

    @Test
    void wrongTypeReportsFileAndKey() throws IOException {
        replace("weapons.yml", "damage: 5.5", "damage: 많이");
        assertError("weapons.yml: pistol.damage");
    }

    @Test
    void brokenReferenceReportsFileAndKey() throws IOException {
        replace("loot.yml", "item: crackers", "item: cracker");
        assertError("loot.yml: tables.tier1.entries[0].item");
    }

    @Test
    void outOfRangeValueReportsFileAndKey() throws IOException {
        replace("weapons.yml", "magazine: 12", "magazine: 0");
        assertError("pistol.magazine");
    }

    private void replace(String file, String from, String to) throws IOException {
        Path path = folder.resolve(file);
        String text = Files.readString(path);
        assertTrue(text.contains(from));
        Files.writeString(path, text.replaceFirst(java.util.regex.Pattern.quote(from), to));
    }

    private void assertError(String expected) {
        String message = assertThrows(ConfigException.class, () -> GameConfig.load(folder)).getMessage();
        assertTrue(message.contains(expected), message);
    }
}
