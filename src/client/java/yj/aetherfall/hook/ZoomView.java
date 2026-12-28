package yj.aetherfall.hook;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Zoom;

@Mixin(Camera.class)
abstract class ZoomView {
   @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
   private void aetherfall$zoom(float partial, CallbackInfoReturnable<Float> info) {
      info.setReturnValue(Zoom.angle(info.getReturnValueF()));
   }
}