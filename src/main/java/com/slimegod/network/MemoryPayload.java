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

/** Cliente -> servidor: usar (forget = false) u olvidar un arma de las memorias. */
public record MemoryPayload(int entityId, int kind, int index, boolean forget) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MemoryPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("memory"));

    public static final StreamCodec<ByteBuf, MemoryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MemoryPayload::entityId,
            ByteBufCodecs.VAR_INT, MemoryPayload::kind,
            ByteBufCodecs.VAR_INT, MemoryPayload::index,
            ByteBufCodecs.BOOL, MemoryPayload::forget,
            MemoryPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MemoryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D && !slime.isDefeated()
                    && payload.kind() >= 0 && payload.kind() <= SlimeGodEntity.KIND_HELMET) {
                if (payload.forget()) {
                    slime.forgetMemory(payload.kind(), payload.index());
                } else {
                    slime.useMemory(payload.kind(), payload.index());
                }
                SlimeManager.saveSnapshot(slime);
            }
        });
    }
}
