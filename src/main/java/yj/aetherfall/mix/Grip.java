package yj.aetherfall.mix;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import yj.aetherfall.Body;

/** The server measures how far a blow has to reach to the closest limb of a boss. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class Grip {
   @Shadow
   public ServerPlayer player;

   @Redirect(method = {"handleAttack", "handleInteract"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
   private AABB aetherfall$limb(Entity target) {
      return Body.at(target, this.player);
   }
}