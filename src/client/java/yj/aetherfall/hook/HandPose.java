package yj.aetherfall.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Hands;

@Mixin(ItemInHandRenderer.class)
abstract class HandPose {
   @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
   private void aetherfall$pose(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
      PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
      if (hand == InteractionHand.MAIN_HAND && Hands.pose((ItemInHandRenderer) (Object) this, stack, pose, collector, light, partial)) {
         info.cancel();
      }
   }
}
