package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: "tengo abierta la interfaz, que no se mueva". */
public record HoldStillPayload(int entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HoldStillPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("hold_still"));

    public static final StreamCodec<ByteBuf, HoldStillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HoldStillPayload::entityId,
            HoldStillPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HoldStillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D) {
                slime.holdStill();
            }
        });
    }
}
