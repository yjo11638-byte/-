package yj.aetherfall.mix;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import yj.aetherfall.Towns;

/** Blasts leave the houses of a town standing. */
@Mixin(ServerExplosion.class)
abstract class KeepPeace {
   @Shadow
   @Final
   private ServerLevel level;

   @ModifyVariable(method = {"interactWithBlocks", "createFire"}, at = @At("HEAD"), argsOnly = true)
   private List<BlockPos> aetherfall$spare(List<BlockPos> hit) {
      return Towns.any() ? new java.util.ArrayList<>(hit.stream().filter(pos -> !Towns.peaceful(this.level, pos)).toList()) : hit;
   }
}
