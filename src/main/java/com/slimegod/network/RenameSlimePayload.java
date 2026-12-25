package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.manager.SlimeManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: cambiar el nombre del slime (el mismo nombre que pone una etiqueta). */
public record RenameSlimePayload(int entityId, String name) implements CustomPacketPayload {
    public static final int MAX_LENGTH = 50;

    public static final CustomPacketPayload.Type<RenameSlimePayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("rename_slime"));

    public static final StreamCodec<ByteBuf, RenameSlimePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameSlimePayload::entityId,
            ByteBufCodecs.stringUtf8(MAX_LENGTH), RenameSlimePayload::name,
            RenameSlimePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** En el servidor: solo el dueno, y estando cerca. Nombre vacio = quitar el nombre. */
    public static void handle(RenameSlimePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D) {
                String name = StringUtil.filterText(payload.name()).trim();
                slime.setCustomName(name.isEmpty() ? null : Component.literal(name));
                SlimeManager.saveSnapshot(slime);
            }
        });
    }
}
