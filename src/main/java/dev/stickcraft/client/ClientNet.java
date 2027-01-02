package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What this client knows: my own look (kept in config/stickcraft.txt) and everybody else's. */
public final class ClientNet {
    private ClientNet() {}

    public record Seen(StickProfile look, int power) {}
    private static final Map<UUID, Seen> LOOKS = new HashMap<>();
    /** Mine, as in the editor. */
    public static StickProfile mine = new StickProfile();
    public static int powers, active = -1;

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/stickcraft.txt"); }
    static void load() { try { StickProfile p = StickProfile.parse(Files.readString(file())); if (p != null) mine = p; } catch (Exception e) { /* the first time */ } }
    /** Keeps my look and tells everyone. */
    static void save() {
        try { Files.createDirectories(file().getParent()); Files.writeString(file(), mine.code()); } catch (Exception e) { StickCraft.LOG.warn("Couldn't save your stick figure", e); }
        tell();
    }
    static void tell() { Player p = Minecraft.getInstance().player; if (p != null) PacketDistributor.sendToServer(new Net.Look(p.getUUID(), mine.code(), 0)); }
    static void forget() { LOOKS.clear(); powers = 0; active = -1; Anim.ALL.clear(); }

    public static void look(Net.Look m) { StickProfile p = StickProfile.parse(m.code()); if (p == null) LOOKS.remove(m.who()); else LOOKS.put(m.who(), new Seen(p, m.power())); }
    public static void went(boolean ok) { Outing.went(ok); }
    public static void known(Net.Known m) { powers = m.bits(); active = m.active(); }
    public static void doing(Net.Doing m) { var l = Minecraft.getInstance().level; if (l == null) return; var e = l.getEntity(m.entity()); if (e != null && e != Minecraft.getInstance().player) Anim.of(e).start(m.what(), m.arg()); }
    /** Null for an ordinary player. */
    public static Seen of(Player p) { return LOOKS.get(p.getUUID()); }
    static void act(int what, int arg) { PacketDistributor.sendToServer(new Net.Act(what, arg)); }
    public static void openFile(dev.stickcraft.item.FileRef f) { Minecraft mc = Minecraft.getInstance(); if (mc.player == null) return; if (!f.owner().equals(mc.player.getUUID())) mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stickcraft.file.other"), true); else mc.setScreen(new FileScreen(f)); }
    public static void openStaff(net.minecraft.world.InteractionHand h) { Minecraft.getInstance().setScreen(dev.stickcraft.item.Staffs.is(Minecraft.getInstance().player.getItemInHand(h)) ? new StaffScreen(h) : new StaffLookScreen(h, null)); }
    public static void openDesktop() { DesktopLink.open(); }
}
