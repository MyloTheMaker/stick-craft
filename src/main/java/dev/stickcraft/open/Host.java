package dev.stickcraft.open;

import dev.stickcraft.StickCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Your own world, open to everyone. e4mc gives it an address on its relay, and it's written on the board for as long as it's open. */
@EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
public final class Host {
    private Host() {}
    public enum State { CLOSED, OPENING, OPEN, FAILED }
    public static State state = State.CLOSED; public static String why = "", title = ""; public static GameType mode = GameType.SURVIVAL; public static boolean ask = true;
    private static String id = ""; private static volatile String address; private static int ticks; private static IntegratedServer server;

    public static boolean relay() { return ModList.get().isLoaded("e4mc"); }
    /** From the chat. */
    public static void heard(Component c) {
        if (!relay()) return;
        c.visit((style, text) -> { ClickEvent e = style.getClickEvent(); if (e != null && e.getAction() == ClickEvent.Action.COPY_TO_CLIPBOARD && e.getValue().matches("[a-z0-9.-]+\\.e4mc\\.link(:\\d+)?")) address = e.getValue(); return Optional.empty(); }, Style.EMPTY);
    }

    // e4mc has nothing for other mods to call
    private static Object get(Object of, Class<?> c, String n) throws ReflectiveOperationException { Field f = c.getDeclaredField(n); f.setAccessible(true); return f.get(of); }
    private static Object session() { try { return get(null, Class.forName("link.e4mc.E4mcClient"), "session"); } catch (ReflectiveOperationException | LinkageError e) { return null; } }
    private static String session(Object s) { try { return s == null ? "" : String.valueOf(get(s, s.getClass(), "state")); } catch (ReflectiveOperationException e) { return ""; } }
    /** Strangers only ever see the relay, not your own address: no direct connections as long as the world is open to everyone. */
    private static boolean onlyRelay(boolean on) {
        try {
            Class<?> c = Class.forName("link.e4mc.Config"); Object v = get(get(null, c, "INSTANCE"), c, "dialtoneHostEnabled");
            for (var m : v.getClass().getMethods()) if (m.getName().equals(on ? "setOverride" : "removeOverride") && m.getParameterCount() == (on ? 1 : 0)) { m.setAccessible(true); if (on) m.invoke(v, false); else m.invoke(v); return !on || Boolean.FALSE.equals(v.getClass().getMethod("value").invoke(v)); }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { StickCraft.LOG.warn("e4mc isn't what it was", e); }
        return false;
    }
    private static void stopSession() { Object s = session(); if (s != null) try { s.getClass().getMethod("stop").invoke(s); } catch (ReflectiveOperationException e) { StickCraft.LOG.warn("Couldn't close the relay", e); } }
    private static void again() throws ReflectiveOperationException {
        Object s = session(); Class<?> c = s.getClass(); var k = c.getConstructors()[0]; Object n = k.newInstance(get(s, c, "handler"), get(s, c, "group"));
        Field f = Class.forName("link.e4mc.E4mcClient").getDeclaredField("session"); f.setAccessible(true); f.set(null, n); c.getMethod("startAsync").invoke(n);
    }

    private static void fail(String k) { StickCraft.LOG.warn("The world didn't open: {}", k); state = State.FAILED; why = k; Door.close(); if (relay()) { stopSession(); onlyRelay(false); } }
    private static boolean wasOpen;
    public static void open(String called, GameType visitors, boolean asks) {
        Minecraft mc = Minecraft.getInstance(); server = mc.getSingleplayerServer(); if (server == null || state == State.OPEN || state == State.OPENING) return;
        title = Listing.clean(called, 32); mode = visitors; ask = asks; id = UUID.randomUUID().toString().replace("-", "").substring(0, 16); ticks = 0; state = State.OPENING; why = "";
        if (!relay()) { fail("relay"); return; }
        if (!server.usesAuthentication() && !Board.testing()) { fail("account"); return; } // otherwise anybody could come in as anybody
        if (!onlyRelay(true)) { fail("relay_changed"); return; }
        Door.open(server, asks); wasOpen = server.isPublished(); address = null;
        if (wasOpen) stopSession(); // by Essential or by hand: it gets a new address, without the direct way in
        else { server.publishServer(mode, false, HttpUtil.getAvailablePort()); if (!server.isPublished()) { fail("lan"); return; } }
        server.getPlayerList().setAllowCommandsForAllPlayers(false); // also if Essential or the LAN screen had said yes
    }
    private static boolean restarted;
    private static Listing listing(boolean closed) { return new Listing(id, address == null ? "" : address, title.isEmpty() ? Minecraft.getInstance().getUser().getName() : title, Minecraft.getInstance().getUser().getName(), mode.getName(), ask, closed, Listing.mine(), 0); }

    @SubscribeEvent static void tick(ClientTickEvent.Post e) {
        if (state != State.OPENING && state != State.OPEN) { restarted = false; return; }
        if (server == null || Minecraft.getInstance().getSingleplayerServer() != server) { close(); return; }
        ticks++;
        if (state == State.OPENING) {
            if (wasOpen && !restarted) { String s = session(session()); if (session() == null) { fail("relay_changed"); return; } if (s.equals("STOPPED") || ticks > 100) try { address = null; restarted = true; again(); } catch (ReflectiveOperationException | RuntimeException x) { StickCraft.LOG.warn("e4mc", x); fail("relay_changed"); } return; }
            if (address != null) {
                if (listing(false).write().length() > Listing.MOST) { fail("many"); return; }
                state = State.OPEN; ticks = 0; StickCraft.LOG.info("Open to everyone"); Board.put(listing(false)).thenAccept(ok -> { if (!ok) Minecraft.getInstance().execute(() -> { if (state == State.OPEN) why = "board"; }); });
            } else if (ticks > 20 * 40 || ticks > 100 && session(session()).equals("UNHEALTHY")) fail("relay_down");
            return;
        }
        String s = session(session()); if (ticks % 100 == 0 && (s.equals("STOPPED") || s.equals("UNHEALTHY") || s.isEmpty())) { StickCraft.LOG.warn("The relay is gone"); Board.put(listing(true)); fail("relay_down"); return; }
        if (ticks % (20 * 200) == 0) Board.put(listing(false)).thenAccept(ok -> Minecraft.getInstance().execute(() -> { if (state == State.OPEN) why = ok ? "" : "board"; })); // still here
    }
    public static void close() {
        if (state == State.OPEN) { var f = Board.put(listing(true)); if (server == null || !server.isRunning()) try { f.get(2, TimeUnit.SECONDS); } catch (Exception x) { /* it forgets by itself */ } }
        if (state == State.OPEN || state == State.OPENING) { stopSession(); onlyRelay(false); }
        state = State.CLOSED; why = ""; Door.close(); server = null; address = null;
    }
    @SubscribeEvent static void stopping(ServerStoppingEvent e) { if (e.getServer() == server && state == State.OPEN) { Listing l = listing(true); try { Board.put(l).get(2, TimeUnit.SECONDS); } catch (Exception x) { /* it forgets by itself */ } } }
    /** Everyone but you. */
    public static java.util.List<ServerPlayer> visitors() { var s = Minecraft.getInstance().getSingleplayerServer(); return s == null ? java.util.List.of() : s.getPlayerList().getPlayers().stream().filter(p -> !s.isSingleplayerOwner(p.getGameProfile())).toList(); }
}
