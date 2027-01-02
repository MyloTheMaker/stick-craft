package dev.stickcraft.open;

import com.google.gson.Gson;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.stickcraft.StickCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.net.SocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Who may come into an open world. Blocked people stay out of every world of yours that's open. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Door {
    private Door() {}
    public static volatile boolean open, ask; private static MinecraftServer server;
    private static final Set<UUID> LET_IN = ConcurrentHashMap.newKeySet(); private static final Map<UUID, Long> ASKED = new ConcurrentHashMap<>(); private static final Map<String, GameProfile> KNOCKING = new ConcurrentHashMap<>();
    private static Map<String, String> blocked;
    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("stickcraft-blocked.json"); }
    @SuppressWarnings("unchecked") public static synchronized Map<String, String> blocked() {
        if (blocked == null) { blocked = new LinkedHashMap<>(); try { if (Files.exists(file())) blocked.putAll(new Gson().fromJson(Files.readString(file()), HashMap.class)); } catch (IOException | RuntimeException e) { StickCraft.LOG.warn("Couldn't read who's blocked", e); } }
        return blocked;
    }
    public static synchronized void block(UUID id, String name, boolean on) {
        if (on) { blocked().put(id.toString(), name); LET_IN.remove(id); } else blocked().remove(id.toString());
        try { Files.writeString(file(), new Gson().toJson(blocked())); } catch (IOException e) { StickCraft.LOG.warn("Couldn't keep who's blocked", e); }
    }

    public static void open(MinecraftServer s, boolean asks) { server = s; LET_IN.clear(); ASKED.clear(); KNOCKING.clear(); ask = asks; open = true; for (ServerPlayer p : s.getPlayerList().getPlayers()) LET_IN.add(p.getUUID()); }
    public static void close() { open = false; server = null; }

    /** Surely no stranger: somebody in the same house, or a friend that Essential let in. Anybody else has to ask, also if we can't tell how they came. */
    private static boolean near(SocketAddress a) {
        if (a instanceof java.net.InetSocketAddress i) { var n = i.getAddress(); return n != null && !a.getClass().getName().startsWith("link.e4mc") && (n.isLoopbackAddress() || n.isSiteLocalAddress() || n.isLinkLocalAddress()); }
        return a instanceof io.netty.channel.local.LocalAddress || a.getClass().getName().startsWith("gg.essential");
    }
    /** Null: come in. */
    public static Component knock(MinecraftServer s, SocketAddress from, GameProfile who) {
        if (!open || s != server || s.isSingleplayerOwner(who)) return null;
        if (blocked().containsKey(who.getId().toString())) return Component.translatable("stickcraft.open.no");
        if (!ask || LET_IN.contains(who.getId()) || near(from)) return null;
        long now = System.currentTimeMillis(); Long last = ASKED.get(who.getId());
        if ((last == null || now - last > 20000) && ASKED.size() < 500) {
            ASKED.put(who.getId(), now); KNOCKING.put(who.getName(), who);
            MutableComponent c = Component.translatable("stickcraft.open.knock", Component.literal(who.getName()).withStyle(ChatFormatting.YELLOW)).append(" ").append(button("let", who, ChatFormatting.GREEN)).append(" ").append(button("block", who, ChatFormatting.RED));
            s.execute(() -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) if (s.isSingleplayerOwner(p.getGameProfile())) { p.sendSystemMessage(c); p.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.4f); } });
        }
        return Component.translatable("stickcraft.open.asked");
    }
    private static Component button(String what, GameProfile who, ChatFormatting c) { return Component.translatable("stickcraft.open." + what).withStyle(s -> s.withColor(c).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/openworld " + what + " " + who.getName()))); }

    public static void let(GameProfile who) { LET_IN.add(who.getId()); }
    public static void kick(MinecraftServer s, UUID id, boolean andBlock) {
        ServerPlayer p = s.getPlayerList().getPlayer(id); if (p == null || s.isSingleplayerOwner(p.getGameProfile())) return;
        LET_IN.remove(id); ASKED.remove(id); if (andBlock) block(id, p.getGameProfile().getName(), true); p.connection.disconnect(Component.translatable(andBlock ? "stickcraft.open.no" : "stickcraft.open.kicked"));
    }
    @SubscribeEvent static void commands(RegisterCommandsEvent e) {
        var c = Commands.literal("openworld").requires(s -> s.getEntity() instanceof ServerPlayer p && s.getServer().isSingleplayerOwner(p.getGameProfile()));
        for (boolean b : new boolean[]{false, true}) c.then(Commands.literal(b ? "block" : "let").then(Commands.argument("name", StringArgumentType.word()).executes(x -> {
            String n = StringArgumentType.getString(x, "name"); GameProfile who = KNOCKING.get(n); ServerPlayer here = x.getSource().getServer().getPlayerList().getPlayerByName(n); if (who == null && here != null) who = here.getGameProfile();
            if (who == null) { x.getSource().sendFailure(Component.translatable("stickcraft.open.nobody", n)); return 0; }
            if (b) { block(who.getId(), n, true); kick(x.getSource().getServer(), who.getId(), true); } else let(who);
            x.getSource().sendSuccess(() -> Component.translatable(b ? "stickcraft.open.blocked" : "stickcraft.open.letin", n), false); return 1;
        })));
        e.getDispatcher().register(c);
    }
}
