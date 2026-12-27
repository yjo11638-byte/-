package yj.aetherfall.hook;

import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.FoeView;

/** The bodies of the bosses join the solid things of the world, before glass, water and light are laid over them. */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
abstract class FoeStage {
   @Inject(method = "executeSolid()V", at = @At("TAIL"))
   private void aetherfall$bosses(CallbackInfo info) {
      FoeView.bodies();
   }
}