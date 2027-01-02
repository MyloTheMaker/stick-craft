package dev.stickcraft.hosttest;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Only for the test machines, never in the mod itself: opens the world of player one for player two, the way Essential does, but without accounts. */
@Mod(value = "hosttest", dist = Dist.CLIENT)
public final class HostTest {
    public HostTest() { NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
        var mc = Minecraft.getInstance(); var s = mc.getSingleplayerServer();
        if (Boolean.getBoolean("hosttest.noauth")) { if (s != null) s.setUsesAuthentication(false); return; } // the world is opened by hand
        if (s != null && mc.player != null && mc.player.tickCount > 100 && !s.isPublished()) { s.setUsesAuthentication(false); System.out.println("HOSTTEST open: " + s.publishServer(GameType.CREATIVE, true, 25565)); s.setUsesAuthentication(false); }
    }); }
}
