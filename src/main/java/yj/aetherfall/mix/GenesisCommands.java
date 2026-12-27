package yj.aetherfall.mix;

import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class GenesisCommands {
  @Inject(method = "<init>", at = @At("RETURN"))
  private void genesis$register(CallbackInfo ci) {
    genesis.Authority.register((Commands) (Object) this);
  }
}
