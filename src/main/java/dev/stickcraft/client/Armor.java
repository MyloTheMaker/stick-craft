package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stickcraft.rig.StickRig;
import dev.stickcraft.rig.V3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;

/** The game's own armor: its textures, on boxes of its shapes, one for every bone, so that sleeves and trousers bend where the limbs do. */
final class Armor {
    private Armor() {}

    /** A box round a bone. u, v: where its part of the texture starts; w, d: how wide and deep it is there, in pixels; from, to: which rows of its length. */
    private static void box(VertexConsumer o, PoseStack.Pose p, int light, int c, V3 top, V3 bottom, V3 front, double half, double deep, int u, int v, int w, int h, int d, double from, double to, boolean mirror, boolean capTop, boolean capBottom) {
        V3 dn = bottom.sub(top).norm(), f = front.sub(dn.mul(front.dot(dn))); f = f.len() < 0.05 ? new V3(1, 0, 0).cross(dn).norm() : f.norm();
        V3 r = f.cross(dn).norm(); // its right, seen from behind, when it hangs down
        if (r.dot(new V3(-1, 0, 0)) < 0 && Math.abs(r.x) > 0.3) r = r.mul(-1);
        V3 R = r.mul(half), F = f.mul(deep);
        V3[] t = {top.add(R).sub(F), top.add(R).add(F), top.sub(R).add(F), top.sub(R).sub(F)}, b = {bottom.add(R).sub(F), bottom.add(R).add(F), bottom.sub(R).add(F), bottom.sub(R).sub(F)};
        V3[] n = {r, f, r.mul(-1), f.mul(-1)};
        double[][] us = {{u, u + d}, {u + d, u + d + w}, {u + d + w, u + d + w + d}, {u + d + w + d, u + 2 * d + 2 * w}}; // right, front, left, back
        double v0 = v + d + h * from, v1 = v + d + h * to;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4, k = mirror && i != 1 && i != 3 ? 2 - i : i; double a = us[k][0], e = us[k][1];
            if (mirror) { double q = a; a = e; e = q; }
            quad(o, p, light, c, n[i], t[i], a, v0, t[j], e, v0, b[j], e, v1, b[i], a, v1);
        }
        if (capTop) quad(o, p, light, c, dn.mul(-1), t[0], u + d, v, t[3], u + d + w, v, t[2], u + d + w, v + d, t[1], u + d, v + d);
        if (capBottom) quad(o, p, light, c, dn, b[0], u + d + w, v, b[3], u + d + 2 * w, v, b[2], u + d + 2 * w, v + d, b[1], u + d + w, v + d);
    }
    private static void quad(VertexConsumer o, PoseStack.Pose p, int light, int c, V3 n, V3 a, double au, double av, V3 b, double bu, double bv, V3 d, double du, double dv, V3 e, double eu, double ev) {
        put(o, p, light, c, n, a, au, av); put(o, p, light, c, n, b, bu, bv); put(o, p, light, c, n, d, du, dv); put(o, p, light, c, n, e, eu, ev);
    }
    private static void put(VertexConsumer o, PoseStack.Pose p, int light, int c, V3 n, V3 a, double u, double v) { o.addVertex(p, (float) a.x, (float) a.y, (float) a.z).setColor(c).setUv((float) u / 64, (float) v / 32).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, (float) n.x, (float) n.y, (float) n.z); }

    /** One piece, with whatever is being drawn with. */
    private static void piece(EquipmentSlot s, VertexConsumer o, PoseStack.Pose p, int light, int c, StickRig r, double w, double R) {
        V3 face = r.face, ahead = new V3(0, 0, 1);
        switch (s) {
            case HEAD -> {
                V3 up = r.up; double k = R * 1.14;
                box(o, p, light, c, r.head.add(up.mul(k)), r.head.sub(up.mul(k)), face, k, k, 0, 0, 8, 8, 8, 0, 1, false, true, true);
                double q = k * 1.09; box(o, p, light, c, r.head.add(up.mul(q)), r.head.sub(up.mul(q)), face, q, q, 32, 0, 8, 8, 8, 0, 1, false, true, true);
            }
            case CHEST -> {
                V3 d = r.hip.sub(r.neck).norm(), top = r.neck.add(d.mul(0.01)), mid = r.chest, low = r.hip.add(d.mul(w * 0.4)); double a = Math.max(0.17, w * 2.6), b = Math.max(0.1, w * 1.75);
                box(o, p, light, c, top, mid, ahead, a, b, 16, 16, 8, 12, 4, 0, 0.5, false, true, false); box(o, p, light, c, mid, low, ahead, a * 0.96, b, 16, 16, 8, 12, 4, 0.5, 1, false, false, true);
                for (int i = 0; i < 2; i++) { V3 sh = r.shoulder[i].add(new V3(i == 0 ? 1 : -1, 0, 0).mul(w * 0.9)), out = r.elbow[i].sub(sh).norm(); double t = w * 1.75; box(o, p, light, c, sh.sub(out.mul(w * 1.1)), r.elbow[i], bend(r.shoulder[i], r.elbow[i], r.hand[i]), t, t, 40, 16, 4, 12, 4, 0, 0.5, i == 0, true, false); box(o, p, light, c, r.elbow[i], r.hand[i], bend(r.shoulder[i], r.elbow[i], r.hand[i]), t * 0.95, t * 0.95, 40, 16, 4, 12, 4, 0.5, 1, i == 0, false, false); }
            }
            case LEGS -> {
                V3 d = r.hip.sub(r.neck).norm(); box(o, p, light, c, r.hip.sub(d.mul(0.2)), r.hip.add(d.mul(w * 0.7)), ahead, Math.max(0.15, w * 2.3), w * 1.55, 16, 16, 8, 12, 4, 0.6, 1, false, false, true);
                legs(o, p, light, c, r, w * 1.5, 0);
            }
            default -> legs(o, p, light, c, r, w * 1.75, w * 1.35);
        }
    }
    private static V3 bend(V3 a, V3 b, V3 c) { V3 m = a.lerp(c, 0.5).sub(b); return m.len() < 0.03 ? new V3(0, 0, 1) : m.norm(); }
    private static void legs(VertexConsumer o, PoseStack.Pose p, int light, int c, StickRig r, double t, double sole) {
        for (int i = 0; i < 2; i++) {
            V3 k = r.knee[i], f = r.foot[i], front = bend(r.hip, k, f).mul(-1);
            box(o, p, light, c, r.hip, k, front, t, t, 0, 16, 4, 12, 4, 0, 0.5, i == 0, false, false);
            box(o, p, light, c, k, f.add(f.sub(k).norm().mul(sole)), front, t * 0.97, t * 0.97, 0, 16, 4, 12, 4, 0.5, 1, i == 0, false, true);
        }
    }

    static void draw(LivingEntity e, PoseStack ps, MultiBufferSource b, StickRig r, double w, double R, int light, float pt) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.CHEST, EquipmentSlot.HEAD}) {
            if (s == EquipmentSlot.HEAD && Extras.headless) continue;
            ItemStack st = e.getItemBySlot(s);
            if (st.isEmpty()) continue;
            if (!(st.getItem() instanceof ArmorItem a) || a.getEquipmentSlot() != s) { if (s == EquipmentSlot.HEAD) hat(e, st, ps, b, r, R, light); else if (s == EquipmentSlot.CHEST && st.is(Items.ELYTRA)) wings(e, st, ps, b, r, light, pt); continue; }
            if (e instanceof net.minecraft.client.player.AbstractClientPlayer q && shaped(q, st, a, s, ps, b, r, R, light)) continue;
            ArmorMaterial m = a.getMaterial().value(); boolean inner = s == EquipmentSlot.LEGS; int dye = st.is(ItemTags.DYEABLE) ? DyedItemColor.getOrDefault(st, 0xFFA06540) | 0xFF000000 : -1;
            for (ArmorMaterial.Layer l : m.layers()) piece(s, b.getBuffer(RenderType.armorCutoutNoCull(ClientHooks.getArmorTexture(e, st, l, inner, s))), ps.last(), light, l.dyeable() ? dye : -1, r, w, R);
            var trim = st.get(DataComponents.TRIM);
            if (trim != null) { TextureAtlasSprite sp = Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET).getSprite(inner ? trim.innerTexture(a.getMaterial()) : trim.outerTexture(a.getMaterial())); piece(s, sp.wrap(b.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal()))), ps.last(), light, -1, r, w, R); }
            if (st.hasFoil()) piece(s, b.getBuffer(RenderType.armorEntityGlint()), ps.last(), light, -1, r, w, R);
        }
    }

    private static net.minecraft.client.model.HumanoidArmorModel<LivingEntity> thin, thick;
    /** Armor from a mod that brings its own model. False if it's the usual boxes, which bend better. */
    private static boolean shaped(net.minecraft.client.player.AbstractClientPlayer e, ItemStack st, ArmorItem a, EquipmentSlot s, PoseStack ps, MultiBufferSource b, StickRig r, double R, int light) {
        if (thin == null) { var k = Minecraft.getInstance().getEntityModels(); thin = new net.minecraft.client.model.HumanoidArmorModel<>(k.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)); thick = new net.minecraft.client.model.HumanoidArmorModel<>(k.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)); }
        var usual = s == EquipmentSlot.LEGS ? thin : thick;
        if (!(GECKO != null && GECKO.isInstance(a)) && ClientHooks.getArmorModel(e, st, s, usual) == usual && painted(e, st, a, s) || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr)) return false;
        for (var l : pr.layers) if (l instanceof net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<?, ?, ?> k) { own(k, pr.getModel(), e, s, ps, b, r, R, light); return true; }
        return false;
    }
    /** Armor that GeckoLib draws: it steps in there by itself. */
    private static final Class<?> GECKO = find("software.bernie.geckolib.animatable.GeoItem");
    static Class<?> find(String n) { try { return Class.forName(n, false, Armor.class.getClassLoader()); } catch (ClassNotFoundException | LinkageError e) { return null; } }
    @SuppressWarnings({"unchecked", "rawtypes", "deprecation"}) private static void own(net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer l, net.minecraft.client.model.PlayerModel<?> m, LivingEntity e, EquipmentSlot s, PoseStack ps, MultiBufferSource b, StickRig r, double R, int light) {
        var on = ((net.minecraft.client.player.AbstractClientPlayer) e).getInventory().armor; ItemStack[] was = on.toArray(ItemStack[]::new); for (int i = 0; i < was.length; i++) if (i != s.getIndex()) on.set(i, ItemStack.EMPTY);
        Extras.pose(m, r, R); ps.pushPose(); Extras.space(ps); var depth = ps.last();
        try { // only this piece: mods step in all over that method, so the whole of it has to run
            l.render(ps, b, light, e, 0, 0, 1, e.tickCount, 0, 0); }
        catch (RuntimeException | LinkageError x) { dev.stickcraft.StickCraft.LOG.debug("Armor that won't bend", x); while (ps.last() != depth && !ps.clear()) ps.popPose(); }
        finally { for (int i = 0; i < was.length; i++) on.set(i, was[i]); }
        ps.popPose(); Extras.reset(m);
    }
    /** Whether there is something on the usual armor picture. Mods that draw armor in their own way often leave it out, or empty. */
    private static boolean painted(LivingEntity e, ItemStack st, ArmorItem a, EquipmentSlot s) {
        for (ArmorMaterial.Layer l : a.getMaterial().value().layers()) {
            var at = ClientHooks.getArmorTexture(e, st, l, s == EquipmentSlot.LEGS, s);
            if (at.getNamespace().equals("minecraft") || PAINTED.computeIfAbsent(at, k -> {
                var f = Minecraft.getInstance().getResourceManager().getResource(k); if (f.isEmpty()) return false;
                try (var in = f.get().open(); var im = com.mojang.blaze3d.platform.NativeImage.read(in)) { int n = 0; for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) if (im.getPixelRGBA(x, y) >>> 24 > 100) n++; return n > 20; } catch (java.io.IOException x) { return false; }
            })) return true;
        }
        return false;
    }
    private static final java.util.Map<net.minecraft.resources.ResourceLocation, Boolean> PAINTED = new java.util.HashMap<>();

    /** Pumpkins, heads, and anything else that can go on one. */
    private static void hat(LivingEntity e, ItemStack s, PoseStack ps, MultiBufferSource b, StickRig r, double R, int light) {
        ps.pushPose();
        V3 u = r.up, f = r.face.sub(u.mul(r.face.dot(u))).norm(), x = u.cross(f).norm(); double k = R * 2.35;
        V3 o = r.head;
        ps.mulPose(new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) u.x, (float) u.y, (float) u.z, 0, (float) f.x, (float) f.y, (float) f.z, 0, (float) o.x, (float) o.y, (float) o.z, 1));
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180)); ps.scale((float) k, (float) k, (float) k);
        Minecraft.getInstance().getItemRenderer().renderStatic(e, s, ItemDisplayContext.HEAD, false, ps, b, e.level(), light, OverlayTexture.NO_OVERLAY, e.getId());
        ps.popPose();
    }

    private static ElytraModel<LivingEntity> elytra;
    private static void wings(LivingEntity e, ItemStack s, PoseStack ps, MultiBufferSource b, StickRig r, int light, float pt) {
        if (elytra == null) elytra = new ElytraModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.ELYTRA));
        ps.pushPose();
        V3 y = r.hip.sub(r.neck).norm(), z = new V3(0, 0, -1); z = z.sub(y.mul(z.dot(y))); z = z.len() < 0.1 ? new V3(0, 1, 0) : z.norm(); V3 x = y.cross(z), o = r.neck;
        ps.mulPose(new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, (float) o.x, (float) o.y, (float) o.z, 1));
        ps.scale(0.9f, 0.9f, 0.9f); ps.translate(0, -8.5f / 16, 0.1f); // measured: on a player that gap is behind the shoulders
        elytra.setupAnim(e, 0, 0, e.tickCount + pt, 0, 0);
        ResourceLocation t = ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");
        elytra.renderToBuffer(ps, ItemRenderer.getArmorFoilBuffer(b, RenderType.armorCutoutNoCull(t), s.hasFoil()), light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    // ---- for the desktop: a flat copy of the texture with its colors worked in

    static java.awt.image.BufferedImage texture(LivingEntity e, EquipmentSlot s) {
        ItemStack st = e.getItemBySlot(s);
        if (!(st.getItem() instanceof ArmorItem a) || a.getEquipmentSlot() != s) return null;
        int dye = st.is(ItemTags.DYEABLE) ? DyedItemColor.getOrDefault(st, 0xFFA06540) : -1; java.awt.image.BufferedImage out = null;
        for (ArmorMaterial.Layer l : a.getMaterial().value().layers()) try (var in = Minecraft.getInstance().getResourceManager().open(ClientHooks.getArmorTexture(e, st, l, s == EquipmentSlot.LEGS, s))) {
            var im = javax.imageio.ImageIO.read(in); if (out == null) out = new java.awt.image.BufferedImage(im.getWidth(), im.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int c = l.dyeable() ? dye : -1;
            for (int y = 0; y < im.getHeight() && y < out.getHeight(); y++) for (int x = 0; x < im.getWidth() && x < out.getWidth(); x++) { int q = im.getRGB(x, y); if (q >>> 24 < 30) continue; out.setRGB(x, y, 0xFF000000 | (q >> 16 & 255) * (c >> 16 & 255) / 255 << 16 | (q >> 8 & 255) * (c >> 8 & 255) / 255 << 8 | (q & 255) * (c & 255) / 255); }
        } catch (java.io.IOException x) { return null; }
        return out;
    }
}
