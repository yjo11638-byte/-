package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class View {
  @Inject(method = "alignWithEntity", at = @At("RETURN"))
  private void aetherfall$View(CallbackInfo ci) {
    Rite.dolly((Camera) (Object) this);
  }
}
