package dev.stickcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.InkBlock;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}
    private static KeyMapping key(String n, int k) { return new KeyMapping("key.stickcraft." + n, InputConstants.Type.KEYSYM, k, "key.categories.stickcraft"); }
    static final KeyMapping EDIT = key("edit", GLFW.GLFW_KEY_K), DESKTOP = key("desktop", GLFW.GLFW_KEY_J), DASH = key("dash", GLFW.GLFW_KEY_G), EMOTE = key("emote", GLFW.GLFW_KEY_B), POWER = key("power", GLFW.GLFW_KEY_V), POWERS = key("powers", GLFW.GLFW_KEY_UNKNOWN), VIEW = key("view", GLFW.GLFW_KEY_H), GRAB = key("grab", GLFW.GLFW_KEY_X);
    private static final KeyMapping[] KEYS = {EDIT, GRAB, DASH, POWER, EMOTE, VIEW, DESKTOP, POWERS};

    @EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent static void keys(RegisterKeyMappingsEvent e) { for (KeyMapping k : KEYS) e.register(k); ClientNet.load(); }
        @SubscribeEvent static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(StickCraft.CREW.get(), StickEntityRenderer::new); e.registerEntityRenderer(StickCraft.RIVAL.get(), StickEntityRenderer::new); e.registerEntityRenderer(StickCraft.DUELIST.get(), StickEntityRenderer::new); e.registerEntityRenderer(StickCraft.TYRANT.get(), StickEntityRenderer::new);
            e.registerBlockEntityRenderer(StickCraft.FILE_ENTITY.get(), FileLooks.Block::new); e.registerBlockEntityRenderer(StickCraft.CORE_ENTITY.get(), StaffLooks.Core::new);
            e.registerEntityRenderer(StickCraft.NOTE.get(), c -> new ThrownItemRenderer<>(c, 0.7f, true));
        }
        @SubscribeEvent static void clientItems(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) { e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() { @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() { return FileLooks.item(); } }, StickCraft.FILE_ITEM.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() { @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() { return StaffLooks.item(); } }, StickCraft.BLOCK_STAFF.get(), StickCraft.STAFF.get(), StickCraft.ULTIMATE.get(), StickCraft.GOLD_STAFF.get(), StickCraft.CHANCE_STAFF.get(), StickCraft.CORE_ITEM.get(), StickCraft.NETHER_CORE_ITEM.get(), StickCraft.END_CORE_ITEM.get(), StickCraft.SEA_CORE_ITEM.get(), StickCraft.NETHER_STAFF.get(), StickCraft.END_STAFF.get(), StickCraft.SEA_STAFF.get()); }
        @SubscribeEvent static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional e) { for (var q : StaffLooks.PARTS) for (var m : q) e.register(m); }
        @SubscribeEvent static void blocks(RegisterColorHandlersEvent.Block e) { e.register((s, l, at, i) -> InkBlock.COLORS[s.getValue(InkBlock.COLOR)], StickCraft.INK.get()); }
        @SubscribeEvent static void items(RegisterColorHandlersEvent.Item e) { e.register((s, i) -> 0xFF000000 | ClientNet.mine.color, StickCraft.INK_ITEM.get()); }
    }

    @EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
    static final class Game {
        private static boolean inWorld;
        @SubscribeEvent static void stage(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) { if (e.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) inWorld = true; else if (e.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) inWorld = false; }
        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST) static void player(RenderPlayerEvent.Pre e) {
            if (!(e.getEntity() instanceof AbstractClientPlayer p) || p.isSpectator()) return;
            ClientNet.Seen s = ClientNet.of(p);
            if (s == null || Theirs.shaped(p)) return;
            e.setCanceled(true);
            Minecraft mc = Minecraft.getInstance(); boolean me = p == mc.getCameraEntity();
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS; boolean ask = Theirs.asks();
            if (ask && bus.post(new net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<>(p, e.getRenderer(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight())).isCanceled()) return;
            Theirs.holds = new net.minecraft.client.model.HumanoidModel.ArmPose[]{e.getRenderer().getModel().leftArmPose, e.getRenderer().getModel().rightArmPose}; // some mods change it just before the player is drawn
            try { if (!p.isInvisible()) {
                boolean eyes = inWorld && me && mc.options.getCameraType().isFirstPerson(); // some mods draw you there, too
                boolean inside = inWorld && me && !eyes && mc.gameRenderer.getMainCamera().getPosition().distanceTo(p.getEyePosition(e.getPartialTick())) < 0.6 + s.look().headR() * 1.5; // the camera was pushed into your head
                StickDraw.only = !eyes ? inside ? 1 : 0 : Theirs.armsOnly() ? 2 : 1; Extras.headless = eyes || inside;
                try { StickEntityRenderer.body(p, s.look(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight()); } finally { StickDraw.only = 0; Extras.headless = false; }
                // the name, the way the game does it, so that mods can change it or add to it
                var n = new net.neoforged.neoforge.client.event.RenderNameTagEvent(p, p.getDisplayName(), e.getRenderer(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), e.getPartialTick());
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(n);
                if (n.canRender().isTrue() || n.canRender().isDefault() && !me && Minecraft.renderNames()) e.getRenderer().renderNameTag(p, n.getContent(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), e.getPartialTick());
            } } finally { Theirs.holds = null; }
            if (ask) bus.post(new net.neoforged.neoforge.client.event.RenderLivingEvent.Post<>(p, e.getRenderer(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight()));
            // and everyone who waits for a player to be done gets to know
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new RenderPlayerEvent.Post(p, e.getRenderer(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight()));
        }
        /** Epic Fight shows its own player in your view; here it's your arms, doing the same. */
        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST) static void hands(net.neoforged.neoforge.client.event.RenderHandEvent e) {
            Minecraft mc = Minecraft.getInstance(); AbstractClientPlayer p = mc.player; ClientNet.Seen s = p == null ? null : ClientNet.of(p); if (s == null || !Theirs.epic(p)) return;
            e.setCanceled(true); if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            var ps = e.getPoseStack(); var c = mc.gameRenderer.getMainCamera(); ps.pushPose(); ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(c.getXRot())); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(c.getYRot() + 180)); ps.translate(0, -p.getEyeHeight() + 0.08, 0);
            StickDraw.only = 2; try { StickEntityRenderer.body(p, s.look(), e.getPartialTick(), ps, e.getMultiBufferSource(), e.getPackedLight()); } finally { StickDraw.only = 0; ps.popPose(); }
        }
        @SubscribeEvent static void arm(RenderArmEvent e) {
            ClientNet.Seen s = ClientNet.of(e.getPlayer());
            if (s == null) return;
            e.setCanceled(true);
            StickDraw.arm(e.getPoseStack(), e.getMultiBufferSource(), s.look(), e.getArm(), e.getPlayer().tickCount / 20.0, e.getPackedLight());
        }
        @SubscribeEvent static void join(ClientPlayerNetworkEvent.LoggingIn e) { ClientNet.tell(); makeWay(e.getPlayer()); }
        /** Where another mod wants the same key, ours goes to Alt and that key. Never one that somebody chose. */
        private static void makeWay(net.minecraft.client.player.LocalPlayer p) {
            Minecraft mc = Minecraft.getInstance(); var ours = java.util.List.of(KEYS); net.minecraft.network.chat.MutableComponent moved = null;
            var alt = net.neoforged.neoforge.client.settings.KeyModifier.ALT; boolean back = false;
            for (KeyMapping k : KEYS) {
                boolean aside = k.getKeyModifier() == alt && k.getKey().equals(k.getDefaultKey());
                if (!k.isDefault() && !aside || k.isUnbound()) continue;
                boolean taken = false; // the game's own toolbar keys only count inside the creative inventory
                for (KeyMapping o : mc.options.keyMappings) if (!ours.contains(o) && o != mc.options.keyLoadHotbarActivator && o != mc.options.keySaveHotbarActivator && !o.isUnbound() && o.getKey().equals(k.getKey()) && o.getKeyModifier() == net.neoforged.neoforge.client.settings.KeyModifier.NONE) taken = true;
                if (!taken && aside) { k.setToDefault(); back = true; } // nobody wants it any more
                if (taken && !aside) {
                    k.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.ALT, k.getDefaultKey()); var t = net.minecraft.network.chat.Component.translatable(k.getName()).append(": ").append(k.getTranslatedKeyMessage()); moved = moved == null ? t : moved.append(", ").append(t);
                }
            }
            if (moved == null && !back) return;
            KeyMapping.resetMapping(); mc.options.save(); if (moved == null) return;
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("stickcraft.keys.moved", moved), false);
        }
        @SubscribeEvent static void leave(ClientPlayerNetworkEvent.LoggingOut e) { ClientNet.forget(); DesktopLink.call(); }

        @SubscribeEvent static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            DesktopLink.tick();
            while (VIEW.consumeClick()) Flat.turn();
            while (EDIT.consumeClick()) mc.setScreen(new HubScreen());
            while (EMOTE.consumeClick()) mc.setScreen(new EmoteScreen());
            while (POWERS.consumeClick()) mc.setScreen(new PowersScreen());
            while (GRAB.consumeClick()) ClientNet.act(Net.GRAB, 0);
            while (Outing.out() && DESKTOP.consumeClick()) Outing.back();
            while (DESKTOP.consumeClick()) DesktopLink.open();
            while (POWER.consumeClick()) { if (ClientNet.active < 0) mc.setScreen(new PowersScreen()); else { ClientNet.act(Net.POWER, 0); Anim.of(mc.player).start(Net.CAST, 0); } }
            if (mc.isPaused()) return;
            Moves.tick(mc.player);
            if (mc.level.getGameTime() % 200 == 0) Anim.ALL.keySet().removeIf(id -> mc.level.getEntity(id) == null);
            for (AbstractClientPlayer p : mc.level.players()) { ClientNet.Seen s = ClientNet.of(p); if (s != null && !p.isInvisible() && !p.isSpectator()) effects(p, s); }
        }

        /** Ink lines, from the hand to where they hold. */
        @SubscribeEvent static void lines(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
            if (e.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
            Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return; float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); Vec3 cam = e.getCamera().getPosition();
            for (AbstractClientPlayer p : mc.level.players()) {
                Vec3 to = dev.stickcraft.item.InkLine.end(p); if (to == null) continue;
                Vec3 at = p.getPosition(pt); double yaw = Math.toRadians(p.getViewYRot(pt)); Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)), from; boolean first = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
                var h = Anim.of(p).rig.hand[1]; double b = Math.toRadians(Anim.of(p).yaw);
                from = first || h == null ? p.getEyePosition(pt).add(side.scale(0.3)).add(0, -0.35, 0).add(p.getViewVector(pt).scale(0.5)) : at.add((h.x * Math.cos(b) - h.z * Math.sin(b)) * p.getScale(), h.y * p.getScale(), (h.x * Math.sin(b) + h.z * Math.cos(b)) * p.getScale());
                ClientNet.Seen s = ClientNet.of(p); var b0 = mc.renderBuffers().bufferSource(); StickDraw.line(e.getPoseStack(), b0, from.subtract(cam), to.subtract(cam), s == null ? 0x19B5A5 : s.look().colorAt(p.tickCount / 20.0)); b0.endBatch();
            }
        }

        private static ParticleOptions dust(int c) { return new DustParticleOptions(new org.joml.Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 1); }
        private static void effects(AbstractClientPlayer p, ClientNet.Seen s) {
            var l = p.level(); var r = l.random; StickProfile look = s.look();
            double v = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo).length();
            if (look.trail > 0 && dev.stickcraft.Config.TRAILS.get() && v > 0.16 && !(p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson())) {
                int c = look.colorAt(p.tickCount / 20.0), a = look.item;
                ParticleOptions o = switch (look.trail) { case 1 -> new DustParticleOptions(new org.joml.Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 1.2f); case 2 -> ParticleTypes.ELECTRIC_SPARK; case 3 -> ParticleTypes.NOTE; case 4 -> new DustParticleOptions(new org.joml.Vector3f((a >> 16 & 255) / 255f, (a >> 8 & 255) / 255f, (a & 255) / 255f), 0.8f); case 6 -> ParticleTypes.HEART; case 7 -> ParticleTypes.SNOWFLAKE; case 8 -> ParticleTypes.BUBBLE_POP; case 9 -> ParticleTypes.CHERRY_LEAVES; case 10 -> ParticleTypes.SMOKE; case 11 -> ParticleTypes.SOUL_FIRE_FLAME; default -> ParticleTypes.FLAME; };
                l.addParticle(o, p.getX() + (r.nextDouble() - 0.5) * 0.3, p.getY() + r.nextDouble() * 1.4, p.getZ() + (r.nextDouble() - 0.5) * 0.3, look.trail == 3 ? r.nextDouble() : 0, 0.01, 0);
            }
            if (Anim.of(p).rig.staffed > 0.6 && dev.stickcraft.Config.TRAILS.get() && p.tickCount % 2 == 0) { // from the end of the staff
                Anim q = Anim.of(p); double yw = Math.toRadians(q.yaw), sc = p.getScale() * look.tall / 100.0; dev.stickcraft.rig.V3 e0 = q.rig.staffAt.sub(q.rig.staff.mul(1.1)); ParticleOptions o = dev.stickcraft.item.Staffs.look(p.getMainHandItem()).now(2, p.tickCount / 20.0) < 0 ? ParticleTypes.END_ROD : dust(dev.stickcraft.item.Staffs.look(p.getMainHandItem()).now(2, p.tickCount / 20.0));
                l.addParticle(o, p.getX() + (e0.x * Math.cos(yw) - e0.z * Math.sin(yw)) * sc, p.getY() + e0.y * sc, p.getZ() + (e0.x * Math.sin(yw) + e0.z * Math.cos(yw)) * sc, 0, -0.01, 0);
            }
            // the power that's on shows in the hands while fighting
            Anim m = Anim.of(p);
            if (s.power() < 0 || !m.fighting() || m.rig.hand[0] == null || p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
            double yaw = Math.toRadians(m.yaw);
            ParticleOptions o = new ParticleOptions[]{ParticleTypes.FLAME, ParticleTypes.SNOWFLAKE, ParticleTypes.CLOUD, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.PORTAL, ParticleTypes.CRIT}[s.power()];
            for (var h : m.rig.hand) if (s.power() == 0 || r.nextInt(3) == 0) l.addParticle(o, p.getX() + (h.x * Math.cos(yaw) - h.z * Math.sin(yaw)) * p.getScale(), p.getY() + h.y * p.getScale(), p.getZ() + (h.x * Math.sin(yaw) + h.z * Math.cos(yaw)) * p.getScale(), 0, 0.03, 0);
        }
    }
}
