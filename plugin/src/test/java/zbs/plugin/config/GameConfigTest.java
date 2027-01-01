package zbs.plugin.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuned;
import zbs.core.weapon.WeaponClass;

class GameConfigTest {

    private static final Path SHIPPED = Path.of("src/main/resources");

    @Test
    void shipsSevenClassesOfFive() {
        var byType = GameConfig.load(SHIPPED).guns().values().stream()
                .collect(Collectors.groupingBy(gun -> gun.spec().type(), Collectors.counting()));
        assertEquals(WeaponClass.values().length, byType.size());
        byType.forEach((type, count) -> assertEquals(5, count, type.name()));
    }

    /** 모든 총이 모든 증강과 함께 계산된다. */
    @Test
    void everyGunAcceptsEveryAugment() {
        GameConfig config = GameConfig.load(SHIPPED);
        for (GunDef gun : config.guns().values()) {
            assertEquals(gun.spec().type() == WeaponClass.FUN, gun.god() != null, gun.id());
            assertNotNull(Tuned.apply(gun.spec(), gun.god() == null ? null : gun.god().spec(),
                    EnumSet.allOf(Augment.class), true, config.tuning()));
        }
        assertNull(config.guns().get("p9_standard").god());
    }

    /** 헤드샷 배율은 1.7~2배. 다트만 3배다. */
    @Test
    void headshotsStayInRange() {
        GameConfig.load(SHIPPED).guns().values().forEach(gun -> {
            double head = gun.spec().headMultiplier();
            assertTrue(gun.id().equals("fun_dart") ? head == 3 : head >= 1.7 && head <= 2, gun.id());
        });
    }

    @Test
    void cardTextIsFilledIn() {
        var cards = GameConfig.load(SHIPPED).augments();
        cards.values().forEach(card -> assertFalse(card.effect().contains("{"), card.effect()));
        assertEquals("피해 1.6배, 최대 체력 35% 감소", cards.get(Augment.GLASS_CANNON).effect());
        assertEquals("장전이 40% 빨라지고 탄창이 35% 커진다", cards.get(Augment.FAST_RELOAD).effect());
    }

    @Test
    void mistakesNameTheirPlace(@TempDir Path folder) throws IOException {
        for (String file : GameConfig.FILES) {
            Files.writeString(folder.resolve(file), Files.readString(SHIPPED.resolve(file))
                    .replace("magazine: 75", "magazine: 많이"));
        }
        var error = assertThrows(ConfigException.class, () -> GameConfig.load(folder));
        assertTrue(error.getMessage().contains("m9_drum.magazine"), error.getMessage());
    }
}
