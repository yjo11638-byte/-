package yj.aetherfall.hook;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Hands;

@Mixin(Minecraft.class)
abstract class UseKey {
   @Shadow
   private int rightClickDelay;

   @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
   private void aetherfall$use(CallbackInfo info) {
      if (Hands.use()) {
         this.rightClickDelay = 4;
         info.cancel();
      }
   }
}
