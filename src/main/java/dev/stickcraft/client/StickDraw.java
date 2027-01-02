package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import dev.stickcraft.rig.V3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Turns a solved figure into round shapes. In body space: x = its left, y = up, z = forwards. */
final class StickDraw implements dev.stickcraft.rig.Decor.Pen {
    static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SIDES = 10;

    private final VertexConsumer out;
    private final PoseStack.Pose pose;
    private final int light, overlay;
    private final boolean round;
    /** Towards whoever is looking. */
    private final V3 eye;
    private final boolean flat;
    private int color, from, to; private boolean fade, stripes;
    /** 0: all of it, 1: no head (you look out of it), 2: only the arms. */
    static int only;

    private StickDraw(PoseStack ps, MultiBufferSource b, int light, int overlay, boolean round) {
        boolean shade = Theirs.shaders(); three = shade && Smooth.TYPE != null; out = b.getBuffer(three ? Smooth.TYPE : RenderType.entityCutoutNoCull(WHITE)); pose = ps.last(); this.light = light; this.overlay = overlay;
        Matrix4f inv = new Matrix4f(pose.pose()).invert();
        flat = new Vector3f(pose.pose().m00(), pose.pose().m01(), pose.pose().m02()).length() > 6; // in a menu: seen straight on
        this.round = round || !flat && shade;
        Vector3f q = flat ? inv.transformDirection(new Vector3f(0, 0, 1)) : inv.transformPosition(new Vector3f());
        eye = new V3(q.x, q.y, q.z);
    }
    private V3 towards(V3 at) { return flat ? eye.norm() : eye.sub(at).norm(); }

    private void vertex(V3 v, V3 n, int c) {
        V3 m = round ? n : new V3(0, 1, 0); // one even color, as drawn
        out.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(0xFF000000 | c).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, (float) m.x, (float) m.y, (float) m.z);
    }
    private final boolean three;
    private void quad(V3 a, V3 b, V3 c, V3 d, V3 na, V3 nb, V3 nc, V3 nd) { four(a, na, color, b, nb, color, c, nc, color, d, nd, color); }
    private void four(V3 a, V3 na, int ca, V3 b, V3 nb, int cb, V3 c, V3 nc, int cc, V3 d, V3 nd, int cd) { vertex(a, na, ca); vertex(b, nb, cb); vertex(c, nc, cc); if (three) { vertex(c, nc, cc); vertex(d, nd, cd); vertex(a, na, ca); } else vertex(d, nd, cd); }
    /** The same paint as the game's entities, in triangles: shader packs work out how flat things are themselves when they get squares. */
    private static final class Smooth extends RenderType {
        private Smooth() { super("", null, null, 0, false, false, null, null); }
        static final RenderType TYPE = make();
        private static RenderType make() {
            try {
                return create("stickcraft_smooth", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY, com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES, 1536, true, false,
                    CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER).setTextureState(new TextureStateShard(WHITE, false, false)).setTransparencyState(NO_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(true));
            } catch (RuntimeException | LinkageError e) { return null; }
        }
    }
    @Override public void sheet(V3 a, V3 b, V3 c, V3 d) { V3 n = b.sub(a).cross(c.sub(a)).norm(); quad(a, b, c, d, n, n, n, n); }

    private static V3 across(V3 d) { return (Math.abs(d.y) < 0.9 ? new V3(0, 1, 0) : new V3(1, 0, 0)).cross(d).norm(); }

    /** A round tube with round ends; r0 to r1 thick. */
    private void tube(V3[] p, double r0, double r1) {
        V3 side = null; V3[] ring = null, rn = null; int was = color;
        for (int i = 0; i < p.length; i++) {
            V3 d = p[Math.min(i + 1, p.length - 1)].sub(p[Math.max(0, i - 1)]).norm();
            side = side == null ? across(d) : side.sub(d.mul(side.dot(d))).norm();
            V3 up = d.cross(side);
            double t = i / (p.length - 1.0), r = r0 + (r1 - r0) * t;
            int c = fade ? blend(from, to, (t - 0.45) / 0.45) : was; if (stripes) c = color = i / 2 % 2 == 0 ? from : to;
            V3[] now = new V3[SIDES], nn = new V3[SIDES];
            for (int k = 0; k < SIDES; k++) { double a = k * 2 * Math.PI / SIDES; nn[k] = side.mul(Math.cos(a)).add(up.mul(Math.sin(a))); now[k] = p[i].add(nn[k].mul(r)); }
            if (ring != null) for (int k = 0; k < SIDES; k++) { int j = (k + 1) % SIDES; four(ring[k], rn[k], color, ring[j], rn[j], color, now[j], nn[j], c, now[k], nn[k], c); }
            color = c;
            if (i == 0 || i == p.length - 1) ball(p[i], r, 6, 8);
            ring = now; rn = nn;
        }
        color = was;
    }
    static int blend(int a, int b, double t) { t = Math.max(0, Math.min(1, t)); int o = 0; for (int s = 16; s >= 0; s -= 8) o |= (int) ((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s; return o; }

    // ---- for everything in Decor
    @Override public void color(int rgb) { color = rgb; }
    @Override public void tube(double r0, double r1, V3... p) { if (p.length == 2) p = new V3[]{p[0], p[0].lerp(p[1], 0.5), p[1]}; tube(p, r0, r1); }
    @Override public void oval(V3 c, V3 a, V3 b, V3 d) {
        double la = 1 / Math.max(1e-6, a.dot(a)), lb = 1 / Math.max(1e-6, b.dot(b)), ld = 1 / Math.max(1e-6, d.dot(d));
        for (int i = 0; i < 8; i++) for (int k = 0; k < 12; k++) { V3[] v = {dir(i, k, 8, 12), dir(i, k + 1, 8, 12), dir(i + 1, k + 1, 8, 12), dir(i + 1, k, 8, 12)}; V3[] at = new V3[4], nn = new V3[4]; for (int z = 0; z < 4; z++) { V3 q = v[z]; at[z] = c.add(a.mul(q.x)).add(b.mul(q.y)).add(d.mul(q.z)); nn[z] = a.mul(q.x * la).add(b.mul(q.y * lb)).add(d.mul(q.z * ld)).norm(); } quad(at[0], at[1], at[2], at[3], nn[0], nn[1], nn[2], nn[3]); }
    }
    @Override public void lathe(V3 c, V3 up, V3 side, double size, double... v) {
        V3 f = side.cross(up); int n = 18;
        for (int i = 0; i + 3 < v.length; i += 2) for (int k = 0; k < n; k++) {
            double a = 2 * Math.PI * k / n, b = 2 * Math.PI * (k + 1) / n; V3 na = side.mul(Math.cos(a)).add(f.mul(Math.sin(a))), nb = side.mul(Math.cos(b)).add(f.mul(Math.sin(b))), lo = c.add(up.mul(v[i] * size)), hi = c.add(up.mul(v[i + 2] * size));
            quad(lo.add(na.mul(v[i + 1] * size)), lo.add(nb.mul(v[i + 1] * size)), hi.add(nb.mul(v[i + 3] * size)), hi.add(na.mul(v[i + 3] * size)), na, nb, nb, na);
        }
    }
    @Override public void under(boolean on) {}

    private interface Shape { V3 at(V3 dir); }
    private void ball(V3 c, double r, int rows, int cols) { blob(rows, cols, d -> c.add(d.mul(r))); }
    private void blob(int rows, int cols, Shape s) {
        for (int i = 0; i < rows; i++) for (int k = 0; k < cols; k++) {
            V3 a = dir(i, k, rows, cols), b = dir(i, k + 1, rows, cols), c = dir(i + 1, k + 1, rows, cols), d = dir(i + 1, k, rows, cols);
            quad(s.at(a), s.at(b), s.at(c), s.at(d), a, b, c, d);
        }
    }
    private static V3 dir(int i, int k, int rows, int cols) { double a = Math.PI * i / rows, b = 2 * Math.PI * k / cols; return new V3(Math.sin(a) * Math.cos(b), Math.cos(a), Math.sin(a) * Math.sin(b)); }

    // ---- the head's own directions
    private V3 hc, hu, hf, hr; private double R;
    /** In head sizes: right, up, forwards. */
    private double hs = 1;
    private V3 h(double x, double y, double z) { if (hs != 1) { x *= hs; z *= hs; y = 0.45 + (y - 0.45) * hs; } return hc.add(hr.mul(x * R)).add(hu.mul(y * R)).add(hf.mul(z * R)); }
    private V3[] ring(double y, double r, double tilt, int n) { V3[] o = new V3[n + 1]; for (int i = 0; i <= n; i++) { double a = 2 * Math.PI * i / n; o[i] = h(Math.cos(a) * r, y + Math.sin(a) * tilt, Math.sin(a) * r); } return o; }
    /** Turned on a lathe round the head's axis: height, radius, height, radius... */
    private void lathe(double... v) {
        int n = 18;
        for (int i = 0; i + 3 < v.length; i += 2) for (int k = 0; k < n; k++) {
            double a = 2 * Math.PI * k / n, b = 2 * Math.PI * (k + 1) / n;
            V3 na = hr.mul(Math.cos(a)).add(hf.mul(Math.sin(a))), nb = hr.mul(Math.cos(b)).add(hf.mul(Math.sin(b)));
            quad(h(Math.cos(a) * v[i + 1], v[i], Math.sin(a) * v[i + 1]), h(Math.cos(b) * v[i + 1], v[i], Math.sin(b) * v[i + 1]), h(Math.cos(b) * v[i + 3], v[i + 2], Math.sin(b) * v[i + 3]), h(Math.cos(a) * v[i + 3], v[i + 2], Math.sin(a) * v[i + 3]), na, nb, nb, na);
        }
    }

    /** One stroke of the marker. */
    static void line(PoseStack ps, MultiBufferSource b, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to, int color) { StickDraw d = new StickDraw(ps, b, LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, false); d.color = color; d.tube(new V3[]{new V3(from.x, from.y, from.z), new V3((from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2), new V3(to.x, to.y, to.z)}, 0.045, 0.045); }

    record Extra(LivingEntity wearer, ItemStack right, ItemStack left) {}

    static void draw(PoseStack ps, MultiBufferSource b, StickProfile p, StickRig r, double time, int light, int overlay, Extra x) {
        if (p.finish == 1) light = LightTexture.FULL_BRIGHT;
        new StickDraw(ps, b, light, overlay, p.finish == 3).figure(p, r, time, x);
        if (x == null || x.wearer == null) return;
        for (int i = 0; i < 2; i++) {
            ItemStack s = i == 1 ? x.right : x.left;
            if (s.isEmpty()) continue;
            ps.pushPose();
            if (r.staffed > 0 && i == (x.wearer.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? 0 : 1) && dev.stickcraft.item.Staffs.isAny(s)) { flown(ps, b, r, i, s, light); ps.popPose(); continue; }
            if (r.other != null && r.other.tool != null && r.other.arm[i] && r.follow > 0.5) { V3[] m = r.other.tool[i]; V3 o = r.hand[i]; ps.mulPose(new Matrix4f((float) m[0].x, (float) m[0].y, (float) m[0].z, 0, (float) m[1].x, (float) m[1].y, (float) m[1].z, 0, (float) m[2].x, (float) m[2].y, (float) m[2].z, 0, (float) o.x, (float) o.y, (float) o.z, 1)); ps.translate(0, 0, -0.13f); ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90)); }
            else held(ps, r.hand[i], r.other != null && r.other.arm[i] && r.other.aim[i] != null && r.follow > 0.5 ? r.other.aim[i] : r.hand[i].sub(r.elbow[i]).norm(), r.other != null && r.other.arm[i] && r.follow > 0.5 ? r.other.grip[i] : null); if (r.follow > 0.5) Theirs.item(x.wearer, i == 0, ps);
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(x.wearer, s, i == 1 ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, i == 0, ps, b, light);
            ps.popPose();
        }
    }

    /** A staff that's being flown with: partly in the hand still, or already where the skeleton wants it. */
    static void flown(PoseStack ps, MultiBufferSource b, StickRig r, int i, ItemStack s, int light) {
        V3 d = r.hand[i].sub(r.elbow[i]).norm(), f = new V3(0, d.z, -d.y); f = f.sub(d.mul(f.dot(d))); if (f.len() < 0.25) { f = new V3(0, 0.3, 1); f = f.sub(d.mul(f.dot(d))); } f = f.norm();
        double w = Math.min(1, r.staffed * 1.04); V3 y = f.lerp(r.staff, w).norm(), o = r.hand[i].add(f.mul(0.25)).lerp(r.staffAt, w), z = d.mul(-1).lerp(r.staffFront, w); z = z.sub(y.mul(z.dot(y))); z = z.len() < 0.05 ? y.cross(new V3(1, 0, 0)).norm() : z.norm(); V3 x = y.cross(z);
        ps.mulPose(new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, (float) o.x, (float) o.y, (float) o.z, 1)); ps.scale(0.85f, 0.85f, 0.85f);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.NONE, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ps, b, null, 0);
    }

    /** Puts things where the game would put them on an arm that points that way. */
    private static void held(PoseStack ps, V3 hand, V3 d, V3 grip) {
        V3 f = grip != null ? grip.mul(-1) : new V3(0, d.z, -d.y); f = f.sub(d.mul(f.dot(d)));
        if (f.len() < 0.25) { f = new V3(0, 0.3, 1); f = f.sub(d.mul(f.dot(d))); }
        V3 z = f.norm().mul(-1), xx = d.cross(z), o = hand.sub(d.mul(0.62));
        ps.mulPose(new Matrix4f((float) xx.x, (float) xx.y, (float) xx.z, 0, (float) d.x, (float) d.y, (float) d.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, (float) o.x, (float) o.y, (float) o.z, 1));
        ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90)); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        ps.translate(0, 0.125f, -0.625f);
    }

    private void figure(StickProfile p, StickRig r, double time, Extra x) {
        int c = p.colorAt(time);
        color = from = c; to = p.item; fade = p.finish == 4;
        double w = p.limbR(); stripes = p.finish == 5; int ca = p.paint(1, time), cl = p.paint(2, time);
        for (int i = 0; i < 2; i++) {
            color = from = cl; if (only < 2) tube(StickRig.curve(r.hip, r.knee[i], r.foot[i], 10, r.legRound), w, w);
            color = from = ca; if (only == 2 || only == 1 && r.follow > 0.5) { V3[] v = StickRig.curve(r.shoulder[i].lerp(r.neck, 0.5), r.elbow[i], r.hand[i], 10, 0.8); tube(java.util.Arrays.copyOfRange(v, 5, 11), w * 0.8, w * 0.8); } // from the elbow on: the rest is right in front of your nose
            else tube(StickRig.curve(r.shoulder[i].lerp(r.neck, 0.5), r.elbow[i], r.hand[i], 10, 0.8), w, w);
        }
        boolean f = fade; fade = stripes = false; from = c;
        if (only == 2) { color = ca; dev.stickcraft.rig.Decor.draw(this, p, r, time, false, false, false); return; }
        for (int i = 0; i < 2; i++) { color = f ? to : cl; ball(r.foot[i].add(0, w * 0.1, 0), w * 1.25, 6, 8); }
        color = from = c; stripes = p.finish == 5; tube(StickRig.curve(r.hip, r.chest, r.neck, 8, 0.8), w, w); stripes = false; color = c; if (p.neck > 0) tube(w, w, r.neck, r.head);
        color = p.paint(0, time);

        R = p.headR(); hc = r.head; hu = r.up; hf = r.face.sub(hu.mul(r.face.dot(hu))).norm(); hr = hf.cross(hu).mul(-1).norm();
        double line = Math.min(0.9, w * 2 / R);
        if (only > 0) { /* nothing in front of your eyes */ }
        else if (p.headShape == 1 || p.headShape == 3) { // an outline, always turned to you
            V3 n = towards(hc), a = hu.sub(n.mul(hu.dot(n))); a = a.len() < 0.1 ? across(n) : a.norm(); V3 s = a.cross(n);
            V3[] in = new V3[37], ou = new V3[37];
            for (int i = 0; i <= 36; i++) { double t = i * Math.PI / 18, cs = Math.cos(t), sn = Math.sin(t), k = p.headShape == 1 ? 1 : 0.95 / Math.pow(Math.pow(Math.abs(cs), 5) + Math.pow(Math.abs(sn), 5), 0.2); V3 d = s.mul(cs).add(a.mul(sn)); ou[i] = hc.add(d.mul(R * k)); in[i] = hc.add(d.mul(R * (k - line))); }
            for (int i = 0; i < 36; i++) quad(ou[i], ou[i + 1], in[i + 1], in[i], n, n, n, n);
        } else if (p.headShape == 0) ball(hc, R, 14, 20);
        else {
            int shape = p.headShape; boolean fine = shape > 4; blob(fine ? 22 : 14, fine ? 40 : 20, d -> { double k = StickProfile.shape(shape, d.x, d.y, d.z); return h(d.x * k, d.y * k, d.z * k); });
        }
        if (p.outline) outline(p, r, w);
        boolean worn = x != null && x.wearer != null, bare = !worn || !p.armor || x.wearer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty();
        dev.stickcraft.rig.Decor.draw(this, p, r, time, only == 0, bare, true);
        if (only == 0) if (x == null || x.wearer == null || x.wearer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty() || !p.armor) { hs = p.hatSize / 100.0; hat(p, time); hs = 1; } if (!(p.back == 5 && x != null && x.wearer != null && x.wearer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.ELYTRA))) back(p, r, w, c, time);
    }

    /** A second color peeping out at the edges: a little thicker, and pushed away from you. */
    private void outline(StickProfile p, StickRig r, double w) {
        int was = color; color = p.accent;
        V3 away = towards(r.chest).mul(-0.07);
        double o = w * 1.45;
        for (int i = 0; i < 2; i++) {
            V3[] l = StickRig.curve(r.hip, r.knee[i], r.foot[i], 8, r.legRound), a = StickRig.curve(r.shoulder[i].lerp(r.neck, 0.5), r.elbow[i], r.hand[i], 8, 0.8);
            for (int k = 0; k < l.length; k++) { l[k] = l[k].add(away); a[k] = a[k].add(away); }
            tube(l, o, o); tube(a, o, o);
        }
        tube(new V3[]{r.hip.add(away), r.neck.add(away)}, o, o);
        if (p.headShape != 1 && p.headShape != 3 && only == 0) ball(hc.add(away.mul(2)), R * 1.1, 10, 16);
        color = was;
    }

    private void hat(StickProfile p, double time) {
        color = p.paint(5, time);
        switch (p.hat) {
            case 1 -> { lathe(0.25, 1.06, 0.55, 0.98, 0.85, 0.72, 1.04, 0.38, 1.1, 0); for (int i = -3; i <= 3; i++) sheet(h(i * 0.22, 0.3, 0.95), h((i + 1) * 0.22, 0.3, 0.95), h((i + 1) * 0.2, 0.24, 1.85 - Math.abs(i + 1) * 0.07), h(i * 0.2, 0.24, 1.85 - Math.abs(i) * 0.07)); }
            case 2 -> lathe(0.68, 0.7, 0.7, 1.35, 0.78, 1.35, 0.8, 0.76, 1.95, 0.84, 1.95, 0);
            case 3 -> { lathe(0.5, 0.92, 0.95, 1.0, 0.95, 0.9, 0.5, 0.84); for (int i = 0; i < 6; i++) { double a = i * Math.PI / 3; tube(new V3[]{h(Math.cos(a) * 0.93, 0.92, Math.sin(a) * 0.93), h(Math.cos(a) * 1.04, 1.42, Math.sin(a) * 1.04)}, R * 0.26, R * 0.05); } }
            case 4 -> { lathe(0.22, 1.02, 0.3, 1.05, 0.5, 0.98, 0.52, 0.9); for (int s = -1; s <= 1; s += 2) { V3[] v = new V3[6]; for (int i = 0; i < 6; i++) v[i] = h(s * (0.08 + i * 0.09), 0.36 - i * 0.1 + 0.07 * Math.sin(time * 7 - i * 0.9 + s), -1 - i * 0.28); tube(v, R * 0.1, R * 0.07); } }
            case 5 -> { for (int s = -1; s <= 1; s += 2) tube(new V3[]{h(s * 0.5, 0.75, 0.1), h(s * 0.85, 1.05, 0.1), h(s * 1.02, 1.4, 0.15), h(s * 0.95, 1.75, 0.25)}, R * 0.26, R * 0.03); }
            case 6 -> tube(ring(1.45 + 0.05 * Math.sin(time * 2), 0.72, 0.08, 20), R * 0.1, R * 0.1);
            case 7 -> { V3[] v = new V3[13]; for (int i = 0; i < 13; i++) { double a = Math.PI * i / 12; v[i] = h(Math.cos(a) * 1.1, Math.sin(a) * 1.12, 0); } tube(v, R * 0.1, R * 0.1); for (int s = -1; s <= 1; s += 2) { V3 c = h(s * 1.06, 0, 0); blob(8, 10, d -> c.add(hr.mul(d.x * R * 0.2)).add(hu.mul(d.y * R * 0.42)).add(hf.mul(d.z * R * 0.42))); } }
            case 8 -> { lathe(0.55, 0.8, 0.52, 1.55, 0.6, 1.55, 0.68, 0.8, 1.5, 0.42); tube(new V3[]{h(0, 1.45, 0), h(0, 1.95, -0.1), h(0, 2.3, -0.4)}, R * 0.42, R * 0.05); }
            case 9 -> { double s = 0.08 * Math.sin(time * 8); V3 t = h(s, 1.75, 0); tube(new V3[]{h(0, 0.95, 0), h(s * 0.4, 1.4, 0), t}, R * 0.06, R * 0.06); ball(t, R * 0.2, 8, 10); }
            case 10 -> { for (int i = -2; i <= 3; i++) { double a = i * 0.5 - 0.2; tube(new V3[]{h(0, Math.cos(a) * 0.9, -Math.sin(a) * 0.9), h(0, Math.cos(a) * 1.55, -Math.sin(a) * 1.55)}, R * 0.28, R * 0.03); } }
            default -> {}
        }
    }

    private void back(StickProfile p, StickRig r, double w, int body, double time) {
        color = p.paint(6, time);
        V3[] c = r.cloth();
        V3 left = r.shoulder[0].sub(r.shoulder[1]); left = new V3(1, 0, 0); // cloth hangs across the back
        switch (p.back) {
            case 1 -> { V3 d = r.neck.sub(r.hip).norm(), a = across(d), b = d.cross(a); V3[] v = new V3[13]; for (int i = 0; i < 13; i++) { double t = i * Math.PI / 6; v[i] = r.neck.add(a.mul(Math.cos(t) * w * 1.5)).add(b.mul(Math.sin(t) * w * 1.5)); } tube(v, w * 0.75, w * 0.75); ribbon(r.neck, c, left, 0.05, 0.06, 0.03); }
            case 2 -> ribbon(r.neck, c, left, 0.15, 0.3, 0);
            case 3 -> { ribbon(r.neck, c, left, 0.035, 0.03, 0.05); ribbon(r.neck, c, left, 0.035, 0.03, -0.05); }
            case 4 -> { color = body; double s = Math.sin(time * 3); tube(new V3[]{r.hip, r.hip.add(0, -0.08, -0.16), r.hip.add(0.05 * s, -0.06, -0.36), r.hip.add(0.1 * s, 0.1, -0.5), r.hip.add(0.14 * s, 0.28, -0.52)}, w * 0.9, w * 0.45); }
            case 5 -> { double f = 0.14 * Math.sin(time * 5); V3 n = r.neck.add(0, -0.06, -w); for (int s = -1; s <= 1; s += 2) { sheet(n, n.add(s * 0.5, 0.36 + f, -0.22), n.add(s * 0.85, 0.16 + f * 1.4, -0.3), n.add(s * 0.3, -0.3, -0.12)); sheet(n.add(s * 0.3, -0.3, -0.12), n.add(s * 0.85, 0.16 + f * 1.4, -0.3), n.add(s * 0.68, -0.24 + f, -0.28), n.add(s * 0.4, -0.42, -0.16)); } }
            default -> {}
        }
    }
    private void ribbon(V3 from, V3[] c, V3 side, double w0, double w1, double off) {
        V3 was = from.add(0, 0, -0.05); double ww = w0;
        for (int i = 0; i < c.length; i++) {
            double t = (i + 1.0) / c.length, now = w0 + (w1 - w0) * t; V3 o = side.mul(off * (1 + t * 2)), at = c[i].add(0, 0, -0.05);
            V3 o0 = side.mul(off * (1 + (t - 1.0 / c.length) * 2));
            sheet(was.add(o0).add(side.mul(-ww)), was.add(o0).add(side.mul(ww)), at.add(o).add(side.mul(now)), at.add(o).add(side.mul(-now)));
            was = at; ww = now;
        }
    }

    /** Just an arm, where the game would draw yours in first person. */
    static void arm(PoseStack ps, MultiBufferSource b, StickProfile p, HumanoidArm arm, double time, int light) {
        StickDraw d = new StickDraw(ps, b, p.finish == 1 ? LightTexture.FULL_BRIGHT : light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, p.finish == 3);
        double s = arm == HumanoidArm.RIGHT ? -1 : 1, w = p.limbR() * 1.15;
        d.color = d.from = p.paint(1, time); d.stripes = p.finish == 5; d.to = p.item; d.fade = p.finish == 4;
        d.tube(StickRig.curve(new V3(s * 0.3, -0.25, 0), new V3(s * 0.42, 0.3, 0.02), new V3(s * 0.36, 0.72, 0), 12, 0.8), w, w); d.stripes = d.fade = false;
        if (p.gloves > 0 && p.gloves != 3) { d.color = p.paint(3, time); d.ball(new V3(s * 0.36, 0.72, 0), w * (p.gloves == 4 ? 2.1 : 1.35) * Math.min(1.4, p.hands / 100.0), 8, 12); }
    }
}
