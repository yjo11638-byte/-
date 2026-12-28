package yj.aetherfall.mix;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Towns;

/** Monsters and herds stay outside the walls; fish may swim in the harbour. */
@Mixin(NaturalSpawner.class)
abstract class Calm {
   @Inject(method = "isValidSpawnPostitionForType", at = @At("HEAD"), cancellable = true)
   private static void aetherfall$calm(ServerLevel level, MobCategory category, StructureManager structures, ChunkGenerator generator, MobSpawnSettings.SpawnerData data, BlockPos.MutableBlockPos pos, double near, CallbackInfoReturnable<Boolean> info) {
      if (category != MobCategory.WATER_AMBIENT && category != MobCategory.WATER_CREATURE && Towns.any() && Towns.peaceful(level, pos)) {
         info.setReturnValue(false);
      }
   }

   @Inject(method = "spawnMobsForChunkGeneration", at = @At("HEAD"), cancellable = true)
   private static void aetherfall$herds(ServerLevelAccessor level, Holder<Biome> biome, ChunkPos chunk, RandomSource random, CallbackInfo info) {
      if (Towns.any() && level.getLevel().dimension() == net.minecraft.world.level.Level.OVERWORLD && Towns.covers(chunk.x(), chunk.z())) {
         info.cancel();
      }
   }
}