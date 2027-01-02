package dev.stickcraft.open;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.List;

/** Opens your world to everyone, and shows who's there. */
public final class HostScreen extends Screen {
    private final Screen back; private EditBox name; private Host.State was; private List<java.util.UUID> there = List.of(); private int x, y0;
    public HostScreen(Screen back) { super(Component.translatable("stickcraft.open.title")); this.back = back; }
    private static Component t(String k, Object... o) { return Component.translatable("stickcraft.open." + k, o); }
    private static boolean on() { return Host.state == Host.State.OPEN || Host.state == Host.State.OPENING; }
    private static String typed;

    @Override protected void init() {
        was = Host.state; there = Host.visitors().stream().map(ServerPlayer::getUUID).toList(); x = width / 2 - 150; y0 = Math.max(4, height / 2 - 112); int y = y0 + 32;
        if (!on()) {
            if (typed == null) { var s = minecraft.getSingleplayerServer(); typed = Host.title.isEmpty() && s != null ? Listing.clean(s.getWorldData().getLevelName(), 32) : Host.title; }
            name = addRenderableWidget(new EditBox(font, x + 90, y, 209, 18, t("name"))); name.setMaxLength(32); name.setValue(typed); name.setResponder(s -> typed = s); y += 23;
            var mode = CycleButton.<GameType>builder(GameType::getLongDisplayName).withValues(GameType.SURVIVAL, GameType.ADVENTURE, GameType.CREATIVE).withInitialValue(Host.mode).create(x, y, 300, 20, t("mode"), (b, v) -> Host.mode = v);
            mode.active = minecraft.getSingleplayerServer() != null && !minecraft.getSingleplayerServer().isPublished(); addRenderableWidget(mode); y += 23; // once it's on the LAN, that's fixed
            addRenderableWidget(CycleButton.<Boolean>builder(v -> t(v ? "ask.yes" : "ask.no")).withValues(true, false).withInitialValue(Host.ask).withTooltip(v -> Tooltip.create(t(v ? "ask.yes.about" : "ask.no.about"))).create(x, y, 300, 20, t("ask"), (b, v) -> Host.ask = v)); y += 64;
            Button go = addRenderableWidget(Button.builder(t(Host.relay() ? "go" : "get"), b -> { if (Host.relay()) Host.open(name.getValue(), Host.mode, Host.ask); else Util.getPlatform().openUri("https://modrinth.com/mod/e4mc"); rebuildWidgets(); }).bounds(x, y, 198, 20).build()); go.active = minecraft.getSingleplayerServer() != null;
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + 202, y, 98, 20).build()); y += 25;
            if (!Door.blocked().isEmpty()) addRenderableWidget(Button.builder(t("unblock", Door.blocked().size()), b -> minecraft.setScreen(new Blocked(this))).bounds(x, y, 300, 18).build());
        } else {
            y += 26; for (ServerPlayer p : Host.visitors()) { var id = p.getUUID(); addRenderableWidget(Button.builder(t("kick"), b -> Minecraft.getInstance().getSingleplayerServer().execute(() -> Door.kick(Minecraft.getInstance().getSingleplayerServer(), id, false))).bounds(x + 196, y, 50, 16).build()); addRenderableWidget(Button.builder(t("block"), b -> Minecraft.getInstance().getSingleplayerServer().execute(() -> Door.kick(Minecraft.getInstance().getSingleplayerServer(), id, true))).bounds(x + 250, y, 50, 16).build()); y += 18; }
            addRenderableWidget(Button.builder(t("close"), b -> { Host.close(); rebuildWidgets(); }).bounds(x, y0 + 200, 198, 20).build()); addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + 202, y0 + 200, 98, 20).build());
        }
    }
    @Override public void tick() { if (was != Host.state || !there.equals(Host.visitors().stream().map(ServerPlayer::getUUID).toList())) rebuildWidgets(); }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); g.fill(x - 8, y0 - 2, x + 308, y0 + 226, 0xD0101014); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); g.drawCenteredString(font, title, width / 2, y0 + 5, 0xFFD35A);
        if (!on()) {
            g.drawString(font, t("name"), x, y0 + 37, 0xFFFFFF); boolean bad = Host.state == Host.State.FAILED;
            g.drawWordWrap(font, bad ? t("failed." + Host.why) : t(Host.relay() ? "about" : "failed.relay", minecraft.getUser().getName()), x, y0 + 103, 300, bad || !Host.relay() ? 0xFF8A7A : 0xC4C4C4);
        } else {
            g.drawCenteredString(font, Host.state == Host.State.OPENING ? t("opening") : t("isopen", Host.title), width / 2, y0 + 22, Host.state == Host.State.OPENING ? 0xC4C4C4 : 0x7DE08A); if (Host.state == Host.State.OPEN && !Host.why.isEmpty()) g.drawCenteredString(font, t("failed." + Host.why), width / 2, y0 + 34, 0xFF8A7A);
            var v = Host.visitors(); g.drawString(font, v.isEmpty() ? t("alone") : t("visitors", v.size()), x, y0 + 46, 0xC4C4C4); int y = y0 + 62; for (ServerPlayer p : v) { g.drawString(font, p.getGameProfile().getName(), x, y, 0xFFFFFF); y += 18; }
        }
    }
    @Override public void onClose() { minecraft.setScreen(back); }

    /** People who can't come in. */
    private static final class Blocked extends Screen {
        private final Screen back; Blocked(Screen b) { super(t("blocked.title")); back = b; }
        @Override protected void init() { int y = 40; for (var q : List.copyOf(Door.blocked().entrySet())) { if (y > height - 60) break; addRenderableWidget(Button.builder(t("unblock.one", q.getValue()), b -> { Door.block(java.util.UUID.fromString(q.getKey()), q.getValue(), false); rebuildWidgets(); }).bounds(width / 2 - 100, y, 200, 18).build()); y += 20; } addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 100, height - 30, 200, 20).build()); }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); g.drawCenteredString(font, title, width / 2, 20, 0xFFD35A); }
        @Override public void onClose() { minecraft.setScreen(back); }
    }
}
