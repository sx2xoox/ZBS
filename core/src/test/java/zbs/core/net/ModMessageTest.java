package zbs.core.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import zbs.core.net.ModMessage.Gun;
import zbs.core.weapon.RecoilSpec;

class ModMessageTest {

    @Test
    void 모든_메시지가_그대로_되돌아온다() throws IOException {
        Gun gun = new Gun("rifle", true, 3, false, 0.35, new RecoilSpec(1.2, 0.4, 5, 0.7, 0.6));
        for (ModMessage message : List.of(new ModMessage.Hello(1), new ModMessage.Guns(List.of(gun, gun)),
                new ModMessage.Reloading(true), new ModMessage.Aim(false), new ModMessage.Shot(-170.5f, 12.25f))) {
            assertEquals(message, ModMessage.decode(ModMessage.encode(message)));
        }
    }

    @Test
    void 잘못된_입력은_거절한다() {
        byte[] shot = ModMessage.encode(new ModMessage.Shot(0, 0));
        assertThrows(IOException.class, () -> ModMessage.decode(new byte[0]));
        assertThrows(IOException.class, () -> ModMessage.decode(new byte[] {99}));
        assertThrows(IOException.class, () -> ModMessage.decode(Arrays.copyOf(shot, 5)));
        assertThrows(IOException.class,
                () -> ModMessage.decode(ModMessage.encode(new ModMessage.Shot(Float.NaN, 0))));
        assertThrows(IOException.class,
                () -> ModMessage.decode(ModMessage.encode(new ModMessage.Shot(0, Float.NaN))));
        assertThrows(IOException.class, () -> ModMessage.decode(ModMessage.encode(new ModMessage.Shot(0, 200))));
    }
}
