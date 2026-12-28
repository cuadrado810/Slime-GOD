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

/** Cliente -> servidor: ajustes del slime. */
public record SettingsPayload(int entityId, boolean showArmor) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SettingsPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("settings"));

    public static final StreamCodec<ByteBuf, SettingsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SettingsPayload::entityId,
            ByteBufCodecs.BOOL, SettingsPayload::showArmor,
            SettingsPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SettingsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D) {
                slime.setArmorShown(payload.showArmor());
                SlimeManager.saveSnapshot(slime);
            }
        });
    }
}
