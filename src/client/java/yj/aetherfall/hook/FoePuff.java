package yj.aetherfall.hook;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.FoeView;

/** A fallen giant burns away in its own fire, the white puff of small mobs would spoil it. */
@Mixin(LivingEntity.class)
abstract class FoePuff {
   @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
   private void aetherfall$puff(CallbackInfo info) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (self.level().isClientSide() && FoeView.isFoe(self)) {
         info.cancel();
      }
   }
}
