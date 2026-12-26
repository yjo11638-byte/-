package yj.aetherfall;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** Skill props (falling swords, meteors, ...) shown as item displays; the data pack animates and removes them by tag. */
final class Visual {
   // height above the target, upside down, scale
   private static final double[][] SHAPE = {
      {4.0, 1, 1.8}, {10.0, 0, 2.6}, {7.0, 1, 1.5}, {0.0, 0, 1.7}, {7.0, 1, 3.8},
      {0.0, 0, 0.86}, {-1.0, 0, 1.6}, {6.0, 0, 2.2}, {0.6, 0, 2.1}, {-1.4, 0, 2.55}
   };
   private static final CompoundTag[] DATA = new CompoundTag[10];

   private Visual() {
   }

   static String model(int job) {
      double[] s = SHAPE[job - 1];
      return "{Tags:[\"af3\",\"af3_" + job + "\"],brightness:{block:15,sky:15},view_range:0.8f,item_display:\"none\","
         + "item:{id:\"minecraft:carrot_on_a_stick\",count:1,components:{\"minecraft:custom_model_data\":{floats:[" + (7400 + job) + "f]}}},"
         + "transformation:{translation:[0f," + s[0] + "f,0f],left_rotation:[0f,0f," + s[1] + "f," + (1 - s[1]) + "f],"
         + "scale:[" + s[2] + "f," + s[2] + "f," + s[2] + "f],right_rotation:[0f,0f,0f,1f]}}";
   }

   static void show(ServerLevel level, int job, Vec3 at, float yaw) {
      Display.ItemDisplay display = EntityTypes.ITEM_DISPLAY.create(level, EntitySpawnReason.COMMAND);
      if (display != null) {
         try {
            if (DATA[job - 1] == null) {
               DATA[job - 1] = TagParser.parseCompoundFully(model(job));
            }
         } catch (CommandSyntaxException broken) {
            throw new IllegalStateException(broken);
         }
         display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), DATA[job - 1].copy()));
         display.snapTo(at.x, at.y, at.z, yaw, 0.0F);
         level.addFreshEntity(display);
      }
   }
}
