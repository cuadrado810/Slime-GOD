package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.manager.SlimeManager;
import com.slimegod.skill.SlimeSkill;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: aprender una habilidad. */
public record LearnSkillPayload(int entityId, int skill) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LearnSkillPayload> TYPE =
            new CustomPacketPayload.Type<>(SlimeGodMod.id("learn_skill"));

    public static final StreamCodec<ByteBuf, LearnSkillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LearnSkillPayload::entityId,
            ByteBufCodecs.VAR_INT, LearnSkillPayload::skill,
            LearnSkillPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LearnSkillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof SlimeGodEntity slime
                    && slime.isOwnedBy(player) && slime.distanceToSqr(player) <= 256.0D
                    && payload.skill() >= 0 && payload.skill() < SlimeSkill.values().length) {
                slime.learnWithRequirement(player, SlimeSkill.values()[payload.skill()]);
                SlimeManager.saveSnapshot(slime);
            }
        });
    }
}
