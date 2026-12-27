package yj.aetherfall.mix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class PauseMob {
  @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
  private void aetherfall$time(Entity e, CallbackInfo ci) {
    if (e instanceof Mob mob
        && mob.isAlive()
        && yj.aetherfall.Mage.frozen((ServerLevel) (Object) this, mob.getUUID())) ci.cancel();
  }
}
