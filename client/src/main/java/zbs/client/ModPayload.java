package zbs.client;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import zbs.core.net.ModMessage;

/** 서버와 주고받는 바이트 묶음. 내용은 {@link ModMessage}가 해석한다. */
record ModPayload(byte[] data) implements CustomPacketPayload {

    static final Type<ModPayload> TYPE = new Type<>(Identifier.parse(ModMessage.CHANNEL));
    static final StreamCodec<RegistryFriendlyByteBuf, ModPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data), buffer -> {
                byte[] data = new byte[buffer.readableBytes()];
                buffer.readBytes(data);
                return new ModPayload(data);
            });

    @Override
    public Type<ModPayload> type() {
        return TYPE;
    }
}
