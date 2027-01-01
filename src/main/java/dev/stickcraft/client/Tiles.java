package dev.stickcraft.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Little pictures to pick from, each with a living stick figure in it. */
final class Tiles {
    private Tiles() {}
    /** middle: which height is in the middle, span: how many blocks fit. */
    static void figure(GuiGraphics g, StickProfile p, StickRig r, double time, int x, int y, int w, int h, double middle, double span, double turn) {
        float s = (float) (h / span); var ps = g.pose();
        g.enableScissor(x, y, x + w, y + h); ps.pushPose(); ps.translate(x + w / 2f, y + h / 2f + middle * s, 120); ps.scale(s, -s, s); ps.mulPose(Axis.YP.rotation((float) turn)); Lighting.setupForEntityInInventory();
        StickDraw.draw(ps, g.bufferSource(), p, r, time, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        g.flush(); ps.popPose(); Lighting.setupFor3DItems(); g.disableScissor();
    }
    static void frame(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean over) { g.fill(x, y, x + w, y + h, on ? 0xB0406A5A : over ? 0xA0505866 : 0x90202430); if (on || over) g.renderOutline(x, y, w, h, on ? 0xFF7CFFB2 : 0xA0FFFFFF); }
    static void label(GuiGraphics g, Font f, String s, int x, int y, int w, int color) {
        float k = Math.min(0.65f, (w - 4f) / f.width(s)); var ps = g.pose(); ps.pushPose(); ps.translate(x + w / 2f - f.width(s) * k / 2, y, 260); ps.scale(k, k, 1); g.drawString(f, s, 0, 0, color); ps.popPose();
    }
}
