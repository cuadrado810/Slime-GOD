package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.manager.CableManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Cliente -> servidor. action PLACE: id = slime, extra = id del mob enganchado (o -1), a y b = extremos.
 * action REMOVE: id = cable. action TOUCH: id = cable, a.x = punto (0 a 1), a.y = hundimiento.
 */
public record CablePayload(int action, int id, int extra, float ax, float ay, float az,
                           float bx, float by, float bz) implements CustomPacketPayload {
    public static final int PLACE = 0, REMOVE = 1, TOUCH = 2;

    public static final CustomPacketPayload.Type<CablePayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("cable"));

    public static final StreamCodec<ByteBuf, CablePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.INT.encode(buf, p.action);
                ByteBufCodecs.INT.encode(buf, p.id);
                ByteBufCodecs.INT.encode(buf, p.extra);
                for (float v : new float[]{p.ax, p.ay, p.az, p.bx, p.by, p.bz}) {
                    buf.writeFloat(v);
                }
            },
            buf -> new CablePayload(ByteBufCodecs.INT.decode(buf), ByteBufCodecs.INT.decode(buf),
                    ByteBufCodecs.INT.decode(buf), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CablePayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (p.action == PLACE) {
                if (player.level().getEntity(p.id) instanceof SlimeGodEntity slime && slime.isOwnedBy(player)) {
                    CableManager.place(player, slime, p.extra, new Vec3(p.ax, p.ay, p.az), new Vec3(p.bx, p.by, p.bz));
                }
            } else if (player.level().getEntity(p.id) instanceof WebLineEntity cable) {
                if (p.action == REMOVE) {
                    CableManager.remove(player, cable);
                } else if (p.action == TOUCH) {
                    CableManager.touch(player, cable, p.ax, p.ay);
                }
            }
        });
    }
}
