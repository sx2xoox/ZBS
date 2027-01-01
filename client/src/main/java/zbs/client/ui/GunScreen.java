package zbs.client.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Gun;

/** 사격장에서 쏴 볼 총을 고른다. 경기의 총은 라운드마다 무작위로 나온다. */
public final class GunScreen extends Panel {

    private static final int COLUMNS = 5;
    private static final int STEP_X = 198;
    private static final int STEP_Y = 60;
    private static final int LEFT = -(STEP_X * COLUMNS - 10) / 2;
    private static final int TOP = 148;

    GunScreen() {
        super("총 쏴 보기");
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        if (!state.inLobby()) {
            minecraft.gui.setScreen(null);
            return;
        }
        Sheet.ornaments(g);
        Sheet page = Sheet.page(g);
        page.header("총 쏴 보기", "경기에서는 라운드마다 무작위");
        List<Gun> guns = state.guns();
        for (int i = 0; i < guns.size(); i++) {
            Gun gun = guns.get(i);
            button(page, gun.name(), LEFT + i % COLUMNS * STEP_X, TOP + i / COLUMNS * STEP_Y, 188, 48, 18, false, () -> {
                ZbsClient.send(new ModMessage.TryGun(gun.id()));
                minecraft.gui.setScreen(null);
            });
        }
        button(page, "대기실로", -134, 604, 268, 50, 20, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
    }
}
