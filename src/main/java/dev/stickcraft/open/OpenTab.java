package dev.stickcraft.open;

import dev.stickcraft.StickCraft;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The "Open" tab of the multiplayer screen: worlds that anybody can join, if they have the same mods. */
public final class OpenTab extends Screen {
    private static Component t(String k, Object... o) { return Component.translatable("stickcraft.open." + k, o); }

    /** Puts the ways in: a tab next to Essential's, or a button if Essential isn't there; and one on the pause screen. */
    @EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
    static final class Ways {
        @SubscribeEvent(priority = EventPriority.LOWEST) static void init(ScreenEvent.Init.Post e) {
            Screen s = e.getScreen();
            if (s instanceof JoinMultiplayerScreen j) {
                List<AbstractWidget> tabs = tabs(e.getListenersList());
                if (tabs.size() == 3) { int w = 74, x = s.width / 2 - 154; for (AbstractWidget b : tabs) { b.setWidth(w); b.setX(x); x += w + 4; } e.addListener(way(j, x, 36, w, 20)); }
                else e.addListener(way(j, s.width - 104, 6, 98, 20));
            }
            if (s instanceof PauseScreen p && p.showsPauseMenu() && s.getMinecraft().hasSingleplayerServer()) e.addListener(Button.builder(t(Host.state == Host.State.OPEN ? "pause.on" : "pause.off"), b -> s.getMinecraft().setScreen(new HostScreen(s))).bounds(6, 6, 110, 20).build());
        }
        private static Button way(JoinMultiplayerScreen j, int x, int y, int w, int h) { return Button.builder(t("tab"), b -> j.getMinecraft().setScreen(new OpenTab(j))).bounds(x, y, w, h).build(); }
    }
    /** Essential's: Favorites, Friends and Discover, in a row. */
    static List<AbstractWidget> tabs(List<? extends GuiEventListener> all) { List<AbstractWidget> t = new ArrayList<>(); for (GuiEventListener g : all) if (g instanceof AbstractWidget w && w.getY() == 36 && w.getHeight() == 20) t.add(w); t.removeIf(w -> w.getMessage().equals(t("tab"))); t.sort(Comparator.comparingInt(AbstractWidget::getX)); return t; }

    private final JoinMultiplayerScreen back; private final ServerStatusPinger pinger = new ServerStatusPinger(); private final ExecutorService threads = Executors.newFixedThreadPool(4, r -> { Thread q = new Thread(r, "StickCraft open worlds"); q.setDaemon(true); return q; });
    /** What we know about a world: how its mods differ, and what it says itself. */
    private record Row(Listing world, Listing.Difference mods, ServerData live) {}
    private List<Row> rows = List.of(); private final Map<String, ServerData> known = new HashMap<>(); private String chosen = ""; private int from, scroll, ticks, top, bottom, x0, x1, x2; private boolean asking, broken, loaded, gone, all = true; private Button join;
    public OpenTab(JoinMultiplayerScreen back) { super(t("tab")); this.back = back; }

    @Override protected void init() {
        List<AbstractWidget> tabs = tabs(back.children()); x0 = Math.max(6, width / 2 - 230); x2 = width - x0; x1 = x0 + (x2 - x0) * 11 / 20; top = tabs.isEmpty() ? 34 : 62; bottom = height - 34;
        int x = width / 2 - 154;
        for (AbstractWidget b : tabs) { Component n = b.getMessage(); addRenderableWidget(Button.builder(n, q -> { minecraft.setScreen(back); for (AbstractWidget w : tabs(back.children())) if (w.getMessage().equals(n) && w.active && w instanceof Button z) { z.onPress(); break; } }).bounds(x, 36, 74, 20).build()); x += 78; }
        if (!tabs.isEmpty()) { Button me = addRenderableWidget(Button.builder(t("tab"), b -> {}).bounds(x, 36, 74, 20).build()); me.active = false; }
        int y = height - 27; join = addRenderableWidget(Button.builder(t("join"), b -> join()).bounds(width / 2 - 154, y, 100, 20).build());
        addRenderableWidget(Button.builder(t(all ? "show.all" : "show.same"), b -> { all = !all; from = 0; rebuildWidgets(); }).bounds(width / 2 - 50, y, 100, 20).build());
        addRenderableWidget(Button.builder(t("refresh"), b -> refresh()).bounds(width / 2 + 54, y, 48, 20).build()); addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose()).bounds(width / 2 + 106, y, 48, 20).build());
        if (!loaded && !asking) refresh(); choose();
    }
    private void refresh() {
        if (asking) return; asking = true;
        Board.get().whenComplete((l, e) -> minecraft.execute(() -> {
            asking = false; broken = e != null; loaded = true; if (gone || e != null) return; Map<String, String> mine = Listing.mine(); List<Row> n = new ArrayList<>();
            for (Listing w : l) { ServerData d = known.computeIfAbsent(w.address(), a -> { ServerData s = new ServerData(w.title(), a, ServerData.Type.OTHER); s.setState(ServerData.State.INITIAL); return s; }); n.add(new Row(w, w.against(mine), d)); if (known.size() < 60 && d.state() == ServerData.State.INITIAL) ping(d); }
            n.sort(Comparator.comparing((Row r) -> !r.mods.none()).thenComparing(r -> r.world.title().toLowerCase(java.util.Locale.ROOT))); rows = n; choose();
        }));
    }
    private void ping(ServerData d) {
        d.setState(ServerData.State.PINGING);
        threads.execute(() -> { try { pinger.pingServer(d, () -> {}, () -> d.setState(d.protocol == SharedConstants.getCurrentVersion().getProtocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE)); } catch (Exception e) { d.setState(ServerData.State.UNREACHABLE); } });
    }
    private List<Row> shown() { return all ? rows : rows.stream().filter(r -> r.mods.none()).toList(); }
    private Row chosen() { for (Row r : shown()) if (r.world.id().equals(chosen)) return r; return null; }
    private void choose() { Row r = chosen(); if (join != null) join.active = r != null && r.mods.none(); }
    private void join() { Row r = chosen(); if (r == null || !r.mods.none()) return; StickCraft.LOG.info("Joining an open world"); ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(r.world.address()), new ServerData(r.world.title(), r.world.address(), ServerData.Type.OTHER), false, null); }

    @Override public void tick() { pinger.tick(); if (++ticks % 400 == 0) refresh(); choose(); }
    @Override public void removed() { pinger.removeAll(); }
    @Override public void added() { super.added(); gone = false; }
    @Override public void onClose() { gone = true; threads.shutdownNow(); minecraft.setScreen(back); }

    private int perPage() { return Math.max(1, (bottom - top) / 34); }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        int i = from + (int) Math.floor((my - top) / 34); if (b == 0 && mx >= x0 && mx < x1 - 4 && my >= top && my < top + perPage() * 34 && i < shown().size()) { String id = shown().get(i).world.id(); boolean twice = id.equals(chosen) && net.minecraft.Util.getMillis() - last < 350; last = net.minecraft.Util.getMillis(); if (!id.equals(chosen)) scroll = 0; chosen = id; choose(); if (twice) join(); return true; }
        return super.mouseClicked(mx, my, b);
    }
    private long last;
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) { if (mx < x1) from = Math.max(0, Math.min(shown().size() - perPage(), from - (int) Math.signum(sy))); else scroll = Math.max(0, scroll - (int) Math.signum(sy) * 2); return true; }

    private String cut(String s, int w) { return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - 6) + "..."; }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); if (top < 60) g.drawCenteredString(font, t("heading"), width / 2, 14, 0xFFFFFF); else g.drawCenteredString(font, t("heading"), width / 2, 18, 0xFFFFFF);
        g.fill(x0, top, x1 - 4, bottom, 0x90000000); g.fill(x1, top, x2, bottom, 0x90000000); List<Row> l = shown(); from = Math.max(0, Math.min(from, Math.max(0, l.size() - perPage())));
        if (l.isEmpty()) g.drawWordWrap(font, broken ? t("nolist") : !loaded ? t("looking") : t(rows.isEmpty() ? "none" : "none.same"), x0 + 8, top + 8, x1 - x0 - 20, 0xC4C4C4);
        for (int i = from; i < Math.min(l.size(), from + perPage()); i++) {
            Row r = l.get(i); int y = top + (i - from) * 34; boolean ok = r.mods.none(), on = r.world.id().equals(chosen), over = mx >= x0 && mx < x1 - 4 && my >= y && my < y + 34; int c = ok ? 0xFFFFFF : 0x777777, d = ok ? 0xB8B8B8 : 0x606060;
            g.fill(x0 + 1, y + 1, x1 - 5, y + 33, on ? 0x80507090 : over ? 0x60505050 : 0x30303030); String live = switch (r.live.state()) { case SUCCESSFUL -> r.live.players == null ? "" : r.live.players.online() + "/" + r.live.players.max(); case UNREACHABLE -> t("silent").getString(); case INCOMPATIBLE -> "?"; default -> "..."; };
            g.drawString(font, live, x1 - 10 - font.width(live), y + 4, d); g.drawString(font, cut(r.world.title(), x1 - x0 - 24 - font.width(live)), x0 + 7, y + 4, c);
            g.drawString(font, cut(t("row", r.world.host(), Component.translatable("gameMode." + r.world.mode()), t(r.world.ask() ? "row.ask" : "row.free")).getString(), x1 - x0 - 20), x0 + 7, y + 14, d); if (!ok) g.drawString(font, t("row.other"), x0 + 7, y + 24, 0xA86A60);
        }
        Row r = chosen(); int w = x2 - x1 - 14; if (r == null) { g.drawWordWrap(font, t("pick"), x1 + 7, top + 8, w, 0x909090); return; }
        boolean ok = r.mods.none(); g.drawString(font, cut(t(ok ? "mods.same" : "mods.other").getString(), w), x1 + 7, top + 6, ok ? 0x7DE08A : 0xFF8A7A);
        List<Object[]> lines = new ArrayList<>(); for (String m : r.mods.missing()) lines.add(new Object[]{t("mods.missing", m), 0xC08078}); for (String m : r.mods.other()) lines.add(new Object[]{t("mods.version", Listing.name(m)), 0xB0A070}); for (String m : r.mods.extra()) lines.add(new Object[]{t("mods.extra", Listing.name(m)), 0x9C8878});
        for (String m : r.world.mods().keySet()) if (!r.mods.missing().contains(m) && !r.mods.other().contains(m)) lines.add(new Object[]{Component.literal(Listing.name(m)), ok ? 0xE0E0E0 : 0x666666}); // greyed out unless they're all right
        int fit = (bottom - top - 22) / 10; scroll = Math.min(scroll, Math.max(0, lines.size() - fit)); for (int i = 0; i < Math.min(fit, lines.size() - scroll); i++) g.drawString(font, cut(((Component) lines.get(i + scroll)[0]).getString(), w), x1 + 7, top + 20 + i * 10, (int) lines.get(i + scroll)[1]);
    }
}
