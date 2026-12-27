package yj.aetherfall.hook;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Spells;

/** Intercept mapped press edges in order, before vanilla hotbar bindings see a combat key. */
@Mixin(KeyMapping.class)
abstract class SpellKeys {
  @Inject(method = "set", at = @At("HEAD"), cancellable = true)
  private static void aetherfall$set(InputConstants.Key key, boolean value, CallbackInfo ci) {
    if (Spells.edge(key, value) && value) ci.cancel();
  }

  @Inject(method = "click", at = @At("HEAD"), cancellable = true)
  private static void aetherfall$click(InputConstants.Key key, CallbackInfo ci) {
    if (Spells.claim(key)) ci.cancel();
  }
}
