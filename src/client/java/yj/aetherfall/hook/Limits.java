package yj.aetherfall.hook;

import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.FoeView;

/** F3 + B shows what can really be hit on a boss. */
@Mixin(EntityHitboxDebugRenderer.class)
abstract class Limits {
   @Inject(method = "showHitboxes", at = @At("HEAD"), cancellable = true)
   private void aetherfall$limbs(Entity entity, float partial, boolean server, CallbackInfo info) {
      if (!server && FoeView.isFoe(entity)) {
         FoeView.limits(entity);
         info.cancel();
      }
   }
}