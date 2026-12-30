package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: el cable se engancha en (x, y, z) o se suelta. */
public record WebPayload(int entityId, boolean attached, float x, float y, float z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WebPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("web"));

    public static final StreamCodec<ByteBuf, WebPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WebPayload::entityId,
            ByteBufCodecs.BOOL, WebPayload::attached,
            ByteBufCodecs.FLOAT, WebPayload::x,
            ByteBufCodecs.FLOAT, WebPayload::y,
            ByteBufCodecs.FLOAT, WebPayload::z,
            WebPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WebPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player)) {
                player.stopFallFlying();   // ni al engancharse ni al soltar se abren los elitros
                slime.setWeb(payload.attached(), new Vec3(payload.x(), payload.y(), payload.z()));
            }
        });
    }
}
