package yj.aetherfall.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.GearView;

/** Our armour has no layer texture, so the game draws nothing for it; here it gets its real shape. */
@Mixin(HumanoidArmorLayer.class)
abstract class WornGear {
   @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V", at = @At("HEAD"))
   private void aetherfall$wear(PoseStack pose, SubmitNodeCollector out, int light, HumanoidRenderState state, float yRot, float xRot, CallbackInfo info) {
      if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> wearer) {
         GearView.draw(wearer, state, pose, out, light);
      }
   }
}