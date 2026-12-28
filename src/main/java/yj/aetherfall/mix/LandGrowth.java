package yj.aetherfall.mix;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Towns;

/** No wild trees in the streets, and no ruins below them. */
@Mixin(ChunkGenerator.class)
abstract class LandGrowth {
   @Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
   private void aetherfall$streets(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo info) {
      if (Towns.any() && level.getLevel().dimension() == Level.OVERWORLD && Towns.covers(chunk.getPos().x(), chunk.getPos().z())) {
         info.cancel();
      }
   }

   @Inject(method = "applyBiomeDecoration", at = @At("RETURN"))
   private void aetherfall$islands(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo info) {
      if (Towns.any() && level.getLevel().dimension() == Level.OVERWORLD) {
         Towns.crown(chunk);
      }
   }

   @Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
   private void aetherfall$room(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates, ResourceKey<Level> level, CallbackInfo info) {
      if (Towns.any() && level == Level.OVERWORLD && Towns.crowded(chunk.getPos().x(), chunk.getPos().z())) {
         info.cancel();
      }
   }
}