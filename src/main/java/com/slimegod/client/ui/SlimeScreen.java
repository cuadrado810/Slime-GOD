package com.slimegod.client.ui;

import net.minecraft.world.entity.ai.attributes.Attributes;
import com.slimegod.network.SettingsPayload;
import net.minecraft.util.Mth;
import com.slimegod.network.AssimilationPayload;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    /** Mini panel "que vas a asimilar" abierto. */
    private boolean choosing;
    /** Boton "Mostrar armadura" de Ajustes. */
    private SlimeButton armorButton;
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

        this.armorButton = null;
        if (this.page == Page.SETTINGS) {
            this.armorButton = this.addRenderableWidget(new SlimeButton(this.left + 80, this.top + 96, 160, 20,
                    this.armorLabel(), -1, false, b -> PacketDistributor.sendToServer(
                            new SettingsPayload(this.slime.getId(), !this.slime.isArmorShown()))));
        }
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

    private Component armorLabel() {
        return text(this.slime.isArmorShown() ? "armor_shown" : "armor_hidden");
    }

    private static Component text(String key) {
        return Component.translatable("gui.slimegod." + key);
    }

    /** Cerebro de perfil: w = celeste, s = surcos. */
    private static final String[] BRAIN = {
            "......wwwwwww.......", "....wwswwwswwww.....", "...wswwswswwwsww....", "..wwwsswwwsswwswww..",
            ".wswwwwsswwwswwwssw.", ".wwsswwwwswsswwwwww.", "wwwwwswwswwwwsswwsww", "wswwwwsswwswwwwsswww",
            "wwsswwwwwswwsswwwwsw", ".wwwwsssswwwwwwssww.", "..wwwwwwwsssssswww..", "....wwwwwwwwwsssss..",
            "..........wwswwsww..", "...........wwwwsw...", "............ww......", "............ww......"};

    /** El slime deshaciendose en cubitos (dibujo del usuario): w = cuerpo, k = ojos. */
    private static final String[] SPLASH = {
            ".......w....", "..ww........", "..w..ww...w.", "...ww.ww..w.", ".wwwwwww.ww.",
            "...wwwwwww..", ".wwwkwwkw..w", "w.wwkwwkwww.", ".wwwwwwwww.w", "w.w.wwwww.w.",
            ".w.wwww.ww.w", "..w.w..ww...", ".....www..w.", "....w......."};

    /** Icono de asimilacion, quieto y centrado en (cx, cy). */
    private void miniSlime(GuiGraphics g, int cx, int cy) {
        int color = this.slime.isUndyed() ? 0xFF7FE8FF : 0xFF000000 | this.slime.getColor();
        int x = cx - SPLASH[0].length();   // cada cuadrito mide 2: el ancho total es el doble
        int y = cy - SPLASH.length;
        for (int row = 0; row < SPLASH.length; row++) {
            for (int col = 0; col < SPLASH[row].length(); col++) {
                char c = SPLASH[row].charAt(col);
                if (c != '.') {
                    g.fill(x + col * 2, y + row * 2, x + col * 2 + 2, y + row * 2 + 2,
                            c == 'k' ? 0xFF000000 : color);
                }
            }
        }
    }

    private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= this.left + x && mouseX < this.left + x + w
                && mouseY >= this.top + y && mouseY < this.top + y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.page == Page.MENU) {
            if (this.choosing) {
                for (int kind = SlimeGodEntity.KIND_WEAPON; kind <= SlimeGodEntity.KIND_HELMET; kind++) {
                    int y = 116 + kind * 28;
                    if (!this.slime.hasSkill(SlimeGodEntity.skillFor(kind))) {
                        continue;
                    }
                    if (this.over(mouseX, mouseY, 198, y, 24, 24)) {
                        this.minecraft.setScreen(new MemoriesScreen(this.slime, kind));
                        return true;
                    }
                    if (this.over(mouseX, mouseY, 94, y, 100, 24)) {
                        PacketDistributor.sendToServer(new AssimilationPayload(this.slime.getId(), kind));
                        this.minecraft.player.displayClientMessage(
                                text(kind == SlimeGodEntity.KIND_HELMET ? "assim.give_helmet" : "assim.give"), true);
                        this.onClose();   // para que puedas darselo
                        return true;
                    }
                }
                if (!this.over(mouseX, mouseY, 80, 76, 160, 100) || this.over(mouseX, mouseY, 224, 80, 12, 12)) {
                    this.choosing = false;
                }
                return true;   // con el mini panel abierto no se pulsa lo de debajo
            }
            if (this.over(mouseX, mouseY, 144, 111, 32, 32)) {
                if (this.slime.getAssimPhase() == SlimeGodEntity.ASSIM_WAITING) {
                    PacketDistributor.sendToServer(new AssimilationPayload(this.slime.getId(), -1));
                } else {
                    this.choosing = true;
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Boton central de asimilacion y su mini panel. */
    private void renderAssimilation(GuiGraphics g, int mouseX, int mouseY) {
        boolean waiting = this.slime.getAssimPhase() == SlimeGodEntity.ASSIM_WAITING;
        boolean hover = !this.choosing && this.over(mouseX, mouseY, 144, 111, 32, 32);
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 200.0F);
        UiDraw.panel(g, this.left + 144, this.top + 111, 32, 32, waiting ? 0xFF1E8C5A : 0xFF2A6FE0,
                hover ? 0xFFFFFFFF : UiDraw.BORDER);
        this.miniSlime(g, this.left + 160, this.top + 127);
        g.pose().popPose();
        if (hover) {
            g.renderTooltip(this.font, text(waiting ? "assim.cancel" : "assim.title"), mouseX, mouseY);
        }
        if (!this.choosing) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);
        UiDraw.panel(g, this.left + 80, this.top + 76, 160, 100, 0xFF143C8C, UiDraw.BORDER);
        g.drawString(this.font, "x", this.left + 227, this.top + 82, UiDraw.TEXT);
        g.drawCenteredString(this.font, text("assim.title"), this.left + 160, this.top + 84, 0xFFFFFFFF);
        g.drawCenteredString(this.font, text("assim.what"), this.left + 160, this.top + 99, UiDraw.TEXT);
        boolean any = false;
        for (int kind = SlimeGodEntity.KIND_WEAPON; kind <= SlimeGodEntity.KIND_HELMET; kind++) {
            if (!this.slime.hasSkill(SlimeGodEntity.skillFor(kind))) {
                continue;
            }
            any = true;
            boolean helmet = kind == SlimeGodEntity.KIND_HELMET;
            int y = 116 + kind * 28;
            UiDraw.panel(g, this.left + 94, this.top + y, 100, 24, 0xFF2A6FE0,
                    this.over(mouseX, mouseY, 94, y, 100, 24) ? 0xFFFFFFFF : UiDraw.BORDER);
            g.renderItem(new ItemStack(helmet ? Items.IRON_HELMET : Items.IRON_SWORD), this.left + 100, this.top + y + 4);
            g.drawCenteredString(this.font, text(helmet ? "assim.armor" : "assim.weapons"),
                    this.left + 154, this.top + y + 8, 0xFFFFFFFF);
            boolean brain = this.over(mouseX, mouseY, 198, y, 24, 24);
            UiDraw.panel(g, this.left + 198, this.top + y, 24, 24, 0xFF143C8C, brain ? 0xFFFFFFFF : UiDraw.BORDER);
            UiDraw.pixels(g, BRAIN, this.left + 200, this.top + y + 4, UiDraw.BORDER, 0xFF1F55B8);
            if (brain) {
                g.renderTooltip(this.font, text("memories"), mouseX, mouseY);
            }
        }
        if (!any) {
            g.drawCenteredString(this.font, text("assim.locked"), this.left + 160, this.top + 130, 0xFFFFB0B0);
        }
        g.pose().popPose();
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
        HoldStill.ping(this.slime);
        if (this.armorButton != null) {
            this.armorButton.setMessage(this.armorLabel());
        }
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

        if (this.page == Page.MENU) {
            this.renderAssimilation(g, mouseX, mouseY);
        }

        if (this.page == Page.STATS) {
            boolean defeated = this.slime.isDefeated();
            float health = defeated ? 0.0F : this.slime.getHealth();
            float max = this.slime.getMaxHealth();
            this.bar(g, 70, "health", health / max, Math.round(health) + " / " + Math.round(max), 0xFFE5484D);
            this.bar(g, 92, "hunger", this.slime.getSyncedHunger() / 100.0F,
                    Math.round(this.slime.getSyncedHunger()) + "%", 0xFFE89B3C);
            this.bar(g, 114, "affection", this.slime.getSyncedAffection() / 100.0F,
                    Math.round(this.slime.getSyncedAffection()) + "%", 0xFFF06BB0);
            // Armadura y dureza reales del slime (el x4 del casco ya esta incluido).
            double armor = this.slime.getAttributeValue(Attributes.ARMOR);
            double toughness = this.slime.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            this.bar(g, 136, "armor_points", (float) (armor / 20.0D), Component.translatable(
                    "gui.slimegod.armor_value", Math.round(armor), Math.round(toughness)).getString(), 0xFFB8C4D8);
        } else if (this.page == Page.SETTINGS) {
            g.drawCenteredString(this.font, text("settings"), this.left + W / 2, this.top + 74, UiDraw.TEXT);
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
