package com.slimegod.client;

import com.slimegod.SlimeGodMod;
import com.slimegod.network.DismountSlimePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Boton del inventario para bajar al slime de la cabeza.
 * Esta en la esquina superior derecha del inventario (junto al texto "Crafting") y solo se ve
 * mientras el slime va encima de la cabeza.
 *
 * Los iconos estan en assets/slimegod/textures/gui/sprites/ (perch_dismount*.png).
 */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public class PerchButtonHandler {
    /** Posicion y tamano del boton, relativos a la esquina superior izquierda del inventario. */
    private static final int OFFSET_X = 158;
    private static final int OFFSET_Y = 6;
    private static final int WIDTH = 11;
    private static final int HEIGHT = 10;

    private static ImageButton button;

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) {
            return;
        }
        WidgetSprites sprites = new WidgetSprites(
                SlimeGodMod.id("perch_dismount"),
                SlimeGodMod.id("perch_dismount_highlighted"));
        button = new ImageButton(
                screen.getGuiLeft() + OFFSET_X, screen.getGuiTop() + OFFSET_Y, WIDTH, HEIGHT, sprites,
                pressed -> PacketDistributor.sendToServer(new DismountSlimePayload()));
        button.setTooltip(Tooltip.create(Component.translatable("gui.slimegod.dismount_slime")));
        button.visible = false;
        button.active = false;
        event.addListener(button);
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Pre event) {
        if (button == null || !(event.getScreen() instanceof InventoryScreen screen)) {
            return;
        }
        // Se recoloca cada fotograma: el libro de recetas desplaza el inventario al abrirse.
        button.setPosition(screen.getGuiLeft() + OFFSET_X, screen.getGuiTop() + OFFSET_Y);
        boolean perched = hasPerchedSlime();
        button.visible = perched;
        button.active = perched;
    }

    private static boolean hasPerchedSlime() {
        Player player = Minecraft.getInstance().player;
        return player != null && ClientHatState.isWearing(player.getUUID());
    }

    /** Al salir del mundo se olvida quien llevaba el slime puesto. */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHatState.clear();
    }
}
