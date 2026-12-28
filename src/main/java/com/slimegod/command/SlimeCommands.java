package com.slimegod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.slimegod.SlimeGodMod;
import com.slimegod.manager.SlimeManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandos de SLIME GOD. Solo los puede usar un operador (nivel 2) y todos llevan el nombre del jugador
 * al que afectan (que debe estar conectado):
 *
 *   /slimegod revivir <jugador>                 salta la espera y empieza ya el reagrupamiento
 *   /slimegod reiniciar_habilidades <jugador>   olvida las habilidades (conserva las memorias)
 *   /slimegod vida <jugador> <0-100>            pone la vida al porcentaje indicado (0 = derrotado)
 *   /slimegod hambre <jugador> <0-100>          pone el hambre al porcentaje indicado
 *   /slimegod afecto <jugador> <0-100>          pone el afecto al porcentaje indicado
 */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID)
public class SlimeCommands {

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("slimegod")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("revivir")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .executes(ctx -> report(ctx.getSource(),
                                        SlimeManager.revive(EntityArgument.getPlayer(ctx, "jugador"))))))
                .then(Commands.literal("reiniciar_habilidades")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .executes(ctx -> report(ctx.getSource(),
                                        SlimeManager.resetSkills(EntityArgument.getPlayer(ctx, "jugador"))))))
                .then(Commands.literal("vida")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .then(Commands.argument("porcentaje", IntegerArgumentType.integer(0, 100))
                                        .executes(ctx -> report(ctx.getSource(),
                                                SlimeManager.setHealth(EntityArgument.getPlayer(ctx, "jugador"),
                                                        IntegerArgumentType.getInteger(ctx, "porcentaje")))))))
                .then(Commands.literal("hambre")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .then(Commands.argument("porcentaje", IntegerArgumentType.integer(0, 100))
                                        .executes(ctx -> report(ctx.getSource(),
                                                SlimeManager.setNeed(EntityArgument.getPlayer(ctx, "jugador"), true,
                                                        IntegerArgumentType.getInteger(ctx, "porcentaje")))))))
                .then(Commands.literal("afecto")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .then(Commands.argument("porcentaje", IntegerArgumentType.integer(0, 100))
                                        .executes(ctx -> report(ctx.getSource(),
                                                SlimeManager.setNeed(EntityArgument.getPlayer(ctx, "jugador"), false,
                                                        IntegerArgumentType.getInteger(ctx, "porcentaje"))))))));
    }

    private static int report(CommandSourceStack source, SlimeManager.Result result) {
        if (result.ok()) {
            source.sendSuccess(() -> Component.literal(result.message()), true);
            return 1;
        }
        source.sendFailure(Component.literal(result.message()));
        return 0;
    }
}
