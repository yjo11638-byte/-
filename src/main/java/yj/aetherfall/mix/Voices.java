package yj.aetherfall.mix;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Folk;

/** The little people hum and chatter with voices of their own. */
@Mixin(Villager.class)
abstract class Voices {
   @Inject(method = "getAmbientSound", at = @At("RETURN"), cancellable = true)
   private void aetherfall$hum(CallbackInfoReturnable<SoundEvent> info) {
      if (info.getReturnValue() != null) {
         info.setReturnValue(Folk.voice((AbstractVillager)(Object)this));
      }
   }

   @Inject(method = "getHurtSound", at = @At("RETURN"), cancellable = true)
   private void aetherfall$ouch(CallbackInfoReturnable<SoundEvent> info) {
      info.setReturnValue(Folk.word(false));
   }
}
