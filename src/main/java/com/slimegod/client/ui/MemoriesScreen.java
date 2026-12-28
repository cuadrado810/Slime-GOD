package com.slimegod.client.ui;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.network.MemoryPayload;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Memorias: las armas asimiladas. Al pulsar una, su ficha sale desde la derecha. */
public class MemoriesScreen extends Screen {
    private static final ResourceLocation BACKGROUND = SlimeGodMod.id("textures/gui/skills.png");
    private static final int W = 320;
    private static final int H = 200;
    private static final int PANEL_W = 150;
    private static final int SLOT = 34;
    private static final int INFO_Y = 104, INFO_H = 60, BUTTON_Y = 167;

    private final SlimeGodEntity slime;
    /** Arma elegida, o -1. */
    private int selected = -1;
    /** Arma que se esta mostrando (se mantiene mientras la ficha se esconde). */
    private ItemStack shown = ItemStack.EMPTY;
    private float slideFrom;
    private long slideStart;
    private boolean open;
    private boolean confirming;
    private int gridScroll, gridMax, infoScroll, infoMax;
    private int left, top;
    private int mouseX, mouseY;

    /** SlimeGodEntity.KIND_WEAPON o KIND_HELMET. */
    private final int kind;

    MemoriesScreen(SlimeGodEntity slime, int kind) {
        super(Component.translatable(kind == SlimeGodEntity.KIND_HELMET
                ? "gui.slimegod.memories.helmets" : "gui.slimegod.memories.weapons"));
        this.kind = kind;
        this.slime = slime;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.slimegod." + key, args);
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.addRenderableWidget(new SlimeButton(this.left + 18, this.top + 14, 16, 15, Component.literal("<"), -1, false,
                b -> this.minecraft.setScreen(new SlimeScreen(this.slime))));
    }

    private float slide() {
        float t = Mth.clamp((Util.getMillis() - this.slideStart) / 260.0F, 0.0F, 1.0F);
        return Mth.lerp(t * t * (3.0F - 2.0F * t), this.slideFrom, this.open ? 1.0F : 0.0F);
    }

    private void setOpen(boolean value) {
        if (this.open != value) {
            this.slideFrom = this.slide();
            this.slideStart = Util.getMillis();
            this.open = value;
        }
    }

    private int treeWidth() {
        return 288 - (int) ((PANEL_W + 2) * this.slide());
    }

    private int columns() {
        return Math.max(1, (this.treeWidth() - 12) / SLOT);
    }

    /** Arma bajo el raton, o -1. */
    private int slotAt(double mouseX, double mouseY) {
        double x = mouseX - this.left - 24;
        double y = mouseY - this.top - 40 + this.gridScroll;
        if (x < 0 || x >= this.columns() * SLOT || mouseY < this.top + 36 || mouseY >= this.top + 186 || y < 0) {
            return -1;
        }
        int index = (int) (y / SLOT) * this.columns() + (int) (x / SLOT);
        return index < this.slime.getMemories(this.kind).size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int slot = this.slotAt(mouseX, mouseY);
            if (slot >= 0) {
                boolean same = slot == this.selected;
                this.selected = same ? -1 : slot;
                this.infoScroll = 0;
                this.confirming = false;
                this.setOpen(!same);
                return true;
            }
            double x = mouseX - this.left;
            double y = mouseY - this.top;
            if (this.selected >= 0 && this.slide() >= 0.999F && y >= BUTTON_Y && y < BUTTON_Y + 20) {
                if (x >= 162 && x < 226) {   // usar, o quitar si ya esta en uso
                    PacketDistributor.sendToServer(new MemoryPayload(this.slime.getId(), this.kind, this.selected, false));
                    this.confirming = false;
                    return true;
                }
                if (x >= 232 && x < 296) {
                    if (this.confirming) {   // segundo clic: borrar de verdad
                        PacketDistributor.sendToServer(new MemoryPayload(this.slime.getId(), this.kind, this.selected, true));
                        this.selected = -1;
                        this.setOpen(false);
                    }
                    this.confirming = !this.confirming;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.selected >= 0 && mouseX >= this.left + 154) {
            this.infoScroll = Mth.clamp(this.infoScroll - (int) (scrollY * 10), 0, this.infoMax);
        } else {
            this.gridScroll = Mth.clamp(this.gridScroll - (int) (scrollY * 12), 0, this.gridMax);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        HoldStill.ping(this.slime);
        if (this.slime.isRemoved() || this.minecraft.player.distanceToSqr(this.slime) > 144.0D) {
            this.onClose();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        UiDraw.image(g, BACKGROUND, this.left - 16, this.top - 16, 0, 0, W + 32, H + 32, W + 32, H + 32);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        g.drawCenteredString(this.font, this.title, this.left + 160, this.top + 11, 0xFFFFFFFF);
        List<ItemStack> memories = this.slime.getMemories(this.kind);
        if (this.selected >= memories.size()) {
            this.selected = -1;
            this.setOpen(false);
        }

        UiDraw.panel(g, this.left + 16, this.top + 32, this.treeWidth(), 158, 0xF0122E6E, UiDraw.BORDER);
        int columns = this.columns();
        this.gridMax = Math.max(0, (memories.size() + columns - 1) / columns * SLOT - 146);
        this.gridScroll = Math.min(this.gridScroll, this.gridMax);
        g.enableScissor(this.left + 18, this.top + 36, this.left + 14 + this.treeWidth(), this.top + 186);
        for (int i = 0; i < memories.size(); i++) {
            int x = this.left + 24 + i % columns * SLOT;
            int y = this.top + 40 + i / columns * SLOT - this.gridScroll;
            int border = i == this.slime.getActiveMemory(this.kind) ? 0xFF8CFF9B : i == this.selected ? 0xFFFFFFFF : UiDraw.BORDER;
            UiDraw.panel(g, x, y, 30, 30, 0xFF1F55B8, border);
            g.renderItem(memories.get(i), x + 7, y + 7);
        }
        g.disableScissor();
        if (memories.isEmpty()) {
            g.drawCenteredString(this.font, text(this.kind == SlimeGodEntity.KIND_HELMET ? "memories.empty_helmets" : "memories.empty"), this.left + 160, this.top + 108, UiDraw.TEXT);
        }

        if (this.selected >= 0) {
            this.shown = memories.get(this.selected);
        }
        float p = this.slide();
        if (p > 0.0F && !this.shown.isEmpty()) {
            float exact = this.left + 154 + (1.0F - p) * (PANEL_W + 4);
            g.enableScissor(this.left + 16, this.top + 32, this.left + 304, this.top + 190);
            g.pose().pushPose();
            g.pose().translate(exact - (int) exact, 0.0F, 0.0F);
            this.renderSheet(g, (int) exact);
            g.pose().popPose();
            g.disableScissor();
        }
    }

    /** Ficha del arma: imagen grande, nombre, todo lo que dice su descripcion y los botones. */
    private void renderSheet(GuiGraphics g, int x) {
        int t = this.top;
        UiDraw.panel(g, x, t + 32, PANEL_W, 158, 0xF0143C8C, UiDraw.BORDER);
        UiDraw.panel(g, x + 8, t + 38, PANEL_W - 16, 50, 0xF0122E6E, UiDraw.BORDER);
        g.pose().pushPose();
        g.pose().translate(x + PANEL_W / 2.0F, t + 63, 0);
        g.pose().scale(2.75F, 2.75F, 1.0F);
        g.renderItem(this.shown, -8, -8);
        g.pose().popPose();

        String name = this.font.plainSubstrByWidth(this.shown.getHoverName().getString(), PANEL_W - 12);
        g.drawCenteredString(this.font, name, x + PANEL_W / 2, t + 92, 0xFFFFFFFF);

        // Lo mismo que al pasar el raton por el arma en el inventario (incluye datos de otros mods).
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, this.shown));
        if (!lines.isEmpty()) {
            lines.remove(0);   // el nombre ya esta arriba
        }
        if (this.shown.isDamageableItem()) {
            lines.add(text("memories.durability", this.shown.getMaxDamage() - this.shown.getDamageValue(),
                    this.shown.getMaxDamage()));
        }
        int viewTop = t + INFO_Y;
        g.enableScissor(x + 4, viewTop, x + PANEL_W - 4, viewTop + INFO_H);
        int y = viewTop - this.infoScroll;
        for (Component line : lines) {
            if (line.getString().isEmpty()) {
                y += 4;
                continue;
            }
            for (FormattedCharSequence part : this.font.split(line, PANEL_W - 20)) {
                g.drawString(this.font, part, x + 8, y, UiDraw.TEXT);
                y += 10;
            }
        }
        g.disableScissor();
        this.infoMax = Math.max(0, y + this.infoScroll - viewTop - INFO_H);
        if (this.infoMax > 0) {
            int thumb = Math.max(10, INFO_H * INFO_H / (INFO_H + this.infoMax));
            int thumbY = viewTop + (INFO_H - thumb) * Math.min(this.infoScroll, this.infoMax) / this.infoMax;
            g.fill(x + PANEL_W - 7, thumbY, x + PANEL_W - 5, thumbY + thumb, UiDraw.BORDER);
        }

        boolean inUse = this.selected == this.slime.getActiveMemory(this.kind);
        // Con el raton encima, "En uso" pasa a decir "Quitar".
        boolean over = this.mouseX >= x + 8 && this.mouseX < x + 72
                && this.mouseY >= this.top + BUTTON_Y && this.mouseY < this.top + BUTTON_Y + 20;
        this.button(g, x + 8, inUse ? 0xFF1E8C5A : 0xFF2A6FE0, text(inUse ? over ? "memories.unequip" : "memories.in_use" : "memories.use"));
        this.button(g, x + 78, this.confirming ? 0xFFC03A3A : 0xFF7A3A6A,
                text(this.confirming ? "memories.sure" : "memories.forget"));
    }

    private void button(GuiGraphics g, int x, int color, Component label) {
        UiDraw.panel(g, x, this.top + BUTTON_Y, 64, 20, color, UiDraw.BORDER);
        g.drawCenteredString(this.font, label, x + 32, this.top + BUTTON_Y + 6, 0xFFFFFFFF);
    }
}
