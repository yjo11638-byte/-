package yj.aetherfall.mix;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Arena;
import yj.aetherfall.Towns;

/** Nobody digs or pours in a town. */
@Mixin(Player.class)
abstract class KeepWalls {
   @Inject(method = "blockActionRestricted", at = @At("HEAD"), cancellable = true)
   private void aetherfall$dig(Level level, BlockPos pos, GameType type, CallbackInfoReturnable<Boolean> info) {
      Player self = (Player)(Object)this;
      if (Towns.forbids(self, level, pos)) {
         if (self instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.literal(level.dimension() == Arena.DIM ? "이곳은 부술 수 없습니다" : "마을 안에서는 부술 수 없습니다").withColor(0xFF8A7A));
         }
         info.setReturnValue(true);
      }
   }

   @Inject(method = "mayUseItemAt", at = @At("HEAD"), cancellable = true)
   private void aetherfall$pour(BlockPos pos, Direction side, ItemStack stack, CallbackInfoReturnable<Boolean> info) {
      Player self = (Player)(Object)this;
      if (Towns.forbids(self, self.level(), pos)) {
         info.setReturnValue(false);
      }
   }
}
