package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class Stage {
  @Inject(
      method = "renderLevel",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
              shift = At.Shift.AFTER))
  private void aetherfall$Stage(
      CallbackInfo ci,
      @com.llamalad7.mixinextras.sugar.Local(index = 10) org.joml.Matrix4f projection) {
    Rite.draw((GameRenderer) (Object) this, projection);
    yj.aetherfall.Spells.draw((GameRenderer) (Object) this, projection);
  }

  @Inject(method = "renderLevel", at = @At("RETURN"))
  private void aetherfall$after(CallbackInfo ci) {
    Rite.after((GameRenderer) (Object) this);
  }
}
