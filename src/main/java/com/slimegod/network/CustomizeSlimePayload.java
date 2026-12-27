package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.manager.SlimeManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: guardar color, color del nucleo y cara. */
public record CustomizeSlimePayload(int entityId, int color, int core, int face) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CustomizeSlimePayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("customize_slime"));

    public static final StreamCodec<ByteBuf, CustomizeSlimePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, CustomizeSlimePayload::entityId,
            ByteBufCodecs.INT, CustomizeSlimePayload::color,
            ByteBufCodecs.INT, CustomizeSlimePayload::core,
            ByteBufCodecs.INT, CustomizeSlimePayload::face,
            CustomizeSlimePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CustomizeSlimePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D) {
                slime.setColor(payload.color());
                slime.setCoreColor(payload.core());
                slime.setFace(payload.face());
                SlimeManager.saveSnapshot(slime);
            }
        });
    }
}
