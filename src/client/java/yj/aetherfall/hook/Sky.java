package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class Sky {
  // Client only. The weather clock keeps running. Leave the world border and
  // other players' cameras alone, resume rain on the first frame out of the veil.
  @Inject(method = "addWeatherPass", at = @At("HEAD"), cancellable = true)
  private void aetherfall$weather(CallbackInfo ci) {
    if (Rite.maskRain()) ci.cancel();
  }

  @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
  private void aetherfall$Sky(CallbackInfo ci) {
    if (Rite.veil()) ci.cancel();
  }
}
