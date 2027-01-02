package dev.stickcraft.mixin;

import com.mojang.authlib.GameProfile;
import dev.stickcraft.open.Door;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.SocketAddress;

/** Somebody's at the door of an open world. */
@Mixin(PlayerList.class)
abstract class DoorMixin {
    @Shadow @Final private MinecraftServer server;
    @Inject(method = "canPlayerLogin", at = @At("HEAD"), cancellable = true)
    private void stick$knock(SocketAddress from, GameProfile who, CallbackInfoReturnable<Component> r) { Component c = Door.knock(server, from, who); if (c != null) r.setReturnValue(c); }
}
