package yj.aetherfall;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

/**
 * Towns are drawn into new land only. When they are drawn better, a world that has them already keeps the old ones until somebody asks for new:
 * then the ground they stand on is put aside before the world is read, and is made again when the first traveller comes near.
 */
public final class Rebuild {
   /** Counts how often the towns were drawn anew. */
   static final int EDITION = 2;
   private static final String[] FOLDERS = {"region", "entities", "poi"};
   private static int fresh;

   private Rebuild() {
   }

   private static Towns.Store store(MinecraftServer server) {
      return server.getDataStorage().computeIfAbsent(Towns.Store.TYPE);
   }

   /** Every town of this world is to be built again the next time the world is opened. */
   static void ask(MinecraftServer server) {
      Towns.Store store = store(server);
      store.all.putBoolean("again", true);
      store.setDirty();
   }

   /** Before the first chunk is read. */
   static void carry(ServerLevel level, Path regions) {
      fresh = 0;
      Towns.Store store = store(level.getServer());
      if (!store.all.getBooleanOr("again", false)) {
         return;
      }
      long start = System.nanoTime();
      Path keep = regions.resolveSibling("aetherfall-before-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
      try {
         for (Towns.Site site : Towns.sites()) {
            save(site, regions, keep);
         }
         int gone = 0;
         for (Towns.Site site : Towns.sites()) {
            gone += clear(site, regions);
            fresh |= 1 << site.town();
         }
         store.all.remove("again");
         store.all.putInt("edition", EDITION);
         store.setDirty();
         level.getServer().getDataStorage().saveAndJoin();
         System.out.printf("[aetherfall] towns make room for new ones: %d chunks, kept in %s, %d ms%n", gone, keep.getFileName(), (System.nanoTime() - start) / 1000000);
      } catch (IOException e) {
         System.err.println("[aetherfall] the towns could not be cleared: " + e);
      }
   }

   private static void save(Towns.Site site, Path regions, Path keep) throws IOException {
      for (String folder : FOLDERS) {
         Path from = regions.resolveSibling(folder);
         Set<String> names = new HashSet<>();
         for (int x = site.x() >> 4; x < site.x() + site.wide() >> 4; x++) {
            for (int z = site.z() >> 4; z < site.z() + site.deep() >> 4; z++) {
               names.add("r." + (x >> 5) + "." + (z >> 5) + ".mca");
               names.add("c." + x + "." + z + ".mcc");
            }
         }
         for (String name : names) {
            if (Files.exists(from.resolve(name))) {
               Files.createDirectories(keep.resolve(folder));
               Files.copy(from.resolve(name), keep.resolve(folder).resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
   }

   private static int clear(Towns.Site site, Path regions) throws IOException {
      int gone = 0;
      for (String folder : FOLDERS) {
         Path from = regions.resolveSibling(folder);
         int x0 = site.x() >> 4, z0 = site.z() >> 4, x1 = (site.x() + site.wide() >> 4) - 1, z1 = (site.z() + site.deep() >> 4) - 1;
         for (int rx = x0 >> 5; rx <= x1 >> 5; rx++) {
            for (int rz = z0 >> 5; rz <= z1 >> 5; rz++) {
               Path file = from.resolve("r." + rx + "." + rz + ".mca");
               if (!Files.exists(file)) {
                  continue;
               }
               try (RegionFile region = new RegionFile(new RegionStorageInfo("aetherfall", Level.OVERWORLD, folder), file, from, false)) {
                  for (int x = Math.max(x0, rx << 5); x <= Math.min(x1, (rx << 5) + 31); x++) {
                     for (int z = Math.max(z0, rz << 5); z <= Math.min(z1, (rz << 5) + 31); z++) {
                        ChunkPos at = new ChunkPos(x, z);
                        if (region.hasChunk(at)) {
                           region.clear(at);
                           gone += folder.equals("region") ? 1 : 0;
                        }
                     }
                  }
               }
            }
         }
      }
      return gone;
   }

   /** Whoever slept in a house that is gone wakes on the square; whoever may, hears once that there are new towns to be had. */
   static void greet(ServerPlayer player) {
      Towns.Site site = Towns.within(player.level(), player.blockPosition());
      if (site != null && ((fresh & 1 << site.town()) != 0 || player.isInWall())) {
         int[] at = site.plan().ints("spawn");
         Waystone.stand(player, site.town(), at[0], at[1], at[2], at[3], 0);
      }
      MinecraftServer server = player.level().getServer();
      Towns.Store store = store(server);
      if (Towns.any() && store.all.getIntOr("edition", 1) < EDITION && store.all.getIntOr("noticed", 1) < EDITION && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
         store.all.putInt("noticed", EDITION);
         store.setDirty();
         player.sendSystemMessage(Component.literal("마을이 새롭게 바뀌었습니다. 이 월드의 마을도 새로 지으려면 ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("/aetherfall rebuild").withStyle(ChatFormatting.GOLD)).append(Component.literal(" 를 입력하세요.").withStyle(ChatFormatting.GRAY)));
      }
   }
}