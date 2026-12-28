package yj.aetherfall;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The towns of Aetherfall. They are too big for structures, so they are laid into the land while it is made. */
public final class Towns {
   static final int MARGIN = 64, KEEP_OUT = 128, SEA = 62;
   /** Blocks between the middles of two towns, and between the port and any other. */
   static final int APART = 1800, FROM_PORT = 1300;
   static final String[] KEYS = {"lumenar", "frost", "sylva", "zahra", "aeria", "karak", "hanabi"};
   static final String[] NAMES = {"루미나르", "프로스트헬름", "실바렌", "자하라", "아에리아", "카라크둠", "하나비라"};
   static final String[] AREAS = {"여명의 항구도시", "설원의 요새", "거목의 숲마을", "사막의 오아시스 도시", "구름 위의 하늘섬", "심연의 대장간", "벚꽃 온천마을"};
   static final int[] COLORS = {0xFFD27A, 0x8FDCFF, 0x8CF0A0, 0xFFB35A, 0xC9B8FF, 0xFF7A48, 0xFFA8D0};
   static final String[] TELLS = {
      "바다를 향해 네 단으로 솟은 대륙 최대의 도시. 별의 대성당 아래 범선이 드나들고, 모든 모험이 이 광장에서 시작됩니다.",
      "빙하를 등지고 선 북부 전사들의 요새. 세 겹 지붕의 연회장에서는 불이 꺼진 적이 없습니다.",
      "하늘을 가리는 거목 위에 엘프들이 지은 마을. 집과 집이 구름다리로 이어집니다.",
      "모래바다 한가운데 샘을 둘러싼 황금 돔의 도시. 해가 지면 천 개의 등불이 켜집니다.",
      "사슬과 다리로 묶인 섬들이 하늘에 떠 있습니다. 비행선을 놓치지 마세요.",
      "땅을 파고 내려간 드워프들의 대장간. 용암 위에 세계의 모루가 매달려 있습니다.",
      "벚꽃과 온천의 마을. 오층탑의 종소리가 골짜기를 채웁니다."
   };
   private static final Rotation[] TURN = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
   private static final Plan[] PLANS = new Plan[KEYS.length];
   private static final Site[] NONE = {};

   private static volatile Site[] sites = NONE;
   /** Whether towns are guarded against digging and building. */
   static volatile boolean guarded = true;

   private Towns() {
   }

   // ---- what a town looks like ------------------------------------------------------------------------------------

   /** One drawn town, read from the jar once and never changed. */
   static final class Plan {
      final String key, name, area;
      final int sx, sz, y0, height, sea;
      final BlockState[][] states = new BlockState[4][];
      /** Height of the ground along the north, south, west and east edge. */
      final int[][] rims = new int[4][];
      final byte[][] chunks;
      final JsonObject meta;
      final boolean floats;

      Plan(String key) throws IOException {
         this.key = key;
         try (InputStream raw = Towns.class.getResourceAsStream("/data/aetherfall/town/" + key + ".town")) {
            if (raw == null) {
               throw new IOException("no such town: " + key);
            }
            DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16));
            if (in.readInt() != 0x41465431) {
               throw new IOException("not a town: " + key);
            }
            this.sx = in.readUnsignedShort();
            this.sz = in.readUnsignedShort();
            this.y0 = in.readShort();
            this.height = in.readUnsignedShort();
            this.sea = in.readShort();
            int count = in.readUnsignedShort();
            BlockState[] base = new BlockState[count];
            for (int i = 0; i < count; i++) {
               byte[] text = new byte[in.readUnsignedShort()];
               in.readFully(text);
               String name = new String(text, StandardCharsets.UTF_8);
               if (i > 0) {
                  try {
                     base[i] = i == 1 ? Blocks.AIR.defaultBlockState() : BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, "minecraft:" + name, false).blockState();
                  } catch (Exception e) {
                     System.err.println("[aetherfall] " + key + " asks for an unknown block: " + name);
                     base[i] = Blocks.STONE.defaultBlockState();
                  }
               }
            }
            for (int r = 0; r < 4; r++) {
               this.states[r] = new BlockState[count];
               for (int i = 1; i < count; i++) {
                  this.states[r][i] = base[i].rotate(TURN[r]);
               }
            }
            for (int i = 0; i < 4; i++) {
               this.rims[i] = new int[i < 2 ? this.sx : this.sz];
               for (int k = 0; k < this.rims[i].length; k++) {
                  this.rims[i][k] = in.readShort();
               }
            }
            byte[] text = new byte[in.readInt()];
            in.readFully(text);
            this.meta = JsonParser.parseString(new String(text, StandardCharsets.UTF_8)).getAsJsonObject();
            this.name = this.meta.get("name").getAsString();
            this.area = this.meta.has("area") ? this.meta.get("area").getAsString() : "";
            this.floats = this.meta.has("floats") && this.meta.get("floats").getAsBoolean();
            int[] sizes = new int[this.sx / 16 * (this.sz / 16)];
            for (int i = 0; i < sizes.length; i++) {
               sizes[i] = in.readInt();
            }
            this.chunks = new byte[sizes.length][];
            for (int i = 0; i < sizes.length; i++) {
               this.chunks[i] = new byte[sizes[i]];
               in.readFully(this.chunks[i]);
            }
         }
      }

      int[] ints(String what) {
         JsonArray a = this.meta.getAsJsonArray(what);
         int[] out = new int[a.size()];
         for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsInt();
         }
         return out;
      }
   }

   static synchronized Plan plan(int town) {
      if (PLANS[town] == null) {
         try {
            PLANS[town] = new Plan(KEYS[town]);
         } catch (IOException e) {
            throw new IllegalStateException("[aetherfall] cannot read the town " + KEYS[town], e);
         }
      }
      return PLANS[town];
   }

   /** Where a town stands. x and z are the lowest corner and lie on chunk borders; turn counts quarter turns clockwise. */
   record Site(int town, int x, int z, int turn, int lift) {
      Plan plan() {
         return this.town >= Arena.FIRST ? Arena.plan(this.town - Arena.FIRST) : Towns.plan(this.town);
      }

      int wide() {
         return this.turn % 2 == 0 ? this.plan().sx : this.plan().sz;
      }

      int deep() {
         return this.turn % 2 == 0 ? this.plan().sz : this.plan().sx;
      }

      /** From the town's own plan to the world. */
      double worldX(double x, double z) {
         return this.x + switch (this.turn) { case 0 -> x; case 1 -> this.plan().sz - z; case 2 -> this.plan().sx - x; default -> z; };
      }

      double worldZ(double x, double z) {
         return this.z + switch (this.turn) { case 0 -> z; case 1 -> x; case 2 -> this.plan().sz - z; default -> this.plan().sx - x; };
      }

      /** From blocks in the world to blocks on the plan. */
      int planX(int wx, int wz) {
         int a = wx - this.x, b = wz - this.z;
         return switch (this.turn) { case 0 -> a; case 1 -> b; case 2 -> this.plan().sx - 1 - a; default -> this.plan().sx - 1 - b; };
      }

      int planZ(int wx, int wz) {
         int a = wx - this.x, b = wz - this.z;
         return switch (this.turn) { case 0 -> b; case 1 -> this.plan().sz - 1 - a; case 2 -> this.plan().sz - 1 - b; default -> a; };
      }

      BlockPos stone() {
         int[] at = this.plan().ints("stone");
         return BlockPos.containing(this.worldX(at[0] + .5, at[2] + .5), at[1] + this.lift, this.worldZ(at[0] + .5, at[2] + .5));
      }

      /** Where people arrive, and which way they look. */
      BlockPos door() {
         int[] at = this.plan().ints("spawn");
         return BlockPos.containing(this.worldX(at[0] + .5, at[2] + .5), at[1] + this.lift, this.worldZ(at[0] + .5, at[2] + .5));
      }

      float look() {
         return net.minecraft.util.Mth.wrapDegrees(this.plan().ints("spawn")[3] + 90 * this.turn);
      }

      /** From the middle of the town to a spot. */
      double apart(int wx, int wz) {
         return Math.hypot(this.x + this.wide() / 2 - wx, this.z + this.deep() / 2 - wz);
      }

      /** How far a block lies outside, 0 within the town. */
      int outside(int wx, int wz) {
         return Math.max(Math.max(this.x - wx, wx - (this.x + this.wide() - 1)), Math.max(this.z - wz, wz - (this.z + this.deep() - 1)));
      }
   }

   static Site[] sites() {
      return sites;
   }

   static Site site(int town) {
      for (Site site : sites) {
         if (site.town() == town) {
            return site;
         }
      }
      return null;
   }

   /** The town around this spot, or null. */
   static Site within(int x, int z) {
      for (Site site : sites) {
         if (site.outside(x, z) <= 0) {
            return site;
         }
      }
      return null;
   }

   static Site within(Level level, BlockPos pos) {
      Site site = level.dimension() == Level.OVERWORLD ? within(pos.getX(), pos.getZ()) : null;
      return site != null && site.plan().floats && pos.getY() < site.plan().y0 + site.lift() - 8 ? null : site;
   }

   /** Only those who shape the world may dig or build in a town. */
   public static boolean forbids(Player player, Level level, BlockPos pos) {
      return Arena.forbids(player, level) || guarded && !player.hasInfiniteMaterials() && within(level, pos) != null;
   }

   public static boolean peaceful(Level level, BlockPos pos) {
      return guarded && within(level, pos) != null;
   }

   public static boolean any() {
      return sites.length > 0;
   }

   /** Structures keep their distance, so that nothing grows through a street. */
   public static boolean crowded(int chunkX, int chunkZ) {
      for (Site site : sites) {
         if (!site.plan().floats && site.outside(chunkX * 16 + 8, chunkZ * 16 + 8) < KEEP_OUT) {
            return true;
         }
      }
      return false;
   }

   public static boolean covers(int chunkX, int chunkZ) {
      Site site = within(chunkX * 16, chunkZ * 16);
      return site != null && !site.plan().floats;
   }

   // ---- laying a town into new land -------------------------------------------------------------------------------

   /** Called once for every new chunk, after the land is formed and before anything grows on it. */
   public static void shape(ChunkAccess chunk) {
      int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
      for (Site site : sites) {
         if (site.plan().floats) {
            continue;
         }
         int far = site.outside(Mth.clamp(site.x + site.wide() / 2, x, x + 15), Mth.clamp(site.z + site.deep() / 2, z, z + 15));
         if (far <= 0) {
            stamp(site, chunk);
         } else if (far < MARGIN) {
            blend(site, chunk);
         }
      }
   }

   /** Islands in the sky come last, so that the land below grows as if they were not there. */
   public static void crown(ChunkAccess chunk) {
      for (Site site : sites) {
         if (site.plan().floats && site.outside(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()) <= 0) {
            stamp(site, chunk);
         }
      }
   }

   static void stamp(Site site, ChunkAccess chunk) {
      Plan plan = site.plan();
      BlockState[] states = plan.states[site.turn];
      BlockState air = Blocks.AIR.defaultBlockState();
      int wx = chunk.getPos().getMinBlockX(), wz = chunk.getPos().getMinBlockZ();
      int cx = site.planX(wx, wz) >> 4, cz = site.planZ(wx, wz) >> 4;
      int bottom = chunk.getMinY(), roof = bottom + chunk.getHeight(), first = plan.y0 + site.lift;
      LevelChunkSection[] sections = chunk.getSections();
      int[] cursor = new int[256];
      try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(plan.chunks[cz * (plan.sx / 16) + cx])))) {
         byte[] all = in.readAllBytes();
         int at = 0;
         for (int i = 0; i < 256; i++) {
            cursor[i] = at;
            at += 2 + 4 * ((all[at] & 255) << 8 | all[at + 1] & 255);
         }
         for (int bx = 0; bx < 16; bx++) {
            for (int bz = 0; bz < 16; bz++) {
               int px = site.planX(wx + bx, wz + bz) & 15, pz = site.planZ(wx + bx, wz + bz) & 15, p = cursor[pz * 16 + px];
               int runs = (all[p] & 255) << 8 | all[p + 1] & 255, y = first;
               p += 2;
               for (int k = 0; k < runs; k++, p += 4) {
                  int id = (all[p] & 255) << 8 | all[p + 1] & 255, size = (all[p + 2] & 255) << 8 | all[p + 3] & 255;
                  if (id > 0) {
                     BlockState state = states[id];
                     for (int end = Math.min(roof, y + size), q = Math.max(bottom, y); q < end; q++) {
                        LevelChunkSection section = sections[q - bottom >> 4];
                        if (id != 1 || !section.hasOnlyAir()) {
                           section.setBlockState(bx, q & 15, bz, state, false);
                        }
                     }
                  }
                  y += size;
               }
               if (!plan.floats) {
                  for (int q = Math.max(bottom, y); q < roof; q++) {
                     LevelChunkSection section = sections[q - bottom >> 4];
                     if (section.hasOnlyAir()) {
                        q |= 15;
                     } else {
                        section.setBlockState(bx, q & 15, bz, air, false);
                     }
                  }
               }
            }
         }
         int size = (all[at] & 255) << 24 | (all[at + 1] & 255) << 16 | (all[at + 2] & 255) << 8 | all[at + 3] & 255;
         if (size > 0) {
            fill(site, chunk, JsonParser.parseString(new String(all, at + 4, size, StandardCharsets.UTF_8)).getAsJsonArray());
         }
      } catch (IOException e) {
         throw new IllegalStateException("[aetherfall] damaged town " + plan.key, e);
      }
      settle(chunk, first);
   }

   /** Signs, chests and people. */
   private static void fill(Site site, ChunkAccess chunk, JsonArray extra) {
      for (JsonElement e : extra.get(0).getAsJsonArray()) {
         JsonArray q = e.getAsJsonArray();
         BlockPos at = BlockPos.containing(site.worldX(q.get(0).getAsInt() + .5, q.get(2).getAsInt() + .5), q.get(1).getAsInt() + site.lift, site.worldZ(q.get(0).getAsInt() + .5, q.get(2).getAsInt() + .5));
         if (!chunk.getBlockState(at).hasBlockEntity()) {
            continue;                                           // a sign whose board was built over
         }
         CompoundTag tag = nbt(q.get(3));
         tag.putInt("x", Mth.floor(site.worldX(q.get(0).getAsInt() + .5, q.get(2).getAsInt() + .5)));
         tag.putInt("y", q.get(1).getAsInt() + site.lift);
         tag.putInt("z", Mth.floor(site.worldZ(q.get(0).getAsInt() + .5, q.get(2).getAsInt() + .5)));
         chunk.setBlockEntityNbt(tag);
      }
      if (chunk instanceof ProtoChunk proto) {
         for (JsonElement e : extra.get(1).getAsJsonArray()) {
            JsonArray q = e.getAsJsonArray();
            CompoundTag tag = nbt(q.get(4));
            double x = q.get(0).getAsDouble(), z = q.get(2).getAsDouble();
            ListTag pos = new ListTag(), turn = new ListTag();
            pos.add(DoubleTag.valueOf(site.worldX(x, z)));
            pos.add(DoubleTag.valueOf(q.get(1).getAsDouble() + site.lift));
            pos.add(DoubleTag.valueOf(site.worldZ(x, z)));
            turn.add(FloatTag.valueOf(Mth.wrapDegrees(q.get(3).getAsFloat() + 90 * site.turn)));
            turn.add(FloatTag.valueOf(0));
            tag.put("Pos", pos);
            tag.put("Rotation", turn);
            proto.addEntity(tag);
         }
      }
   }

   private static CompoundTag nbt(JsonElement json) {
      return JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, json).asCompound().orElseThrow();
   }

   /** The land around a town rises or falls to meet its edge. */
   private static void blend(Site site, ChunkAccess chunk) {
      Plan plan = site.plan();
      int wx = chunk.getPos().getMinBlockX(), wz = chunk.getPos().getMinBlockZ(), bottom = chunk.getMinY(), roof = bottom + chunk.getHeight(), lowest = roof;
      LevelChunkSection[] sections = chunk.getSections();
      BlockState air = Blocks.AIR.defaultBlockState(), water = Blocks.WATER.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState(), stone = Blocks.STONE.defaultBlockState();
      for (int bx = 0; bx < 16; bx++) {
         for (int bz = 0; bz < 16; bz++) {
            int x = wx + bx, z = wz + bz, far = site.outside(x, z);
            if (far <= 0 || far >= MARGIN) {
               continue;
            }
            int nx = Mth.clamp(x, site.x, site.x + site.wide() - 1), nz = Mth.clamp(z, site.z, site.z + site.deep() - 1), px = site.planX(nx, nz), pz = site.planZ(nx, nz);
            int rim = (pz == 0 ? plan.rims[0][px] : pz == plan.sz - 1 ? plan.rims[1][px] : px == 0 ? plan.rims[2][pz] : plan.rims[3][pz]) + site.lift;
            int top = roof - 1;
            while (top > bottom && (sections[top - bottom >> 4].hasOnlyAir() || !firm(sections[top - bottom >> 4].getBlockState(bx, top & 15, bz)))) {
               top -= sections[top - bottom >> 4].hasOnlyAir() ? (top & 15) + 1 : 1;
            }
            top = Math.max(top, bottom);
            float t = (float)Mth.clamp((Math.hypot(x - nx, z - nz) - 1) / (MARGIN - 1), 0, 1);
            t = t * t * (3 - 2 * t);
            int want = Math.round(Mth.lerp(t, rim, top));
            if (want == top) {
               continue;
            }
            lowest = Math.min(lowest, Math.min(want, top));
            BlockState skin = sections[top - bottom >> 4].getBlockState(bx, top & 15, bz);
            if (want >= SEA + 1 && top < SEA) {
               skin = want < SEA + 2 ? Blocks.SAND.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
            } else if (want < SEA && skin.is(Blocks.GRASS_BLOCK)) {
               skin = Blocks.SAND.defaultBlockState();
            }
            for (int q = Math.max(top, want) + 1; q > Math.min(top, want) - 5 && q > bottom; q--) {
               BlockState state = q > want ? (q <= SEA ? water : air) : q == want ? skin : q > want - 4 ? (skin.is(Blocks.GRASS_BLOCK) ? dirt : skin) : q > top - 4 ? stone : null;
               if (state != null) {
                  sections[q - bottom >> 4].setBlockState(bx, q & 15, bz, state, false);
               }
            }
            for (int q = Math.max(top, want) + 2; q <= SEA; q++) {
               sections[q - bottom >> 4].setBlockState(bx, q & 15, bz, water, false);
            }
         }
      }
      if (lowest < roof) {
         settle(chunk, lowest - 5);
      }
   }

   private static boolean firm(BlockState state) {
      return !state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.ICE) && !state.is(Blocks.SNOW);
   }

   /** Heights are measured again, and nothing the old land wanted to finish later may touch the new blocks. */
   private static void settle(ChunkAccess chunk, int from) {
      EnumSet<Heightmap.Types> maps = EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG);
      if (chunk.getHeightmaps().stream().anyMatch(e -> e.getKey() == Heightmap.Types.MOTION_BLOCKING)) {
         maps = EnumSet.allOf(Heightmap.Types.class);
      }
      Heightmap.primeHeightmaps(chunk, maps);
      var later = chunk.getPostProcessing();
      for (int i = Math.max(0, chunk.getSectionIndex(Math.max(from, chunk.getMinY()))); i < later.length; i++) {
         if (later[i] != null) {
            later[i].clear();
         }
      }
      chunk.markUnsaved();
   }

   // ---- finding a place -------------------------------------------------------------------------------------------

   static final class Store extends SavedData {
      static final Codec<Store> CODEC = CompoundTag.CODEC.xmap(Store::new, store -> store.all);
      static final SavedDataType<Store> TYPE = new SavedDataType<>(Aetherfall.at("towns"), Store::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
      final CompoundTag all;

      Store() {
         this(new CompoundTag());
      }

      Store(CompoundTag all) {
         this.all = all;
      }
   }

   /** Forget the last world. */
   public static void close() {
      sites = NONE;
   }

   /** Before the first chunk of a new world is made. True when the journey starts in the port. */
   public static boolean found(ServerLevel level) {
      close();
      if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator)) {
         return false;
      }
      survey(level, null, List.of());
      level.getServer().getDataStorage().computeIfAbsent(Store.TYPE).all.putInt("edition", Rebuild.EDITION);
      return sites.length > 0 && sites[0].town == 0;
   }

   /** When a world is opened again; an older world gets its towns where nobody has been yet. */
   public static void open(ServerLevel level, Path regions) {
      Store store = level.getServer().getDataStorage().computeIfAbsent(Store.TYPE);
      boolean land = level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator;
      if (store.all.contains("sites")) {
         read(store);
         if (land && sites.length > 0 && !store.all.getBooleanOr("apart", false)) {
            // towns once stood close together: those nobody has come near yet move further away
            Scout scout = new Scout(level, regions);
            survey(level, regions, Arrays.stream(sites).filter(q -> q.town == 0 || !scout.wild(q.x, q.z, q.wide(), q.deep())).toList());
         }
      } else if (land) {
         survey(level, regions, List.of());
         store.all.putInt("edition", Rebuild.EDITION);
      }
      Rebuild.carry(level, regions);
   }

   private static void read(Store store) {
      List<Site> all = new ArrayList<>();
      for (var tag : store.all.getListOrEmpty("sites")) {
         CompoundTag q = tag.asCompound().orElseThrow();
         int town = Arrays.asList(KEYS).indexOf(q.getStringOr("key", ""));
         if (town >= 0) {
            all.add(new Site(town, q.getIntOr("x", 0), q.getIntOr("z", 0), q.getIntOr("turn", 0), q.getIntOr("lift", 0)));
         }
      }
      guarded = store.all.getBooleanOr("guarded", true);
      sites = all.toArray(Site[]::new);
   }

   static void guard(MinecraftServer server, boolean on) {
      Store store = server.getDataStorage().computeIfAbsent(Store.TYPE);
      guarded = on;
      store.all.putBoolean("guarded", on);
      store.setDirty();
   }

   private static void survey(ServerLevel level, Path regions, List<Site> kept) {
      long start = System.nanoTime();
      Scout scout = new Scout(level, regions);
      List<Site> all = new ArrayList<>(kept);
      for (int i = 0; i < KEYS.length; i++) {
         int town = i;
         if (kept.stream().anyMatch(q -> q.town == town)) {
            continue;
         }
         Site site = town == 0 ? scout.coast() : scout.land(town, all);
         if (site != null) {
            all.add(site);
         }
      }
      Store store = level.getServer().getDataStorage().computeIfAbsent(Store.TYPE);
      ListTag list = new ListTag();
      for (Site site : all) {
         CompoundTag q = new CompoundTag();
         q.putString("key", KEYS[site.town]);
         q.putInt("x", site.x);
         q.putInt("z", site.z);
         q.putInt("turn", site.turn);
         q.putInt("lift", site.lift);
         list.add(q);
         System.out.printf("[aetherfall] %s lies at %d, %d (turn %d, lift %d)%n", KEYS[site.town], site.x + site.wide() / 2, site.z + site.deep() / 2, site.turn, site.lift);
      }
      store.all.put("sites", list);
      store.all.putBoolean("apart", true);
      store.setDirty();
      guarded = store.all.getBooleanOr("guarded", true);
      sites = all.toArray(Site[]::new);
      System.out.printf("[aetherfall] towns found in %d ms%n", (System.nanoTime() - start) / 1000000);
   }

   /** Looks over the land before it exists. */
   private static final class Scout {
      private static final int STEP = 64;
      private final ServerLevel level;
      private final NoiseBasedChunkGenerator generator;
      private final RandomState random;
      private final Path regions;

      Scout(ServerLevel level, Path regions) {
         this.level = level;
         this.generator = (NoiseBasedChunkGenerator)level.getChunkSource().getGenerator();
         this.random = level.getChunkSource().randomState();
         this.regions = regions;
      }

      private int ground(int x, int z) {
         return this.generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, this.level, this.random) - 1;
      }

      private Holder<Biome> biome(int x, int z) {
         return this.generator.getBiomeSource().getNoiseBiome(x >> 2, 20, z >> 2, this.random.sampler());
      }

      /** Nobody may have been here. */
      private boolean wild(int x, int z, int wide, int deep) {
         if (this.regions != null) {
            for (int a = x - MARGIN - 32 >> 9; a <= x + wide + MARGIN + 32 >> 9; a++) {
               for (int b = z - MARGIN - 32 >> 9; b <= z + deep + MARGIN + 32 >> 9; b++) {
                  if (Files.exists(this.regions.resolve("r." + a + "." + b + ".mca"))) {
                     return false;
                  }
               }
            }
         }
         return true;
      }

      /** 1 water, 0 land, 2 shore or river, 3 mountains. */
      private byte[] survey(int cx, int cz, int half) {
         int n = 2 * half + 1;
         byte[] kind = new byte[n * n];
         IntStream.range(0, n * n).parallel().forEach(i -> {
            Holder<Biome> biome = this.biome(cx + (i % n - half) * STEP + 32, cz + (i / n - half) * STEP + 32);
            kind[i] = (byte)(biome.is(BiomeTags.IS_OCEAN) ? 1 : biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) ? 2 : biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL) ? 3 : 0);
         });
         return kind;
      }

      private record Bid(double worth, Site site) {
      }

      /** A stretch of coast, turned so that the harbour lies in the water. Biomes narrow it down, heights decide. */
      Site coast() {
         int size = plan(0).sx / STEP, edge = 2;
         Bid best = null;
         for (int half : new int[]{32, 72}) {
            int n = 2 * half + 1;
            byte[] kind = this.survey(0, 0, half);
            List<Bid> bids = IntStream.range(edge, n - size - edge).parallel().boxed().flatMap(i -> {
               List<Bid> row = new ArrayList<>();
               for (int j = edge; j + size + edge < n; j++) {
                  for (int turn = 0; turn < 4; turn++) {
                     Site site = new Site(0, (i - half) * STEP, (j - half) * STEP, turn, 0);
                     double sum = 0, weight = 0;
                     for (int a = -edge; a < size + edge; a++) {
                        for (int b = -edge; b < size + edge; b++) {
                           boolean sea = site.planZ(site.x + a * STEP + 32, site.z + b * STEP + 32) > 470, out = a < 0 || b < 0 || a >= size || b >= size;
                           double w = out ? 2 : .7;
                           sum += w * switch (kind[(j + b) * n + i + a]) { case 1 -> sea ? 1 : -.8; case 2 -> sea ? .2 : .6; case 3 -> sea ? -1 : -.5; default -> sea ? -.6 : 1; };
                           weight += w;
                        }
                     }
                     row.add(new Bid(sum / weight - Math.hypot(site.x + 320, site.z + 320) * .00002, site));
                  }
               }
               return row.stream();
            }).sorted((a, b) -> Double.compare(b.worth, a.worth)).toList();
            List<Bid> short_ = new ArrayList<>();
            for (Bid bid : bids) {
               if (short_.size() < 10 && short_.stream().allMatch(o -> Math.hypot(o.site.x - bid.site.x, o.site.z - bid.site.z) > 200) && this.wild(bid.site.x, bid.site.z, bid.site.wide(), bid.site.deep())) {
                  short_.add(bid);
               }
            }
            for (Bid bid : short_) {
               double worth = IntStream.range(0, 64).parallel().mapToDouble(q -> {
                  int wx = bid.site.x - 48 + q % 8 * 105, wz = bid.site.z - 48 + q / 8 * 105, h = this.ground(wx, wz);
                  double w = q % 8 % 7 == 0 || q / 8 % 7 == 0 ? 2 : .7;
                  return w * (bid.site.planZ(wx, wz) > 470 ? (h <= 56 ? 1 : h < SEA ? .6 : -.6) : h < SEA - 1 ? -.7 : h <= 84 ? 1 : Math.max(-1.2, 1 - (h - 84) / 25.0));
               }).sum() / (28 * 2 + 36 * .7) + bid.worth * .25;
               if (best == null || worth > best.worth) {
                  best = new Bid(worth, bid.site);
               }
            }
            if (best != null && best.worth > .95) {
               break;
            }
         }
         System.out.printf("[aetherfall] the coast fits %.2f%n", best == null ? -9 : best.worth);
         return best == null ? null : best.site;
      }

      /** Level ground in the right country, a real journey away from every other town; the port keeps a smaller circle. */
      Site land(int town, List<Site> others) {
         Site best = null;
         for (double part = 1; best == null && part > 0.2; part -= 0.25) {
            best = this.land(town, others, part);
         }
         return best;
      }

      private Site land(int town, List<Site> others, double part) {
         Plan plan = plan(town);
         Predicate<Holder<Biome>> fits = COUNTRY[town];
         int mx = others.isEmpty() ? 0 : others.getFirst().x + 320, mz = others.isEmpty() ? 0 : others.getFirst().z + 320, ground = plan.meta.has("ground") ? plan.meta.get("ground").getAsInt() : 0;
         Predicate<Site> free = q -> others.stream().allMatch(o -> o.apart(q.x + plan.sx / 2, q.z + plan.sz / 2) > part * (o.town == 0 ? FROM_PORT : APART));
         Function<Site, Bid> rate = q -> {
            int same = 0;
            for (int k = 0; k < 9; k++) {
               same += fits.test(this.biome(q.x + plan.sx * (k % 3) / 2, q.z + plan.sz * (k / 3) / 2)) ? 1 : 0;
            }
            return new Bid(same / 9.0 - Math.hypot(q.x - mx, q.z - mz) * .0001, q);
         };
         Bid best = null;
         for (int half : new int[]{30, 50}) {
            int n = 2 * half + 1;
            List<Bid> bids = IntStream.range(0, n * n).parallel().mapToObj(i -> new Site(town, Math.floorDiv(mx, 16) * 16 + (i % n - half) * STEP * 2, Math.floorDiv(mz, 16) * 16 + (i / n - half) * STEP * 2, 0, 0))
               .filter(free).map(rate).filter(q -> q.worth > -.2).sorted((a, b) -> Double.compare(b.worth, a.worth)).toList();
            List<Bid> short_ = new ArrayList<>();
            for (Bid bid : bids) {
               if (short_.size() < 14 && short_.stream().allMatch(o -> Math.hypot(o.site.x - bid.site.x, o.site.z - bid.site.z) > 250) && this.wild(bid.site.x, bid.site.z, plan.sx, plan.sz)) {
                  // a wide net first, then a closer look around everything it caught
                  short_.add(IntStream.range(0, 9).mapToObj(k -> new Site(town, bid.site.x + (k % 3 - 1) * STEP, bid.site.z + (k / 3 - 1) * STEP, 0, 0))
                     .filter(q -> free.test(q) && this.wild(q.x, q.z, plan.sx, plan.sz)).map(rate).reduce(bid, (a, b) -> b.worth > a.worth ? b : a));
               }
            }
            for (Bid rated : short_.parallelStream().map(bid -> {
               double sum = 0, square = 0, low = 999;
               for (int k = 0; k < 9; k++) {
                  int h = this.ground(bid.site.x + plan.sx * (k % 3) / 2, bid.site.z + plan.sz * (k / 3) / 2);
                  sum += h;
                  square += h * h;
                  low = Math.min(low, h);
               }
               double mean = sum / 9, rough = Math.sqrt(Math.max(0, square / 9 - mean * mean));
               return new Bid(bid.worth - rough / (plan.floats ? 80 : 14) - (low < SEA ? plan.floats ? .1 : .6 : 0), new Site(town, bid.site.x, bid.site.z, 0, ground == 0 ? 0 : Mth.clamp((int)Math.round(mean), SEA + 2, 140) - ground));
            }).toList()) {
               if (best == null || rated.worth > best.worth) {
                  best = rated;
               }
            }
            if (best != null && best.worth > .2) {
               break;
            }
         }
         return best == null ? null : best.site;
      }
   }
   private static Predicate<Holder<Biome>> land() {
      return biome -> !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_BEACH);
   }

   @SuppressWarnings("unchecked")
   private static final Predicate<Holder<Biome>>[] COUNTRY = new Predicate[]{
      land(),
      (Predicate<Holder<Biome>>)biome -> biome.is(Biomes.SNOWY_PLAINS) || biome.is(Biomes.SNOWY_TAIGA) || biome.is(Biomes.GROVE) || biome.is(Biomes.SNOWY_SLOPES) || biome.is(Biomes.ICE_SPIKES),
      (Predicate<Holder<Biome>>)biome -> biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA),
      (Predicate<Holder<Biome>>)biome -> biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA),
      land(),
      (Predicate<Holder<Biome>>)biome -> biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL) || biome.is(Biomes.STONY_SHORE),
      (Predicate<Holder<Biome>>)biome -> biome.is(Biomes.CHERRY_GROVE) || biome.is(Biomes.MEADOW) || biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS),
   };
}