package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.client.ui.SlimeScreen;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor -> cliente: "abre la interfaz de este slime". */
public record OpenSlimeScreenPayload(int entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenSlimeScreenPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("open_screen"));

    public static final StreamCodec<ByteBuf, OpenSlimeScreenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenSlimeScreenPayload::entityId,
            OpenSlimeScreenPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenSlimeScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SlimeScreen.open(payload.entityId()));
    }
}
