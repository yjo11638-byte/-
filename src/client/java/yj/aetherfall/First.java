package yj.aetherfall;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Settings of the game that get in the way of this mod are changed once; whoever changes them back is left alone. */
final class First {
   private First() {
   }

   static void start(Minecraft minecraft) {
      Path file = FabricLoader.getInstance().getConfigDir().resolve("aetherfall.properties");
      Properties done = new Properties();
      if (Files.exists(file)) {
         try (Reader in = Files.newBufferedReader(file)) {
            done.load(in);
         } catch (IOException | IllegalArgumentException damaged) {
            done.clear();
         }
      }
      int before = done.size();
      if (!done.containsKey("fade")) {
         // new land that slowly takes on colour makes whole houses look like ghosts in a town
         if (minecraft.options.chunkSectionFadeInTime().get() == 0.75) {
            minecraft.options.chunkSectionFadeInTime().set(0.0);
         }
         done.setProperty("fade", "done");
      }
      if (!done.containsKey("reload")) {
         // Iris reads its shaders again with R, the key of the third skill
         for (KeyMapping key : minecraft.options.keyMappings) {
            if (key.getName().equals("iris.keybind.reload")) {
               if (key.isDefault()) {
                  key.setKey(InputConstants.UNKNOWN);
                  KeyMapping.resetMapping();
               }
               done.setProperty("reload", "done");
            }
         }
      }
      if (done.size() == before) {
         return;
      }
      minecraft.options.save();
      try {
         Files.createDirectories(file.getParent());
         try (Writer out = Files.newBufferedWriter(file)) {
            done.store(out, "Aetherfall: settings that were already adjusted once");
         }
      } catch (IOException denied) {
         System.err.println("[aetherfall] cannot write " + file + ": " + denied);
      }
   }
}
