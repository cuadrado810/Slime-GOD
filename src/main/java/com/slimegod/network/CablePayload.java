package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.manager.CableManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Cliente -> servidor. PLACE: id = slime, extra = mob atado (o -1), a y b = extremos, parentA/B = cable en
 * el que se apoya cada extremo (o -1) y fa/fb = en que punto. REMOVE: id = cable.
 * TOUCH: id = cable, fa = punto, a.x = hundimiento.
 */
public record CablePayload(int action, int id, int extra, float ax, float ay, float az,
                           float bx, float by, float bz, int parentA, float fa, int parentB, float fb)
        implements CustomPacketPayload {
    public static final int PLACE = 0, REMOVE = 1, TOUCH = 2, UNTIE = 3, LASSO = 4, FIX = 5;

    public static final CustomPacketPayload.Type<CablePayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("cable"));

    public static final StreamCodec<ByteBuf, CablePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeInt(p.action);
                buf.writeInt(p.id);
                buf.writeInt(p.extra);
                for (float v : new float[]{p.ax, p.ay, p.az, p.bx, p.by, p.bz}) {
                    buf.writeFloat(v);
                }
                buf.writeInt(p.parentA);
                buf.writeFloat(p.fa);
                buf.writeInt(p.parentB);
                buf.writeFloat(p.fb);
            },
            buf -> new CablePayload(buf.readInt(), buf.readInt(), buf.readInt(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt(),
                    buf.readFloat(), buf.readInt(), buf.readFloat()));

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
                    CableManager.place(player, slime, p);
                }
            } else if (p.action == LASSO) {
                if (player.level().getEntity(p.id) instanceof SlimeGodEntity slime && slime.isOwnedBy(player)) {
                    CableManager.lasso(player, slime, p.extra);
                }
            } else if (p.action == FIX) {
                CableManager.fix(player, p);
            } else if (p.action == UNTIE) {
                if (player.level().getEntity(p.id) instanceof net.minecraft.world.entity.Mob mob
                        && player.distanceTo(mob) <= 16.0F) {
                    CableManager.untie(player, mob);
                }
            } else if (player.level().getEntity(p.id) instanceof WebLineEntity cable) {
                if (p.action == REMOVE) {
                    CableManager.remove(player, cable);
                } else if (p.action == TOUCH) {
                    CableManager.touch(player, cable, p.fa, p.ax);
                }
            }
        });
    }
}
