package com.slimegod.client.ui;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.network.CustomizeSlimePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** Personalizacion: color del slime, color del nucleo y cara fija, con vista previa. */
public class CustomizeScreen extends Screen {
    private static final ResourceLocation BACKGROUND = SlimeGodMod.id("textures/gui/custom.png");
    private static final int W = 320;
    private static final int H = 200;
    /** Cuadro de tonos (x, y, ancho, alto) y barra de colores (x, ancho). */
    private static final int SV_X = 152, SV_Y = 52, SV_W = 124, SV_H = 62, HUE_X = 284, HUE_W = 12;
    /** Color morado original del nucleo (solo para colocar el selector). */
    private static final int CORE_PURPLE = 0x9B4DE0;

    private final SlimeGodEntity slime;
    private int color;
    private int core;
    private int face;
    /** 0 = color del slime, 1 = color del nucleo. */
    private int tab;
    private float hue, saturation, value;
    /** 0 = nada, 1 = arrastrando el cuadro, 2 = arrastrando la barra. */
    private int dragging;
    private int savedTicks;
    private int left, top;

    CustomizeScreen(SlimeGodEntity slime) {
        super(Component.translatable("gui.slimegod.custom"));
        this.slime = slime;
        this.color = slime.getColor();
        this.core = slime.getCoreColor();
        this.face = slime.getFace();
        this.readPicker();
    }

    private static Component text(String key) {
        return Component.translatable("gui.slimegod." + key);
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.button(18, 12, 16, 16, Component.literal("<"), () -> this.minecraft.setScreen(new SlimeScreen(this.slime)));
        this.button(146, 32, 78, 15, text("color_slime"), () -> this.selectTab(0));
        this.button(226, 32, 78, 15, text("color_core"), () -> this.selectTab(1));
        this.button(152, 118, 144, 15, text("reset"), () -> {
            if (this.tab == 0) {
                this.color = PetColors.DEFAULT_COLOR;
            } else {
                this.core = -1;
            }
            this.readPicker();
            this.updatePreview();
        });
        // Caras: -1 = automatica (cambia segun como este), 0..4 = siempre esa.
        for (int i = -1; i < 5; i++) {
            int option = i;
            SlimeButton button = this.button(18 + (i + 1) * 24, 162, 22, 22, Component.literal(i < 0 ? "A" : ""), () -> {
                this.face = option;
                this.updatePreview();
            });
            button.setTooltip(Tooltip.create(text(i < 0 ? "face.auto" : "face." + i)));
        }
        this.button(165, 162, 86, 22, text("reset"), () -> {
            this.color = PetColors.DEFAULT_COLOR;
            this.core = -1;
            this.face = -1;
            this.readPicker();
            this.updatePreview();
        });
        this.button(254, 162, 48, 22, text("save"), () -> {
            PacketDistributor.sendToServer(new CustomizeSlimePayload(this.slime.getId(), this.color, this.core, this.face));
            this.savedTicks = 40;
        });
        this.updatePreview();
    }

    private SlimeButton button(int x, int y, int w, int h, Component label, Runnable action) {
        return this.addRenderableWidget(new SlimeButton(this.left + x, this.top + y, w, h, label, -1, false,
                b -> action.run()));
    }

    private void selectTab(int target) {
        this.tab = target;
        this.readPicker();
    }

    /** Coloca el selector en el color actual de la pestana. */
    private void readPicker() {
        int rgb = this.tab == 0 ? this.color : this.core < 0 ? CORE_PURPLE : this.core;
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float max = Math.max(r, Math.max(g, b));
        float range = max - Math.min(r, Math.min(g, b));
        float h = range == 0.0F ? 0.0F
                : max == r ? (g - b) / range : max == g ? (b - r) / range + 2.0F : (r - g) / range + 4.0F;
        this.hue = (h / 6.0F + 1.0F) % 1.0F;
        this.saturation = max == 0.0F ? 0.0F : range / max;
        this.value = max;
    }

    private void updatePreview() {
        this.slime.setPreview(new int[]{this.color, this.core, this.face});
    }

    private static int hsv(float hue, float saturation, float value) {
        return 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.999F), saturation, value);
    }

    private void pick(double mouseX, double mouseY) {
        float x = Mth.clamp((float) (mouseX - this.left - SV_X) / (SV_W - 1), 0.0F, 1.0F);
        float y = Mth.clamp((float) (mouseY - this.top - SV_Y) / (SV_H - 1), 0.0F, 1.0F);
        if (this.dragging == 1) {
            this.saturation = x;
            this.value = 1.0F - y;
        } else {
            this.hue = y;
        }
        int rgb = hsv(this.hue, this.saturation, this.value) & 0xFFFFFF;
        if (this.tab == 0) {
            this.color = rgb;
        } else {
            this.core = rgb;
        }
        this.updatePreview();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mouseX - this.left;
        double y = mouseY - this.top;
        if (button == 0 && y >= SV_Y && y < SV_Y + SV_H) {
            this.dragging = x >= SV_X && x < SV_X + SV_W ? 1 : x >= HUE_X && x < HUE_X + HUE_W ? 2 : 0;
            if (this.dragging != 0) {
                this.pick(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging != 0) {
            this.pick(mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.dragging = 0;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        HoldStill.ping(this.slime);
        if (this.savedTicks > 0) {
            this.savedTicks--;
        }
        if (this.slime.isRemoved() || this.minecraft.player.distanceToSqr(this.slime) > 144.0D) {
            this.onClose();
        }
    }

    /** Al salir se quita la vista previa: el slime se queda con lo guardado. */
    @Override
    public void removed() {
        this.slime.setPreview(null);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        UiDraw.image(g, BACKGROUND, this.left - 16, this.top - 16, 0, 0, W + 32, H + 32, W + 32, H + 32);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int l = this.left;
        int t = this.top;
        g.drawCenteredString(this.font, this.title, l + 160, t + 11, 0xFFFFFFFF);
        g.drawString(this.font, text("face"), l + 20, t + 147, UiDraw.TEXT);
        if (this.savedTicks > 0) {
            g.drawString(this.font, text("saved"), l + 254, t + 147, 0xFF8CFF9B);
        }

        // Pestana activa y cara elegida, marcadas en blanco.
        g.renderOutline(l + (this.tab == 0 ? 146 : 226), t + 32, 78, 15, 0xFFFFFFFF);
        g.renderOutline(l + 18 + (this.face + 1) * 24, t + 162, 22, 22, 0xFFFFFFFF);
        for (int i = 0; i < 5; i++) {
            this.faceIcon(g, i, l + 18 + (i + 1) * 24 + 11, t + 173);
        }

        // Cuadro de tonos y barra de colores.
        for (int x = 0; x < SV_W; x++) {
            g.fillGradient(l + SV_X + x, t + SV_Y, l + SV_X + x + 1, t + SV_Y + SV_H,
                    hsv(this.hue, x / (SV_W - 1.0F), 1.0F), 0xFF000000);
        }
        for (int y = 0; y < SV_H; y++) {
            g.fill(l + HUE_X, t + SV_Y + y, l + HUE_X + HUE_W, t + SV_Y + y + 1, hsv(y / (float) SV_H, 1.0F, 1.0F));
        }
        g.renderOutline(l + SV_X + (int) (this.saturation * (SV_W - 1)) - 3,
                t + SV_Y + (int) ((1.0F - this.value) * (SV_H - 1)) - 3, 7, 7, 0xFFFFFFFF);
        g.renderOutline(l + HUE_X - 2, t + SV_Y + (int) (this.hue * (SV_H - 1)) - 2, HUE_W + 4, 5, 0xFFFFFFFF);

        if (this.tab == 1) {
            int shown = this.core < 0 ? CORE_PURPLE : this.core;
            g.fill(l + 22, t + 37, l + 36, t + 51, 0xFFFFFFFF);
            g.fill(l + 23, t + 38, l + 35, t + 50, 0xFF000000 | shown);
            g.pose().pushPose();
            g.pose().translate(l + 78, t + 130, 0);
            g.pose().scale(0.7F, 0.7F, 1.0F);
            g.drawCenteredString(this.font, text("core_hint"), 0, 0, UiDraw.TEXT);
            g.pose().popPose();
        }

        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 100.0F);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, l + 18, t + 34, l + 138, t + 134,
                140, 0.0625F, mouseX, mouseY, this.slime);
        g.pose().popPose();
    }

    /** Dibujito de cada cara (0 normal, 1 feliz, 2 sonrojado, 3 dormido, 4 enfadado). */
    private void faceIcon(GuiGraphics g, int which, int cx, int cy) {
        // Cada par es (x, y) del lado izquierdo en pixeles de 2x2; el derecho es su reflejo.
        int[][] shape = switch (which) {
            case 1 -> new int[][]{{-3, 0}, {-2, -1}, {-1, 0}};
            case 3 -> new int[][]{{-3, 0}, {-2, 0}};
            case 4 -> new int[][]{{-3, -1}, {-2, 0}, {-3, 1}};
            default -> new int[][]{{-2, -1}, {-2, 0}};
        };
        for (int[] p : shape) {
            g.fill(cx + p[0] * 2, cy + p[1] * 2, cx + p[0] * 2 + 2, cy + p[1] * 2 + 2, 0xFFFFFFFF);
            g.fill(cx - p[0] * 2 - 2, cy + p[1] * 2, cx - p[0] * 2, cy + p[1] * 2 + 2, 0xFFFFFFFF);
        }
        if (which == 2) {
            g.fill(cx - 8, cy + 3, cx - 4, cy + 5, 0xFFF06BB0);
            g.fill(cx + 4, cy + 3, cx + 8, cy + 5, 0xFFF06BB0);
        }
    }
}
