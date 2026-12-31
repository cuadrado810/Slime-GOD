package com.slimegod.client.ui;

import java.util.EnumSet;
import java.util.Set;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.network.LearnSkillPayload;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Arbol de habilidades. Al pulsar una, se despliega su ficha desde la derecha. */
public class SkillsScreen extends Screen {
    private static final ResourceLocation BACKGROUND = SlimeGodMod.id("textures/gui/skills.png");
    private static final ResourceLocation SWORD_ART = SlimeGodMod.id("textures/gui/skill_sword.png");
    private static final ResourceLocation HELMET_ART = SlimeGodMod.id("textures/gui/skill_helmet.png");
    private static final ResourceLocation WEB_ART = SlimeGodMod.id("textures/gui/skill_web.png");
    private static final ResourceLocation CABLE_ART = SlimeGodMod.id("textures/gui/skill_cable.png");
    private static final int W = 320;
    private static final int H = 200;
    private static final int PANEL_W = 150;
    /** Zona con rueda (dibujo, nombre y textos) y boton de aprender. */
    private static final int VIEW_Y = 36, VIEW_H = 104, BUTTON_Y = 167, BUTTON_H = 20;
    /** Ticks que hay que mantener pulsado (3 segundos). */
    private static final int HOLD_TICKS = 60;

    private final SlimeGodEntity slime;
    /** Habilidad cuya ficha se muestra. */
    private SlimeSkill skill = SlimeSkill.SWORD_ASSIMILATION;
    private boolean open;
    /** 0 = ficha escondida, 1 = desplegada. */
    private float slideFrom;
    private long slideStart, holdStart;
    private int scroll, maxScroll;
    private boolean holding;
    private int holdTicks;
    /** Ticks que quedan del efecto de "aprendida". */
    private int celebrate;
    /** Ya se envio al servidor, aunque aun no haya llegado la respuesta. */
    private final Set<SlimeSkill> requested = EnumSet.noneOf(SlimeSkill.class);
    private int left, top;

    SkillsScreen(SlimeGodEntity slime) {
        super(Component.translatable("gui.slimegod.skills"));
        this.slime = slime;
    }

    private static Component text(String key) {
        return Component.translatable("gui.slimegod." + key);
    }

    private boolean hasRequirement() {
        return this.skill.requirement() == null
                || this.minecraft.player.getInventory().contains(new ItemStack(this.skill.requirement()));
    }

    private boolean learned() {
        return this.learned(this.skill);
    }

    private boolean learned(SlimeSkill which) {
        return this.requested.contains(which) || this.slime.hasSkill(which);
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.addRenderableWidget(new SlimeButton(this.left + 18, this.top + 14, 16, 15, Component.literal("<"), -1, false,
                b -> this.minecraft.setScreen(new SlimeScreen(this.slime))));
    }

    /** Ancho del arbol: se encoge mientras entra la ficha. */
    private int treeWidth(float p) {
        return 288 - (int) ((PANEL_W + 2) * p);
    }

    /** Posicion de la ficha ahora mismo (0 a 1), con arranque y frenada suaves. */
    private float slide() {
        float t = Mth.clamp((Util.getMillis() - this.slideStart) / 260.0F, 0.0F, 1.0F);
        float eased = t * t * (3.0F - 2.0F * t);
        return this.slideFrom + ((this.open ? 1.0F : 0.0F) - this.slideFrom) * eased;
    }

    /** Centro de cada habilidad: una al lado de la otra (ninguna pide requisitos). */
    private int nodeX(SlimeSkill which) {
        return this.left + 16 + this.treeWidth(this.slide()) / 2 + (which == SlimeSkill.WEB_CABLE ? 1 : which.ordinal() - 1) * 44;
    }

    /** El cable cuelga de la lanza telababa: va en una segunda fila. */
    private int nodeY(SlimeSkill which) {
        return this.top + (which == SlimeSkill.WEB_CABLE ? 137 : 85);
    }

    /** Habilidad bajo el raton, o null. */
    private SlimeSkill nodeAt(double mouseX, double mouseY) {
        for (SlimeSkill which : SlimeSkill.values()) {
            if (Math.abs(mouseX - this.nodeX(which)) <= 18 && Math.abs(mouseY - this.nodeY(which)) <= 18) {
                return which;
            }
        }
        return null;
    }

    private boolean overButton(double mouseX, double mouseY) {
        double x = mouseX - this.left;
        double y = mouseY - this.top;
        return this.slide() >= 0.999F && x >= 162 && x < 296 && y >= BUTTON_Y && y < BUTTON_Y + BUTTON_H;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            SlimeSkill clicked = this.nodeAt(mouseX, mouseY);
            if (clicked != null) {
                if (!this.open || clicked == this.skill) {   // abrir o cerrar; otra habilidad solo cambia la ficha
                    this.slideFrom = this.slide();
                    this.slideStart = Util.getMillis();
                    this.open = !this.open;
                }
                this.skill = clicked;
                this.scroll = 0;
                this.stopHolding();
                this.play(SoundEvents.SLIME_SQUISH_SMALL, 1.4F);
                return true;
            }
            if (this.overButton(mouseX, mouseY) && !this.learned() && this.hasRequirement()) {
                PacketDistributor.sendToServer(new LearnSkillPayload(this.slime.getId(), this.skill.ordinal()));
                this.requested.add(this.skill);
                this.celebrate = 30;
                this.play(SoundEvents.PLAYER_LEVELUP, 1.0F);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.stopHolding();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.holding && !this.overButton(mouseX, mouseY)) {
            this.stopHolding();
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.open) {
            this.scroll = Mth.clamp(this.scroll - (int) (scrollY * 12), 0, this.maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void stopHolding() {
        this.holding = false;
        this.holdTicks = 0;
    }

    private void play(SoundEvent sound, float pitch) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    @Override
    public void tick() {
        HoldStill.ping(this.slime);
        if (this.celebrate > 0) {
            this.celebrate--;
        }
        if (this.holding) {
            if (this.holdTicks % 10 == 0) {
                this.play(SoundEvents.SLIME_SQUISH_SMALL, 0.8F + this.holdTicks / 60.0F);
            }
            this.holdTicks++;
            if (Util.getMillis() - this.holdStart >= HOLD_TICKS * 50L) {
                PacketDistributor.sendToServer(new LearnSkillPayload(this.slime.getId(), this.skill.ordinal()));
                this.requested.add(this.skill);
                this.celebrate = 30;
                this.play(SoundEvents.PLAYER_LEVELUP, 1.0F);
                this.stopHolding();
            }
        }
        if (this.slime.isRemoved() || this.minecraft.player.distanceToSqr(this.slime) > 144.0D) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        UiDraw.image(g, BACKGROUND, this.left - 16, this.top - 16, 0, 0, W + 32, H + 32, W + 32, H + 32);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        float p = this.slide();
        g.drawCenteredString(this.font, this.title, this.left + 160, this.top + 11, 0xFFFFFFFF);

        // Arbol: de momento una sola habilidad en el centro.
        int treeW = this.treeWidth(p);
        UiDraw.panel(g, this.left + 16, this.top + 32, treeW, 158, 0xF0122E6E, UiDraw.BORDER);
        g.fill(this.nodeX(SlimeSkill.WEB_SHOOTER) - 1, this.nodeY(SlimeSkill.WEB_SHOOTER) + 18,
                this.nodeX(SlimeSkill.WEB_SHOOTER) + 1, this.nodeY(SlimeSkill.WEB_CABLE) - 18, UiDraw.BORDER);
        for (SlimeSkill which : SlimeSkill.values()) {
            int cx = this.nodeX(which);
            int cy = this.nodeY(which);
            boolean active = this.nodeAt(mouseX, mouseY) == which || this.open && this.skill == which;
            int border = this.learned(which) ? 0xFF8CFF9B : active ? 0xFFFFFFFF : UiDraw.BORDER;
            UiDraw.panel(g, cx - 18, cy - 18, 36, 36, active ? 0xFF2A6FE0 : 0xFF1F55B8, border);
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().scale(1.75F, 1.75F, 1.0F);
            g.renderItem(new ItemStack(which == SlimeSkill.WEB_CABLE ? Items.CHAIN
                    : which == SlimeSkill.WEB_SHOOTER ? Items.COBWEB
                    : which == SlimeSkill.ARMOR_ASSIMILATION ? Items.IRON_HELMET : Items.WOODEN_SWORD), -8, -8);
            g.pose().popPose();
        }

        if (p > 0.0F) {
            g.enableScissor(this.left + 16, this.top + 32, this.left + 304, this.top + 190);
            float exact = this.left + 154 + (1.0F - p) * (PANEL_W + 4);
            g.pose().pushPose();
            g.pose().translate(exact - (int) exact, 0.0F, 0.0F);   // parte decimal: se mueve pixel a pixel
            this.renderSheet(g, (int) exact, partialTick);
            g.pose().popPose();
            g.disableScissor();
        }
    }

    /** Ficha de la habilidad. */
    private void renderSheet(GuiGraphics g, int x, float partialTick) {
        UiDraw.panel(g, x, this.top + 32, PANEL_W, 158, 0xF0143C8C, UiDraw.BORDER);

        // Parte que se mueve con la rueda.
        int viewTop = this.top + VIEW_Y;
        g.enableScissor(x + 4, viewTop, x + PANEL_W - 4, viewTop + VIEW_H);
        int y = viewTop - this.scroll;
        UiDraw.image(g, this.skill == SlimeSkill.WEB_CABLE ? CABLE_ART
                : this.skill == SlimeSkill.WEB_SHOOTER ? WEB_ART
                : this.skill == SlimeSkill.ARMOR_ASSIMILATION ? HELMET_ART : SWORD_ART, x + 27, y, 0, 0, 96, 56, 96, 56);
        y += 60;
        y = this.paragraph(g, text("skill." + this.skill.key()), x + 8, y, 0xFFFFFFFF) + 4;
        y = this.paragraph(g, text("skill." + this.skill.key() + ".desc"), x + 8, y, UiDraw.TEXT) + 4;
        y = this.paragraph(g, text("skill." + this.skill.key() + ".warning"), x + 8, y, 0xFFFF8080) + 8;
        y = this.paragraph(g, text("skill.how"), x + 8, y, UiDraw.BORDER) + 2;
        y = this.paragraph(g, text("skill." + this.skill.key() + ".use"), x + 8, y, UiDraw.TEXT);
        g.disableScissor();
        this.maxScroll = Math.max(0, y + this.scroll - viewTop - VIEW_H);

        // Barra que indica que se puede bajar.
        if (this.maxScroll > 0) {
            int thumb = Math.max(12, VIEW_H * VIEW_H / (VIEW_H + this.maxScroll));
            int thumbY = viewTop + (VIEW_H - thumb) * this.scroll / this.maxScroll;
            g.fill(x + PANEL_W - 7, viewTop, x + PANEL_W - 5, viewTop + VIEW_H, 0x60000000);
            g.fill(x + PANEL_W - 7, thumbY, x + PANEL_W - 5, thumbY + thumb, UiDraw.BORDER);
        }

        g.fill(x + 6, this.top + 143, x + PANEL_W - 6, this.top + 144, UiDraw.BORDER);
        g.drawString(this.font, text("skill.requirements"), x + 8, this.top + 147, UiDraw.TEXT);
        if (this.skill.requirement() == null) {
            g.drawString(this.font, text("skill.none"), x + 8, this.top + 156, 0xFF8CFF9B);
        } else {   // objeto que se gasta: verde si lo llevas encima
            ItemStack needed = new ItemStack(this.skill.requirement());
            g.pose().pushPose();
            g.pose().translate(x + 8, this.top + 155, 0);
            g.pose().scale(0.65F, 0.65F, 1.0F);
            g.renderItem(needed, 0, 0);
            g.pose().popPose();
            g.drawString(this.font, needed.getHoverName(), x + 22, this.top + 156,
                    this.learned() || this.hasRequirement() ? 0xFF8CFF9B : 0xFFFF8080);
        }
        this.renderLearnButton(g, x + 8, this.top + BUTTON_Y, partialTick);
    }

    private int paragraph(GuiGraphics g, Component content, int x, int y, int color) {
        for (FormattedCharSequence line : this.font.split(content, PANEL_W - 20)) {
            g.drawString(this.font, line, x, y, color);
            y += 10;
        }
        return y;
    }

    /** Boton que se llena mientras se mantiene pulsado, tiembla y suelta chispas. */
    private void renderLearnButton(GuiGraphics g, int x, int y, float partialTick) {
        int w = PANEL_W - 16;
        float progress = this.holding ? Math.min(1.0F, (Util.getMillis() - this.holdStart) / (HOLD_TICKS * 50.0F)) : 0.0F;
        int shake = this.holding && progress > 0.5F ? (this.holdTicks % 2 == 0 ? 1 : -1) : 0;
        x += shake;
        boolean learned = this.learned();
        UiDraw.panel(g, x, y, w, BUTTON_H, learned ? 0xFF1E8C5A : 0xFF2A6FE0, this.holding ? 0xFFFFFFFF : UiDraw.BORDER);
        if (progress > 0.0F) {
            int filled = (int) ((w - 6) * progress);
            g.fill(x + 3, y + 3, x + 3 + filled, y + BUTTON_H - 3, 0xFF39D6E8);
            g.fill(x + 3, y + 3, x + 3 + filled, y + 6, 0xA0FFFFFF);
            for (int i = 0; i < 6; i++) {   // burbujas que suben desde el borde que avanza
                int rise = (this.holdTicks + i * 5) % 14;
                int bx = x + 3 + filled - (i * 7) % Math.max(1, Math.min(filled, 30));
                g.fill(bx, y + 4 - rise, bx + 2, y + 6 - rise, 0xFFB8F6FF);
            }
        }
        g.drawCenteredString(this.font, text(learned ? "skill.learned" : this.holding ? "skill.hold" : "skill.learn"),
                x + w / 2, y + 6, 0xFFFFFFFF);
        if (this.celebrate > 0) {   // estallido al aprenderla
            float age = 30 - this.celebrate + partialTick;
            for (int i = 0; i < 14; i++) {
                float angle = i * Mth.TWO_PI / 14;
                int sx = x + w / 2 + (int) (Mth.cos(angle) * age * 2.6F);
                int sy = y + BUTTON_H / 2 + (int) (Mth.sin(angle) * age * 1.6F);
                g.fill(sx, sy, sx + 3, sy + 3, i % 2 == 0 ? 0xFFFFFFFF : UiDraw.BORDER);
            }
        }
    }
}
