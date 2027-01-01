package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The same for Simple Voice Chat and Sound Physics. Does nothing without them. */
@Pseudo
@Mixin(targets = {"de.maxhenkel.voicechat.voice.client.camera.CameraTracker", "de.maxhenkel.voicechat.voice.client.PositionalAudioUtils", "de.maxhenkel.voicechat.voice.client.speaker.ALSpeakerBase", "com.sonicether.soundphysics.SoundPhysics"})
abstract class VoicesMixin {
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;"), require = 0)
    private static Vec3 stick$ears(Camera c) { return Flat.ears(c.getPosition()); }
}
