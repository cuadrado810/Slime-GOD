package com.slimegod.client.ui;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.network.RenameSlimePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Interfaz del slime: menu principal, estadisticas y apartados "Proximamente". */
public class SlimeScreen extends Screen {
    private static final int W = 260;
    private static final int H = 150;

    private enum Page { MENU, STATS, SKILLS, CUSTOM, SETTINGS }

    private final SlimeGodEntity slime;
    private Page page = Page.MENU;
    private EditBox nameBox;
    private boolean renaming;
    private int left;
    private int top;

    private SlimeScreen(SlimeGodEntity slime) {
        super(Component.literal("SLIME GOD"));
        this.slime = slime;
    }

    public static void open(int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getEntity(entityId) instanceof SlimeGodEntity slime) {
            minecraft.setScreen(new SlimeScreen(slime));
        }
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.nameBox = null;

        if (this.renaming) {
            this.nameBox = new EditBox(this.font, this.left + 66, this.top + 8, 150, 18, text("rename"));
            this.nameBox.setMaxLength(RenameSlimePayload.MAX_LENGTH);
            this.nameBox.setValue(this.slime.hasCustomName() ? this.slime.getCustomName().getString() : "");
            this.addRenderableWidget(this.nameBox);
            this.setInitialFocus(this.nameBox);
        }
        this.addRenderableWidget(new SlimeButton(this.left + 224, this.top + 10, 14, 14, text("rename"),
                UiDraw.PENCIL, true, b -> {
            if (this.renaming) {
                this.confirmName();
            } else {
                this.renaming = true;
                this.rebuildWidgets();
            }
        }));

        if (this.page == Page.MENU) {
            this.menuButton(0, 0, "stats", UiDraw.BARS, Page.STATS);
            this.menuButton(1, 0, "skills", UiDraw.STAR, Page.SKILLS);
            this.menuButton(0, 1, "custom", UiDraw.PALETTE, Page.CUSTOM);
            this.menuButton(1, 1, "settings", UiDraw.GEAR, Page.SETTINGS);
        } else {
            this.addRenderableWidget(new SlimeButton(this.left + 90, this.top + 122, 80, 20, text("back"),
                    null, false, b -> this.show(Page.MENU)));
        }
    }

    private void menuButton(int column, int row, String key, String[] icon, Page target) {
        this.addRenderableWidget(new SlimeButton(this.left + 8 + column * 124, this.top + 48 + row * 48,
                120, 44, text(key), icon, false, b -> this.show(target)));
    }

    private void show(Page target) {
        this.page = target;
        this.renaming = false;
        this.rebuildWidgets();
    }

    private void confirmName() {
        PacketDistributor.sendToServer(new RenameSlimePayload(this.slime.getId(), this.nameBox.getValue()));
        this.renaming = false;
        this.rebuildWidgets();
    }

    private static Component text(String key) {
        return Component.translatable("gui.slimegod." + key);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.renaming && (keyCode == 257 || keyCode == 335)) {   // Intro
            this.confirmName();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** No pausa el juego: el servidor tiene que recibir el cambio de nombre y los datos en vivo. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (this.slime.isRemoved() || this.minecraft.player.distanceToSqr(this.slime) > 144.0D) {
            this.onClose();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        UiDraw.panel(g, this.left, this.top + 26, W, H - 26, 0xE01F55B8, UiDraw.BORDER);
        UiDraw.panel(g, this.left + 50, this.top + 4, 196, 26, 0xFF143C8C, UiDraw.BORDER);
        // Gotitas decorativas.
        int[][] drops = {{-9, 30, 6}, {-4, 20, 4}, {251, 12, 6}, {262, 22, 5}, {48, -5, 5}};
        for (int[] d : drops) {
            g.fill(this.left + d[0], this.top + d[1], this.left + d[0] + d[2], this.top + d[1] + d[2], UiDraw.BORDER);
        }
        UiDraw.panel(g, this.left + 2, this.top - 2, 54, 46, 0xFF143C8C, UiDraw.BORDER);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        // Miniatura de TU slime (con su color y cara), igual que tu personaje en el inventario.
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, this.left + 4, this.top, this.left + 54,
                this.top + 42, 55, 0.0625F, mouseX, mouseY, this.slime);

        if (!this.renaming) {
            Component name = this.slime.hasCustomName() ? this.slime.getCustomName() : text("default_name");
            String shown = this.font.plainSubstrByWidth(name.getString(), 160);
            g.drawCenteredString(this.font, shown, this.left + 140, this.top + 13, UiDraw.TEXT);
        }

        if (this.page == Page.STATS) {
            boolean defeated = this.slime.isDefeated();
            float health = defeated ? 0.0F : this.slime.getHealth();
            float max = this.slime.getMaxHealth();
            this.bar(g, 52, "health", health / max, Math.round(health) + " / " + Math.round(max), 0xFFE5484D);
            this.bar(g, 76, "hunger", this.slime.getSyncedHunger() / 100.0F,
                    Math.round(this.slime.getSyncedHunger()) + "%", 0xFFE89B3C);
            this.bar(g, 100, "affection", this.slime.getSyncedAffection() / 100.0F,
                    Math.round(this.slime.getSyncedAffection()) + "%", 0xFFF06BB0);
        } else if (this.page != Page.MENU) {
            String key = this.page == Page.SKILLS ? "skills" : this.page == Page.CUSTOM ? "custom" : "settings";
            g.drawCenteredString(this.font, text(key), this.left + W / 2, this.top + 62, UiDraw.TEXT);
            g.drawCenteredString(this.font, text("soon"), this.left + W / 2, this.top + 84, UiDraw.BORDER);
        }
    }

    private void bar(GuiGraphics g, int y, String key, float ratio, String value, int color) {
        int x = this.left + 20;
        g.drawString(this.font, text(key), x, this.top + y, UiDraw.TEXT);
        g.drawString(this.font, value, this.left + W - 20 - this.font.width(value), this.top + y, UiDraw.TEXT);
        g.fill(x, this.top + y + 11, x + W - 40, this.top + y + 19, 0xFF0B1F4D);
        int filled = Math.round((W - 42) * Math.max(0.0F, Math.min(1.0F, ratio)));
        g.fill(x + 1, this.top + y + 12, x + 1 + filled, this.top + y + 18, color);
    }
}
