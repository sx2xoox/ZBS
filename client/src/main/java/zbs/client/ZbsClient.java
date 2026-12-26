package zbs.client;

import java.io.IOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zbs.core.net.ModMessage;

/** 서버와 번호를 맞추고 나면 총을 든 동안의 마우스 입력을 맡는다. 다른 서버에서는 아무것도 하지 않는다. */
public final class ZbsClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("zbs");

    private static final GunControl CONTROL = new GunControl(ZbsClient::send);

    public static GunControl control() {
        return CONTROL;
    }

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.clientboundPlay().register(ModPayload.TYPE, ModPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ModPayload.TYPE, ModPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(ModPayload.TYPE, (payload, context) -> {
            try {
                receive(ModMessage.decode(payload.data()), context);
            } catch (IOException | IllegalArgumentException e) {
                LOGGER.warn("서버 메시지를 읽지 못함: {}", e.getMessage());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> CONTROL.disconnect());
        ClientTickEvents.END_CLIENT_TICK.register(CONTROL::tick);
    }

    private static void receive(ModMessage message, ClientPlayNetworking.Context context) {
        switch (message) {
            case ModMessage.Hello hello -> {
                if (hello.protocol() == ModMessage.PROTOCOL) {
                    CONTROL.connect();
                    send(new ModMessage.Hello(ModMessage.PROTOCOL));
                } else {
                    context.player().sendSystemMessage(Component.literal(hello.protocol() > ModMessage.PROTOCOL
                            ? "ZBS 모드가 서버보다 오래됨. 게임을 껐다가 런처로 다시 실행."
                            : "ZBS 서버가 모드보다 오래됨. 서버 파일 업데이트 필요."));
                }
            }
            case ModMessage.Guns guns -> CONTROL.guns(guns.guns());
            case ModMessage.Reloading reloading -> CONTROL.reloading(reloading.active());
            default -> {
            }
        }
    }

    private static void send(ModMessage message) {
        ClientPlayNetworking.send(new ModPayload(ModMessage.encode(message)));
    }
}
