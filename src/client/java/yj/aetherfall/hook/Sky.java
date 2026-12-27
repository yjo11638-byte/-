package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class Sky {
  @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
  private void aetherfall$Sky(CallbackInfo ci) {
    if (Rite.veil()) ci.cancel();
  }
}
