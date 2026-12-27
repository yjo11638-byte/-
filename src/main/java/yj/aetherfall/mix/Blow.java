package yj.aetherfall.mix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Foes;

/** The plain blow of a giant is a real swing that lands later, not a touch that hurts at once. */
@Mixin(Mob.class)
abstract class Blow {
   @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
   private void aetherfall$swing(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> info) {
      if (Foes.swings((Mob)(Object)this, target)) {
         info.setReturnValue(false);
      }
   }
}
