package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Mensaje del cliente al servidor: "bajame el slime de la cabeza".
 * Lo envia el boton del inventario. No lleva datos: el servidor ya sabe quien lo envia.
 */
public record DismountSlimePayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DismountSlimePayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("dismount_slime"));

    public static final StreamCodec<ByteBuf, DismountSlimePayload> STREAM_CODEC =
            StreamCodec.unit(new DismountSlimePayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Se ejecuta en el servidor. Comprueba que el slime sea del jugador antes de bajarlo. */
    public static void handle(DismountSlimePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                SlimeGodEntity slime = SlimeGodEntity.findPerchedSlime(player);
                if (slime != null) {
                    slime.stopPerch();
                }
            }
        });
    }
}
