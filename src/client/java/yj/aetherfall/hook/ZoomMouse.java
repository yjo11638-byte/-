package yj.aetherfall.hook;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Zoom;

@Mixin(MouseHandler.class)
abstract class ZoomMouse {
   @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
   private void aetherfall$wheel(long window, double x, double y, CallbackInfo info) {
      if (Zoom.wheel(y)) {
         info.cancel();
      }
   }

   @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 0)
   private double aetherfall$calmX(double turn) {
      return Zoom.calm(turn);
   }

   @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 1)
   private double aetherfall$calmY(double turn) {
      return Zoom.calm(turn);
   }
}