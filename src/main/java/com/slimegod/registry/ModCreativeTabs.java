package com.slimegod.registry;

import com.slimegod.SlimeGodMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SlimeGodMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.slimegod"))
                    .icon(() -> ModItems.SUMMON_ORB.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SUMMON_ORB.get());
                        output.accept(ModItems.PLAY_BALL.get());
                    })
                    .build());
}
