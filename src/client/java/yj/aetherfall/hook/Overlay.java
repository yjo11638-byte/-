package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.multiplayer.chat.ChatListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
abstract class Overlay {
  @Inject(method = "handleOverlay", at = @At("HEAD"), cancellable = true)
  private void aetherfall$Overlay(net.minecraft.network.chat.Component text, CallbackInfo ci) {
    if (Rite.accept(text)) ci.cancel();
  }
}
