package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.client.ClientHatState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * Servidor -> clientes: "este jugador lleva (o ya no lleva) el slime como gorro, y de este color".
 * Los clientes lo usan para dibujar el slime en la cabeza y para mostrar el boton del inventario.
 */
public record HatSyncPayload(UUID player, boolean worn, int color, int face, ItemStack helmet) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HatSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("hat_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HatSyncPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, HatSyncPayload::player,
            ByteBufCodecs.BOOL, HatSyncPayload::worn,
            ByteBufCodecs.INT, HatSyncPayload::color,
            ByteBufCodecs.INT, HatSyncPayload::face,
            ItemStack.OPTIONAL_STREAM_CODEC, HatSyncPayload::helmet,
            HatSyncPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Se ejecuta en el cliente. */
    public static void handle(HatSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHatState.set(payload.player(), payload.worn(), payload.color(), payload.face(),
                payload.helmet()));
    }
}
