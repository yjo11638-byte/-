package yj.aetherfall.mix;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Arena;
import yj.aetherfall.Towns;

/** Towns are laid into the land when caves are done and before anything grows. */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class LandShape {
   @Inject(method = "applyCarvers", at = @At("RETURN"))
   private void aetherfall$towns(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, CallbackInfo info) {
      if (Towns.any() && region.getLevel().dimension() == Level.OVERWORLD) {
         Towns.shape(chunk);
      } else if (region.getLevel().dimension() == Arena.DIM) {
         Arena.shape(chunk);
      }
   }
}