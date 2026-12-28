package yj.aetherfall.hook;

import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Relief;

/** Only asked for by shader packs, and only answered where no resource pack has a map of its own. */
@Mixin(MultiPackResourceManager.class)
abstract class Bumps {
   @Inject(method = "getResource", at = @At("RETURN"), cancellable = true)
   private void aetherfall$bumps(Identifier wanted, CallbackInfoReturnable<Optional<Resource>> info) {
      if (info.getReturnValue().isEmpty() && wanted.getPath().endsWith("_n.png")) {
         info.setReturnValue(Relief.of((ResourceManager)this, wanted));
      }
   }
}