package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: empezar (kind = tipo) o cancelar (kind = -1) la asimilacion. */
public record AssimilationPayload(int entityId, int kind) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AssimilationPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("assimilation"));

    public static final StreamCodec<ByteBuf, AssimilationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AssimilationPayload::entityId,
            ByteBufCodecs.INT, AssimilationPayload::kind,
            AssimilationPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AssimilationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D) {
                slime.toggleAssimilation(payload.kind());
            }
        });
    }
}
