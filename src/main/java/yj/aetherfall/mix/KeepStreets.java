package yj.aetherfall.mix;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Towns;

/** Nothing is placed, tilled or lit in a town; doors, chests and people still answer. */
@Mixin(ItemStack.class)
abstract class KeepStreets {
   @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
   private void aetherfall$place(UseOnContext context, CallbackInfoReturnable<InteractionResult> info) {
      if (context.getPlayer() != null && Towns.any() && Towns.forbids(context.getPlayer(), context.getLevel(), context.getClickedPos().relative(context.getClickedFace()))) {
         info.setReturnValue(InteractionResult.PASS);
      }
   }
}
