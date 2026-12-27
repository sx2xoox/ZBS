package zbs.client.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GameState;
import zbs.client.ZbsClient;
import zbs.client.ui.Theme.Face;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Gun;

/** 사격장에서 쏴 볼 총을 고른다. 경기의 총은 라운드마다 무작위로 나온다. */
final class GunScreen extends Panel {

    private static final int COLUMNS = 5;
    private static final int CELL_WIDTH = 76;
    private static final int CELL_HEIGHT = 18;
    private static final int GAP = 3;

    GunScreen() {
        super("총 고르기");
    }

    @Override
    void draw(GuiGraphicsExtractor g) {
        GameState state = ZbsClient.state();
        if (!state.inLobby()) {
            minecraft.gui.setScreen(null);
            return;
        }
        List<Gun> guns = state.guns();
        int rows = (guns.size() + COLUMNS - 1) / COLUMNS;
        int w = 24 + COLUMNS * (CELL_WIDTH + GAP) - GAP;
        int h = 26 + 20 + rows * (CELL_HEIGHT + GAP) - GAP;
        int x = (width - w) / 2;
        int y = (height - h) / 2;
        g.fill(x, y, x + w, y + h, Theme.alpha(Theme.IRON, 0.96f));
        g.fill(x, y, x + w, y + 26, Theme.OLIVE);
        Theme.text(g, Face.TITLE, "총 고르기", x + 12, y + 8, Theme.PAPER);
        button(g, "대기실로", x + w - 60, y + 5, 52, 16, false, () -> minecraft.gui.setScreen(new LobbyScreen()));
        for (int i = 0; i < guns.size(); i++) {
            Gun gun = guns.get(i);
            button(g, gun.name(), x + 12 + i % COLUMNS * (CELL_WIDTH + GAP),
                    y + 36 + i / COLUMNS * (CELL_HEIGHT + GAP), CELL_WIDTH, CELL_HEIGHT, false, () -> {
                        ZbsClient.send(new ModMessage.TryGun(gun.id()));
                        minecraft.gui.setScreen(null);
                    });
        }
    }
}
