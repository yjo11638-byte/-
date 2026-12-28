package yj.aetherfall.mix;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Townsfolk;

/** The people of a town talk back. */
@Mixin(Villager.class)
abstract class Meeting {
   @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
   private void aetherfall$meet(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> info) {
      InteractionResult said = Townsfolk.meet((Villager)(Object)this, player);
      if (said != null) {
         info.setReturnValue(said);
      }
   }
}
