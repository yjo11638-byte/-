package yj.aetherfall.hook;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Late;

/** The world is drawn, the hand is not. */
@Mixin(GameRenderer.class)
abstract class LateStage {
   @Shadow
   @Final
   private GameRenderState gameRenderState;

   @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", ordinal = 2))
   private void aetherfall$late(DeltaTracker delta, CallbackInfo info) {
      Late.draw(this.gameRenderState.levelRenderState.cameraRenderState.viewRotationMatrix);
   }
}