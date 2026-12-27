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
    private static final int W = 320;
    private static final int H = 200;

    private enum Page { MENU, STATS, SKILLS, CUSTOM, SETTINGS }

    private final SlimeGodEntity slime;
    private Page page = Page.MENU;
    private EditBox nameBox;
    private boolean renaming;
    private int left;
    private int top;

    SlimeScreen(SlimeGodEntity slime) {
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
            this.nameBox = new EditBox(this.font, this.left + 100, this.top + 35, 126, 18, text("rename"));
            this.nameBox.setMaxLength(RenameSlimePayload.MAX_LENGTH);
            this.nameBox.setValue(this.slime.hasCustomName() ? this.slime.getCustomName().getString() : "");
            this.addRenderableWidget(this.nameBox);
            this.setInitialFocus(this.nameBox);
        }
        this.addRenderableWidget(new SlimeButton(this.left + 232, this.top + 35, 22, 22, text("rename"),
                4, true, b -> {
            if (this.renaming) {
                this.confirmName();
            } else {
                this.renaming = true;
                this.rebuildWidgets();
            }
        }));

        if (this.page == Page.MENU) {
            this.menuButton(0, 0, "stats", 0, Page.STATS);
            this.menuButton(1, 0, "skills", 1, Page.SKILLS);
            this.menuButton(0, 1, "custom", 2, Page.CUSTOM);
            this.menuButton(1, 1, "settings", 3, Page.SETTINGS);
        } else {
            this.addRenderableWidget(new SlimeButton(this.left + 120, this.top + 160, 80, 20, text("back"),
                    -1, false, b -> this.show(Page.MENU)));
        }
    }

    private void menuButton(int column, int row, String key, int icon, Page target) {
        this.addRenderableWidget(new SlimeButton(this.left + 24 + column * 140, this.top + 72 + row * 58,
                132, 52, text(key), icon, false, b -> {
            if (target == Page.CUSTOM) {
                this.minecraft.setScreen(new CustomizeScreen(this.slime));
            } else if (target == Page.SKILLS) {
                this.minecraft.setScreen(new SkillsScreen(this.slime));
            } else {
                this.show(target);
            }
        }));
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
        UiDraw.image(g, UiDraw.MENU, this.left - 16, this.top - 16, 0, 0, W + 32, H + 32, W + 32, H + 32);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        // Miniatura de TU slime (con su color y cara), igual que tu personaje en el inventario.
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 100.0F);   // por delante del panel aunque se incline
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, this.left + 26, this.top + 14, this.left + 86,
                this.top + 68, 65, 0.0625F, mouseX, mouseY, this.slime);
        g.pose().popPose();

        if (!this.renaming) {
            Component name = this.slime.hasCustomName() ? this.slime.getCustomName() : text("default_name");
            String shown = this.font.plainSubstrByWidth(name.getString(), 84);
            g.pose().pushPose();
            g.pose().translate(this.left + 166, this.top + 38, 0);
            g.pose().scale(1.5F, 1.5F, 1.0F);   // nombre en grande
            g.drawCenteredString(this.font, shown, 0, 0, UiDraw.TEXT);
            g.pose().popPose();
        }

        if (this.page == Page.STATS) {
            boolean defeated = this.slime.isDefeated();
            float health = defeated ? 0.0F : this.slime.getHealth();
            float max = this.slime.getMaxHealth();
            this.bar(g, 78, "health", health / max, Math.round(health) + " / " + Math.round(max), 0xFFE5484D);
            this.bar(g, 104, "hunger", this.slime.getSyncedHunger() / 100.0F,
                    Math.round(this.slime.getSyncedHunger()) + "%", 0xFFE89B3C);
            this.bar(g, 130, "affection", this.slime.getSyncedAffection() / 100.0F,
                    Math.round(this.slime.getSyncedAffection()) + "%", 0xFFF06BB0);
        } else if (this.page != Page.MENU) {
            String key = this.page == Page.SKILLS ? "skills" : this.page == Page.CUSTOM ? "custom" : "settings";
            g.drawCenteredString(this.font, text(key), this.left + W / 2, this.top + 98, UiDraw.TEXT);
            g.drawCenteredString(this.font, text("soon"), this.left + W / 2, this.top + 122, UiDraw.BORDER);
        }
    }

    private void bar(GuiGraphics g, int y, String key, float ratio, String value, int color) {
        int x = this.left + 34;
        g.drawString(this.font, text(key), x, this.top + y, UiDraw.TEXT);
        g.drawString(this.font, value, this.left + W - 34 - this.font.width(value), this.top + y, UiDraw.TEXT);
        g.fill(x, this.top + y + 11, x + W - 68, this.top + y + 19, 0xFF0B1F4D);
        int filled = Math.round((W - 70) * Math.max(0.0F, Math.min(1.0F, ratio)));
        g.fill(x + 1, this.top + y + 12, x + 1 + filled, this.top + y + 18, color);
    }
}
