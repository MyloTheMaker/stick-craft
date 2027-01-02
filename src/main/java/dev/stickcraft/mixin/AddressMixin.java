package dev.stickcraft.mixin;

import dev.stickcraft.open.Host;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** e4mc only tells the address of a world in the chat. */
@Mixin(ChatComponent.class)
abstract class AddressMixin {
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
    private void stick$address(Component c, CallbackInfo ci) { Host.heard(c); }
}
