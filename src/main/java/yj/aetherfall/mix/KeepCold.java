package yj.aetherfall.mix;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Towns;

/** Hearths and lava do not set a town on fire. */
@Mixin(ServerLevel.class)
abstract class KeepCold {
   @Inject(method = "canSpreadFireAround", at = @At("HEAD"), cancellable = true)
   private void aetherfall$cold(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
      if (Towns.any() && Towns.peaceful((ServerLevel)(Object)this, pos)) {
         info.setReturnValue(false);
      }
   }
}
