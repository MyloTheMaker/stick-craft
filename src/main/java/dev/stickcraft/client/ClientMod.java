package dev.stickcraft.client;

import dev.stickcraft.StickCraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Puts the settings behind the "Config" button in the list of mods. */
@Mod(value = StickCraft.ID, dist = Dist.CLIENT)
public final class ClientMod {
    static ModContainer container;
    public ClientMod(ModContainer c) { container = c; c.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new); }
}
