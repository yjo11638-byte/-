package yj.aetherfall.mix;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Folk;

/** Yes and no over the counter, in the same voices. */
@Mixin(AbstractVillager.class)
abstract class Haggle {
   @Inject(method = "getTradeUpdatedSound", at = @At("RETURN"), cancellable = true)
   private void aetherfall$answer(boolean yes, CallbackInfoReturnable<SoundEvent> info) {
      info.setReturnValue(Folk.word(yes));
   }

   @Inject(method = "getNotifyTradeSound", at = @At("RETURN"), cancellable = true)
   private void aetherfall$sold(CallbackInfoReturnable<SoundEvent> info) {
      info.setReturnValue(Folk.word(true));
   }
}
