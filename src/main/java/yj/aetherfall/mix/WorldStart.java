package yj.aetherfall.mix;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Arena;
import yj.aetherfall.Towns;
import yj.aetherfall.Waystone;

/** A new world begins in the port. */
@Mixin(MinecraftServer.class)
abstract class WorldStart {
   @Shadow
   @Final
   protected LevelStorageSource.LevelStorageAccess storageSource;

   @Inject(method = "createLevels", at = @At("HEAD"))
   private void aetherfall$forget(CallbackInfo info) {
      Towns.close();
      Arena.close();
   }

   @Inject(method = "setInitialSpawn", at = @At("HEAD"), cancellable = true)
   private static void aetherfall$port(ServerLevel level, ServerLevelData data, boolean chest, boolean debug, LevelLoadListener listener, CallbackInfo info) {
      if (!debug && Towns.found(level)) {
         Waystone.begin(level, data, listener);
         info.cancel();
      }
   }

   @Inject(method = "createLevels", at = @At("RETURN"))
   private void aetherfall$known(CallbackInfo info) {
      if (!Towns.any()) {
         Towns.open(((MinecraftServer)(Object)this).overworld(), this.storageSource.getDimensionPath(Level.OVERWORLD).resolve("region"));
      }
   }
}