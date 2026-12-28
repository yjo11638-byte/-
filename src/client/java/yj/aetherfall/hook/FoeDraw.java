package yj.aetherfall.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.FoeState;
import yj.aetherfall.FoeView;
import yj.aetherfall.FolkView;

/** Bosses and townspeople are drawn with their own models instead of the mob that carries them. */
@Mixin(LivingEntityRenderer.class)
abstract class FoeDraw extends EntityRenderer<LivingEntity, LivingEntityRenderState> {
   private FoeDraw(EntityRendererProvider.Context context) {
      super(context);
   }

   @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
   private void aetherfall$prepare(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo info) {
      Object foe = FoeView.prepare(entity, state, partial);
      ((FoeState) state).aetherfall$foe(foe != null ? foe : FolkView.prepare(entity, state, partial));
   }

   @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At("HEAD"), cancellable = true)
   private void aetherfall$submit(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera, CallbackInfo info) {
      Object foe = ((FoeState) state).aetherfall$foe();
      if (foe instanceof FoeView.Actor) {
         FoeView.submit(foe, state, pose, out);
         info.cancel();
      } else if (foe != null && FolkView.submit(foe, state, pose)) {
         submitNameDisplay(state, pose, out, camera);
         info.cancel();
      }
   }

   @Inject(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F", at = @At("RETURN"), cancellable = true)
   private void aetherfall$shade(LivingEntityRenderState state, CallbackInfoReturnable<Float> info) {
      if (FolkView.is(((FoeState) state).aetherfall$foe())) {
         info.setReturnValue(info.getReturnValue() * 0.7F);
      }
   }
   @Inject(method = "getBoundingBoxForCulling(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/AABB;", at = @At("RETURN"), cancellable = true)
   private void aetherfall$reach(LivingEntity entity, CallbackInfoReturnable<AABB> info) {
      if (FoeView.isFoe(entity)) {
         info.setReturnValue(FoeView.reach(entity));
      }
   }
}