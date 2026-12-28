package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.commands.Commands;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LoadTest {
   static final Path DATA = Path.of("src/main/resources/data/aetherfall");
   static ReloadableServerResources resources;
   static HolderLookup.Provider world;
   static HolderLookup.Provider reloadable;
   static Set<String> stems = new TreeSet<>();
   static final List<String> problems = new ArrayList<>();

   @BeforeAll
   static void load() throws Exception {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      new Aetherfall().onInitialize();
      BuiltInRegistries.bootStrap();
      Path world = Files.createDirectories(Path.of("build/datapacks"));
      PackRepository packs = ServerPacksSource.createPackRepository(world, new net.minecraft.world.level.validation.DirectoryValidator(p -> true));
      packs.reload();
      System.out.println("PACKS " + packs.getAvailableIds());
      WorldLoader.InitConfig config = new WorldLoader.InitConfig(new WorldLoader.PackConfig(packs, WorldDataConfiguration.DEFAULT, false, true),
         Commands.CommandSelection.DEDICATED, LevelBasedPermissionSet.GAMEMASTER);
      WorldLoader.load(config, context -> {
         context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM).listElementIds().forEach(key -> stems.add(key.identifier().toString()));
         return new WorldLoader.DataLoadOutput<>("", context.datapackDimensions());
      }, (manager, loaded, registries, cookie) -> {
         loaded.updateComponentsAndStaticRegistryTags();
         resources = loaded;
         LoadTest.world = registries.compositeAccess();
         reloadable = loaded.fullRegistries().lookup();
         return cookie;
      }, Runnable::run, Runnable::run).get();
      System.out.println("STEMS " + stems);
   }

   static List<Path> files(String folder, String end) throws Exception {
      try (Stream<Path> walk = Files.walk(DATA.resolve(folder))) {
         return walk.filter(p -> p.toString().endsWith(end)).sorted().toList();
      }
   }

   static Identifier id(String folder, Path file) {
      String name = DATA.resolve(folder).relativize(file).toString().replace('\\', '/');
      return Identifier.fromNamespaceAndPath("aetherfall", name.substring(0, name.lastIndexOf('.')));
   }

   static void done(String what) {
      problems.stream().limit(60).forEach(p -> System.out.println("PROBLEM " + p));
      int count = problems.size();
      problems.clear();
      assertTrue(count == 0, what + ": " + count + " problems");
   }

   @Test
   void everyFunctionParses() throws Exception {
      List<Path> all = files("function", ".mcfunction");
      for (Path file : all) {
         if (resources.getFunctionLibrary().getFunction(id("function", file)).isEmpty()) {
            problems.add(id("function", file).toString());
         }
      }
      System.out.println("FUNCTIONS " + all.size() + " tick " + resources.getFunctionLibrary().getTag(Identifier.withDefaultNamespace("tick")).size());
      if (resources.getFunctionLibrary().getTag(Identifier.withDefaultNamespace("tick")).isEmpty()) {
         problems.add("tick tag is empty");
      }
      done("functions");
   }

   static <T> void present(HolderLookup.Provider from, ResourceKey<Registry<T>> registry, String folder) throws Exception {
      List<Path> all = files(folder, ".json");
      for (Path file : all) {
         if (from.lookupOrThrow(registry).get(ResourceKey.create(registry, id(folder, file))).isEmpty()) {
            problems.add(folder + " " + id(folder, file));
         }
      }
      System.out.println("CHECKED " + all.size() + " " + folder);
   }

   @Test
   void everyJsonIsRegistered() throws Exception {
      present(reloadable, Registries.LOOT_TABLE, "loot_table");
      present(reloadable, Registries.PREDICATE, "predicate");
      present(world, Registries.BIOME, "worldgen/biome");
      present(world, Registries.CONFIGURED_FEATURE, "worldgen/configured_feature");
      present(world, Registries.PLACED_FEATURE, "worldgen/placed_feature");
      present(world, Registries.STRUCTURE, "worldgen/structure");
      present(world, Registries.STRUCTURE_SET, "worldgen/structure_set");
      present(world, Registries.TEMPLATE_POOL, "worldgen/template_pool");
      present(world, Registries.PROCESSOR_LIST, "worldgen/processor_list");
      present(world, Registries.NOISE_SETTINGS, "worldgen/noise_settings");
      present(world, Registries.DIMENSION_TYPE, "dimension_type");
      present(world, Registries.TIMELINE, "timeline");
      present(world, Registries.DAMAGE_TYPE, "damage_type");
      for (Path file : files("advancement", ".json")) {
         if (resources.getAdvancements().get(id("advancement", file)) == null) {
            problems.add("advancement " + id("advancement", file));
         }
      }
      for (String one : new String[]{"aetherfall:skyfall", "aetherfall:arena"}) {
         if (!stems.contains(one)) {
            problems.add("dimension " + one);
         }
      }
      done("json");
   }

   static <T> void codec(String where, Codec<T> codec, Tag tag, DynamicOps<Tag> ops) {
      codec.parse(ops, tag).error().ifPresent(e -> problems.add(where + ": " + e.message()));
   }

   static final Set<String> KNOWN = Set.of("Tags", "CustomName", "CustomNameVisible", "IsBaby", "Health", "attributes", "PersistenceRequired", "CanPickUpLoot", "drop_chances",
      "equipment", "DeathLootTable", "active_effects", "Passengers", "id", "item", "item_display", "brightness", "view_range", "interpolation_duration", "start_interpolation", "transformation",
      "IsImmuneToZombification");

   static void entity(String where, CompoundTag tag, RegistryOps<Tag> ops) {
      for (String key : tag.keySet()) {
         if (!KNOWN.contains(key)) {
            problems.add(where + ": unknown key " + key);
         }
         Tag value = tag.get(key);
         switch (key) {
            case "CustomName" -> codec(where, ComponentSerialization.CODEC, value, ops);
            case "item" -> codec(where, ItemStack.CODEC, value, ops);
            case "equipment" -> codec(where, net.minecraft.world.entity.EntityEquipment.CODEC, value, ops);
            case "drop_chances" -> codec(where, net.minecraft.world.entity.DropChances.CODEC, value, ops);
            case "attributes" -> codec(where, net.minecraft.world.entity.ai.attributes.AttributeInstance.Packed.LIST_CODEC, value, ops);
            case "active_effects" -> codec(where, MobEffectInstance.CODEC.listOf(), value, ops);
            case "transformation" -> codec(where, com.mojang.math.Transformation.EXTENDED_CODEC, value, ops);
            case "brightness" -> codec(where, net.minecraft.util.Brightness.CODEC, value, ops);
            case "DeathLootTable" -> {
               ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot = ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(tag.getStringOr(key, "")));
               if (reloadable.lookupOrThrow(Registries.LOOT_TABLE).get(loot).isEmpty()) {
                  problems.add(where + ": no loot table " + loot);
               }
            }
            case "Passengers" -> ((ListTag)value).forEach(rider -> entity(where + " rider", (CompoundTag)rider, ops));
            default -> {
            }
         }
      }
   }

   @Test
   void everySummonIsValid() throws Exception {
      RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, world);
      Pattern summon = Pattern.compile("(?:summon (\\S+) \\S+ \\S+ \\S+|data merge entity @s) (\\{.*})$");
      int count = 0;
      for (Path file : files("function", ".mcfunction")) {
         for (String line : Files.readAllLines(file)) {
            Matcher m = summon.matcher(line);
            if (m.find()) {
               count++;
               entity(file.getFileName() + " " + m.group(1), TagParser.parseCompoundFully(m.group(2)), ops);
            }
         }
      }
      for (int job = 1; job <= 10; job++) {
         entity("skill prop " + job, TagParser.parseCompoundFully(Visual.model(job)), ops);
      }
      System.out.println("SUMMONS " + count);
      done("summons");
   }

   @Test
   void everyStructureLoads() throws Exception {
      List<Path> all = files("structure", ".nbt");
      var blocks = world.lookupOrThrow(Registries.BLOCK);
      Path baked = Path.of("build/baked");
      for (Path file : all) {
         Identifier name = id("structure", file);
         CompoundTag old = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
         int version = NbtUtils.getDataVersion(old, 500);
         CompoundTag tag = DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), old, version);
         for (Tag state : tag.getListOrEmpty("palette")) {
            CompoundTag entry = (CompoundTag)state;
            Identifier block = Identifier.parse(entry.getStringOr("Name", "?"));
            var found = BuiltInRegistries.BLOCK.getOptional(block);
            if (found.isEmpty()) {
               problems.add(name + ": block " + block);
               continue;
            }
            for (String property : entry.getCompoundOrEmpty("Properties").keySet()) {
               var p = found.get().getStateDefinition().getProperty(property);
               if (p == null || p.getValue(entry.getCompoundOrEmpty("Properties").getStringOr(property, "?")).isEmpty()) {
                  problems.add(name + ": " + entry);
               }
            }
         }
         for (Tag part : tag.getListOrEmpty("blocks")) {
            CompoundTag nbt = ((CompoundTag)part).getCompoundOrEmpty("nbt");
            nbt.getString("LootTable").ifPresent(t -> {
               if (reloadable.lookupOrThrow(Registries.LOOT_TABLE).get(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(t))).isEmpty()) {
                  problems.add(name + ": loot " + t);
               }
            });
            nbt.getString("pool").ifPresent(t -> {
               if (world.lookupOrThrow(Registries.TEMPLATE_POOL).get(ResourceKey.create(Registries.TEMPLATE_POOL, Identifier.parse(t))).isEmpty()) {
                  problems.add(name + ": pool " + t);
               }
            });
         }
         StructureTemplate template = new StructureTemplate();
         template.load(blocks, tag);
         if (template.getSize().getX() < 1) {
            problems.add(name + ": empty");
         }
         tag.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
         Path target = baked.resolve(DATA.resolve("structure").relativize(file));
         Files.createDirectories(target.getParent());
         NbtIo.writeCompressed(tag, target);
      }
      System.out.println("STRUCTURES " + all.size());
      done("structures");
   }

   @Test
   void everyMentionedNameExists() throws Exception {
      // Command parsing does not look inside predicates, pools of functions or loot names, so follow the references by hand.
      Pattern call = Pattern.compile("(?:run function|^function|schedule function) (aetherfall:[a-z0-9_/]+)");
      Pattern test = Pattern.compile("(?:if|unless) predicate (aetherfall:[a-z0-9_/]+)");
      Pattern loot = Pattern.compile("loot (aetherfall:[a-z0-9_/]+)");
      Pattern place = Pattern.compile("place template (aetherfall:[a-z0-9_/]+)");
      Pattern type = Pattern.compile("type=(#?)([a-z_]+:[a-z0-9_/]+)");
      int seen = 0;
      for (Path file : files("function", ".mcfunction")) {
         for (String line : Files.readAllLines(file)) {
            for (Matcher m = call.matcher(line); m.find(); seen++) {
               if (resources.getFunctionLibrary().getFunction(Identifier.parse(m.group(1))).isEmpty()) problems.add(file + " calls " + m.group(1));
            }
            for (Matcher m = test.matcher(line); m.find(); seen++) {
               if (reloadable.lookupOrThrow(Registries.PREDICATE).get(ResourceKey.create(Registries.PREDICATE, Identifier.parse(m.group(1)))).isEmpty()) problems.add(file + " tests " + m.group(1));
            }
            for (Matcher m = loot.matcher(line); m.find(); seen++) {
               if (reloadable.lookupOrThrow(Registries.LOOT_TABLE).get(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(m.group(1)))).isEmpty()) problems.add(file + " gives " + m.group(1));
            }
            for (Matcher m = place.matcher(line); m.find(); seen++) {
               if (!Files.exists(DATA.resolve("structure/" + m.group(1).substring(11) + ".nbt"))) problems.add(file + " places " + m.group(1));
            }
            for (Matcher m = type.matcher(line); m.find(); seen++) {
               Identifier name = Identifier.parse(m.group(2));
               boolean there = m.group(1).isEmpty() ? BuiltInRegistries.ENTITY_TYPE.containsKey(name)
                  : world.lookupOrThrow(Registries.ENTITY_TYPE).get(net.minecraft.tags.TagKey.create(Registries.ENTITY_TYPE, name)).filter(tag -> tag.size() > 0).isPresent();
               if (!there) problems.add(file + " selects " + m.group());
            }
         }
      }
      System.out.println("REFERENCES " + seen);
      done("references");
   }

   @Test
   void everyPoolPieceExists() throws Exception {
      Pattern location = Pattern.compile("\"(?:location|fallback|processors)\":\"(aetherfall:[^\"]+)\"");
      for (Path file : files("worldgen/template_pool", ".json")) {
         Matcher m = Pattern.compile("\"location\":\"aetherfall:([^\"]+)\"").matcher(Files.readString(file));
         while (m.find()) {
            if (!Files.exists(DATA.resolve("structure/" + m.group(1) + ".nbt"))) {
               problems.add(file + " " + m.group(1));
            }
         }
      }
      done("pools");
   }

   @Test
   void everyModelLoads() throws Exception {
      net.minecraft.client.ClientBootstrap.bootstrap();
      Path assets = Path.of("src/main/resources/assets");
      List<Path> all;
      try (Stream<Path> walk = Files.walk(assets)) {
         all = walk.filter(p -> p.toString().endsWith(".json")).sorted().toList();
      }
      RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, world);
      int models = 0;
      int items = 0;
      for (Path file : all) {
         String path = file.toString().replace('\\', '/');
         try (Reader reader = Files.newBufferedReader(file)) {
            if (path.contains("/items/")) {
               items++;
               JsonElement json = JsonParser.parseReader(reader);
               net.minecraft.client.renderer.item.ClientItem.CODEC.parse(ops, json).error().ifPresent(e -> problems.add(path + ": " + e.message()));
               Matcher m = Pattern.compile("\"model\":\"([a-z]+):([^\"]+)\"").matcher(json.toString());
               while (m.find()) {
                  exists(path, "/assets/" + m.group(1) + "/models/" + m.group(2) + ".json");
               }
            } else if (path.contains("/models/")) {
               models++;
               var model = net.minecraft.client.resources.model.cuboid.CuboidModel.fromStream(reader);
               if (model.parent() != null) {
                  exists(path, "/assets/" + model.parent().getNamespace() + "/models/" + model.parent().getPath() + ".json");
               }
               JsonElement textures = JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("textures");
               if (textures != null) {
                  for (Map.Entry<String, JsonElement> texture : textures.getAsJsonObject().entrySet()) {
                     String t = texture.getValue().getAsString();
                     if (!t.startsWith("#")) {
                        Identifier at = Identifier.parse(t);
                        exists(path, "/assets/" + at.getNamespace() + "/textures/" + at.getPath() + ".png");
                     }
                  }
               }
            }
         } catch (RuntimeException broken) {
            problems.add(path + ": " + broken);
         }
      }
      System.out.println("MODELS " + models + " ITEMS " + items);
      done("models");
   }

   static void exists(String from, String resource) throws Exception {
      if (Files.exists(Path.of("src/main/resources" + resource))) {
         return;
      }
      try (InputStream in = net.minecraft.client.Minecraft.class.getResourceAsStream(resource)) {
         if (in == null) {
            problems.add(from + ": missing " + resource);
         }
      }
   }

   @Test
   void hooksApply() throws Exception {
      // Loading a class runs its mixins; a hook that no longer matches the game throws here.
      for (String name : List.of("net.minecraft.world.entity.LivingEntity", "net.minecraft.world.entity.player.Player", "net.minecraft.client.Minecraft",
         "net.minecraft.client.renderer.ItemInHandRenderer", "net.minecraft.client.model.player.PlayerModel", "net.minecraft.commands.Commands",
         "net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer", "net.minecraft.client.renderer.entity.layers.CapeLayer", "net.minecraft.client.gui.components.BossHealthOverlay",
         "net.minecraft.world.entity.Mob", "net.minecraft.client.renderer.entity.LivingEntityRenderer", "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame")) {
         Class<?> type = Class.forName(name, false, LoadTest.class.getClassLoader());
         long hooks = Stream.of(type.getDeclaredMethods()).filter(m -> m.getName().contains("aetherfall")).count();
         System.out.println("HOOKS " + name + " " + hooks);
         if (hooks == 0) {
            problems.add("no hook in " + name);
         }
      }
      done("hooks");
   }

   @Test
   void everySkillDraws() {
      int frames = 0;
      long corners = 0;
      for (int job = 1; job <= 10; job++) {
         for (int key = 0; key <= 6; key++) {
            for (int combo = 0; combo < 3; combo++) {
               Cue cue = new Cue(1, job, key, combo, new net.minecraft.world.phys.Vec3(0, 64, 0), new net.minecraft.world.phys.Vec3(3, 64, 5), new net.minecraft.world.phys.Vec3(0.5, 0, 0.86));
               int drawn = 0;
               for (double age = 0.0; age < Scene.life(cue); age += 0.5) {
                  int[] seen = {0};
                  Scene scene = new Scene(new net.minecraft.world.phys.Vec3(1, 66, -4), (at, color, alpha) -> {
                     seen[0]++;
                     if (!Double.isFinite(at.x + at.y + at.z + alpha)) {
                        problems.add("not a number in " + cue);
                     }
                  });
                  scene.frame(cue, age, new net.minecraft.world.phys.Vec3(0, 64, 0), false);
                  if (seen[0] % 4 != 0) {
                     problems.add("open quad in " + cue);
                  }
                  drawn += seen[0];
                  frames++;
               }
               corners += drawn;
               if (drawn == 0) {
                  problems.add("nothing drawn for " + cue);
               }
            }
         }
      }
      System.out.println("SCENES " + frames + " frames, " + corners + " corners");
      done("scenes");
   }

   @Test
   void glowPipelineMatchesLightning() throws Exception {
      var field = WorldFX.class.getDeclaredField("GLOW");
      field.setAccessible(true);
      var glow = ((net.minecraft.client.renderer.rendertype.RenderType)field.get(null)).pipeline();
      var base = net.minecraft.client.renderer.RenderPipelines.LIGHTNING;
      if (!glow.getBindGroupLayouts().equals(base.getBindGroupLayouts()) || !glow.getVertexFormatBinding(0).equals(base.getVertexFormatBinding(0))
         || glow.getPrimitiveTopology() != base.getPrimitiveTopology() || glow.getDepthStencilState().writeDepth() || glow.isCull()) {
         problems.add("glow " + glow.getBindGroupLayouts() + " lightning " + base.getBindGroupLayouts());
      }
      done("pipeline");
   }

   @Test
   void packetsSurviveTheWire() {
      var v = new net.minecraft.world.phys.Vec3(1.5, -2, 3);
      Cue cue = new Cue(300, 10, 3, 2, v, v, v);
      Panel.FloatText number = new Panel.FloatText(300, 1, 2, 3, 4.5F, 2);
      var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      Cue.CODEC.encode(buffer, cue);
      Panel.FloatText.CODEC.encode(buffer, number);
      Panel.CODEC.encode(buffer, new Panel(new int[Panel.SIZE], true));
      Aetherfall.Stroke.CODEC.encode(buffer, new Aetherfall.Stroke(3));
      Panel.Request.CODEC.encode(buffer, new Panel.Request(12));
      assertTrue(cue.equals(Cue.CODEC.decode(buffer)) && number.equals(Panel.FloatText.CODEC.decode(buffer)));
      Panel panel = Panel.CODEC.decode(buffer);
      assertTrue(panel.open() && panel.v().length == Panel.SIZE);
      assertTrue(Aetherfall.Stroke.CODEC.decode(buffer).key() == 3 && Panel.Request.CODEC.decode(buffer).action() == 12 && buffer.readableBytes() == 0);
   }

   @Test
   void weaponsAreRecognised() {
      for (int job = 1; job <= 10; job++) {
         for (int rank = 1; rank <= 3; rank++) {
            ItemStack stack = new ItemStack(Armory.weapon(job, rank));
            if (Aetherfall.id(stack) != job || Armory.tier(stack) != rank || stack.getMaxStackSize() != 1) {
               problems.add(stack.toString());
            }
         }
         assertTrue(world.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Combat.TYPE).is(net.minecraft.tags.DamageTypeTags.BYPASSES_COOLDOWN));
         if (Aetherfall.data(Armory.tome(job)).getIntOr("afBook", -1) != job) {
            problems.add("book " + job);
         }
      }
      done("weapons");
   }

   /** Every giant must fit under the ceiling around the marker where it wakes. */
   @Test
   void everyGiantHasRoom() throws Exception {
      java.util.Set<String> seen = new java.util.TreeSet<>();
      StringBuilder pools = new StringBuilder();
      for (Path file : files("worldgen/template_pool", ".json")) {
         pools.append(Files.readString(file));
      }
      for (Path file : files("structure", ".nbt")) {
         String piece0 = DATA.resolve("structure").relativize(file).toString().replace('\\', '/').replace(".nbt", "");
         if (pools.indexOf("\"aetherfall:" + piece0 + "\"") < 0) {
            continue; // no longer built anywhere
         }
         net.minecraft.nbt.CompoundTag piece = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
         for (int i = 1; i < Saga.LAIR.length; i++) {
            String lair = Saga.LAIR[i];
            if (lair == null) {
               continue;
            }
            for (net.minecraft.nbt.Tag tag : piece.getListOrEmpty("entities")) {
               net.minecraft.nbt.CompoundTag entity = (net.minecraft.nbt.CompoundTag)tag;
               String nbt = entity.getCompoundOrEmpty("nbt").toString();
               if (!nbt.contains("afLair") || !nbt.contains("\"af_" + lair + "\"")) {
                  continue;
               }
               double high = 2 * Foes.ALL[i].size();
               net.minecraft.nbt.ListTag at = entity.getListOrEmpty("pos");
               double x = at.getDoubleOr(0, 0), y = at.getDoubleOr(1, 0), z = at.getDoubleOr(2, 0);
               net.minecraft.nbt.ListTag palette = piece.getListOrEmpty("palette");
               for (net.minecraft.nbt.Tag one : piece.getListOrEmpty("blocks")) {
                  net.minecraft.nbt.CompoundTag block = (net.minecraft.nbt.CompoundTag)one;
                  net.minecraft.nbt.ListTag p = block.getListOrEmpty("pos");
                  int bx = p.getIntOr(0, 0), by = p.getIntOr(1, 0), bz = p.getIntOr(2, 0);
                  String name = palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("Name", "");
                  if (Math.abs(bx + 0.5 - x) < 2.4 && Math.abs(bz + 0.5 - z) < 2.4 && by >= y && by < y + high && !name.contains("air") && !name.contains("carpet")) {
                     problems.add(file.getFileName() + " " + lair + ": " + name + " " + (by - y) + " above the floor, the boss is " + high + " high");
                  }
               }
               seen.add(lair);
            }
         }
      }
      for (String lair : Saga.LAIR) {
         if (lair != null && !seen.contains(lair)) {
            problems.add("no lair marker for " + lair);
         }
      }
      System.out.println("ROOMS " + seen.size());
      done("rooms");
   }

   @Test
   void everyShapeLoads() throws Exception {
      List<String> all = new ArrayList<>(List.of("lumi", "meteor"));
      for (Foes.Kind kind : Foes.ALL) {
         java.util.Map<String, Bones.Clip> moves = FoeModel.moves(kind.model());
         for (String move : Foes.MOVES) {
            if (!moves.containsKey(move)) {
               problems.add(kind.model() + " cannot " + move);
            }
         }
         FoeModel model = FoeModel.get(kind.model());
         String wrong = !model.giant ? "not a giant" : model.height < 1.5F ? "only " + model.height + " high" : FoeMesh.check(kind.model(), model.bones.length);
         if (wrong != null) {
            problems.add(kind.model() + ": " + wrong);
         }
      }
      for (String name : all) {
         FoeModel model = FoeModel.get(name);
         if (model.bones.length == 0 || model.corners() == 0) {
            problems.add("empty model " + name);
         }
         exists(name, "/assets/aetherfall/" + model.texture.getPath());
      }
      for (int set = 0; set < Gear.KINDS.length; set++) {
         FoeModel model = GearView.model(set);
         exists(Gear.KINDS[set].key(), "/assets/aetherfall/" + model.texture.getPath());
         for (String part : Gear.PARTS) {
            if (Stream.of(model.bones).noneMatch(bone -> bone.startsWith(part + "."))) {
               problems.add(Gear.KINDS[set].key() + " has no " + part);
            }
         }
      }
      for (String name : List.of("journal", "bossbar", "dialog", "button", "tab", "node", "faces", "lumi", "meteor", "tab_story", "tab_bounty", "tab_dungeon", "tab_growth", "tab_star", "tab_forge", "tab_codex")) {
         exists("screens", "/assets/aetherfall/textures/gui/" + name + ".png");
      }
      done("shapes");
   }

   @Test
   void theStoryCanBeFinished() {
      int chapter = 0;
      for (int i = 0; i < Saga.STORY.length; i++) {
         Saga.Step step = Saga.STORY[i];
         String where = "step " + i + " " + step.title();
         if (step.chapter() < chapter || step.chapter() >= Saga.CHAPTERS.length || step.need() < 1 || step.gift().length != 6 || step.say().length == 0) {
            problems.add(where);
         }
         chapter = step.chapter();
         if (step.goal() == Saga.BOSS && (step.which() < 0 || step.which() >= Foes.ALL.length)) {
            problems.add(where + ": boss " + step.which());
         }
         if (step.goal() == Saga.VISIT && Saga.LAIR[step.which()] == null) {
            problems.add(where + ": lair " + step.which());
         }
         if (step.gift()[3] >= Gear.KINDS.length || step.gift()[4] > 3 || step.gift()[5] > 4) {
            problems.add(where + ": gift");
         }
      }
      for (String lair : Saga.LAIR) {
         if (lair != null && resources.getAdvancements().get(Aetherfall.at("story/" + lair)) == null) {
            problems.add("advancement story/" + lair);
         }
         if (lair != null && reloadable.lookupOrThrow(Registries.LOOT_TABLE).get(ResourceKey.create(Registries.LOOT_TABLE, Aetherfall.at("map/" + lair))).isEmpty()) {
            problems.add("map " + lair);
         }
      }
      done("story");
   }

   @Test
   void everyStarCanBeLit() {
      int bits = 0;
      for (int round = 0; round < Stars.ALL.length; round++) {
         for (int i = 0; i < Stars.ALL.length; i++) {
            bits |= Stars.open(bits, i) ? 1 << i : 0;
         }
      }
      assertTrue(Stars.ALL.length <= 31 && bits == (1 << Stars.ALL.length) - 1, "stars out of reach " + Integer.toBinaryString(bits));
      System.out.println("STARS " + Stars.ALL.length + " cost " + Stars.spent(bits));
      assertTrue(Stars.spent(bits) <= 60, "more points needed than can be earned");
   }

   @Test
   void gearKeepsItsNumbers() {
      var random = net.minecraft.util.RandomSource.create(7);
      for (int set = 0; set < Gear.KINDS.length; set++) {
         for (int part = 0; part < 4; part++) {
            for (int grade = 0; grade < Gear.GRADES.length; grade++) {
               ItemStack stack = Gear.make(random, set, part, grade);
               int[] options = Gear.options(stack);
               if (Gear.grade(stack) != grade || Gear.plus(stack) != 0 || !(stack.getItem() instanceof Gear.Piece piece) || piece.set != set || piece.part != part) {
                  problems.add("made " + stack);
               }
               for (int i = 0; i + 1 < options.length; i += 2) {
                  if (options[i] < 0 || options[i] >= Gear.STATS || options[i + 1] < 0 || options[i + 1] > 100 || Gear.value(options[i], options[i + 1], Gear.MOST) <= 0) {
                     problems.add("option " + options[i] + " " + options[i + 1]);
                  }
               }
            }
         }
      }
      done("gear");
   }

   @Test
   void journalSurvivesTheWire() {
      var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      CompoundTag tag = new CompoundTag();
      tag.putIntArray("kills", new int[] {1, 2, 3});
      Saga.Page page = new Saga.Page(tag);
      Saga.Word word = new Saga.Word(1, 300, 2);
      Saga.Wish wish = new Saga.Wish(9, 116, 0);
      Omen.Sky sky = new Omen.Sky(2, 400, 12, new net.minecraft.world.phys.Vec3(1.5, 64, -3));
      Saga.Page.CODEC.encode(buffer, page);
      Saga.Word.CODEC.encode(buffer, word);
      Saga.Wish.CODEC.encode(buffer, wish);
      Omen.Sky.CODEC.encode(buffer, sky);
      assertTrue(page.equals(Saga.Page.CODEC.decode(buffer)) && word.equals(Saga.Word.CODEC.decode(buffer)) && wish.equals(Saga.Wish.CODEC.decode(buffer)) && sky.equals(Omen.Sky.CODEC.decode(buffer)) && buffer.readableBytes() == 0);
   }

   /** Every giant has arts of its own, something to do at any distance, and exactly one grand art. */
   @Test
   void everyGiantHasItsOwnBook() {
      assertTrue(Book.ALL.length == Foes.ALL.length);
      java.util.Set<String> names = new java.util.HashSet<>();
      for (int i = 0; i < Book.ALL.length; i++) {
         String who = Foes.ALL[i].name();
         int calm = 0, rage = 0, grand = 0;
         for (Arts.Art art : Book.ALL[i]) {
            calm += art.rage() ? 0 : 1;
            rage += art.rage() ? 1 : 0;
            grand += art.grand() ? 1 : 0;
            if (!names.add(art.name())) {
               problems.add(who + " shares " + art.name());
            }
            if (art.busy() < 30 || art.weight() < 1 || art.near() >= art.far() || art.name().length() > 14 || art.hint().length() > 26) {
               problems.add(who + ": " + art);
            }
         }
         if (Foes.bulk(i) < 1.5 || Foes.bulk(i) > 30) {
            problems.add(who + " is " + Foes.bulk(i) + " times as tough");
         }
         if (calm < 3 || rage < 3 || grand != 1) {
            problems.add(who + " has " + calm + " arts, " + rage + " in rage, " + grand + " grand");
         }
         for (double far = 0; far <= 26; far += 0.5) {
            int can = 0;
            for (Arts.Art art : Book.ALL[i]) {
               can += !art.rage() && far >= art.near() && far <= art.far() ? 1 : 0;
            }
            if (can < (far <= 16 ? 2 : 1)) {
               problems.add(who + " has only " + can + " arts at " + far);
            }
         }
      }
      System.out.println("ARTS " + names.size());
      done("arts");
   }

   @Test
   void abilitiesAddUp() {
      double[] none = new double[Gear.STATS], base = Stats.sheet(new int[6], none, 1);
      assertTrue(base[Stats.HEALTH] == 20 && base[Stats.MANA] == 100 && base[Stats.MELEE] == 0 && base[Stats.CRITDMG] == 50 && base[Stats.REGEN] == 6);
      for (int i = 0; i < 6; i++) {
         double[] last = base;
         int grown = 0;
         for (int points = 1; points <= Stats.MOST; points++) {
            int[] six = new int[6];
            six[i] = points;
            double[] now = Stats.sheet(six, none, 1);
            for (int k = 0; k < Stats.LINES; k++) {
               if (now[k] < last[k] - 1e-9) {
                  problems.add(Stats.NAMES[i] + " " + points + " lowers " + Stats.LINE[k]);
               }
               grown += now[k] > last[k] ? 1 : 0;
            }
            last = now;
         }
         if (grown < Stats.MOST * 2) {
            problems.add(Stats.NAMES[i] + " is worth too little: " + grown);
         }
      }
      // five points a level can never fill everything
      assertTrue((Stats.SUMMIT - 1) * 5 < Stats.MOST * 6);
      done("abilities");
   }

   @Test
   void fightSurvivesTheWire() {
      var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      var v = new net.minecraft.world.phys.Vec3(1.5, -60, 3);
      Arts.Mark mark = new Arts.Mark(7, Arts.BEAM, Arts.VOID, 18, v, 12.5F, 20, 1, 30, 100, -1.5F, 300);
      Arts.Change change = new Arts.Change(7, 2, v, 90);
      Arts.Call call = new Arts.Call(18, 2, Book.ALL[18][7].name(), Book.ALL[18][7].hint());
      Arts.Poise poise = new Arts.Poise(18, -0.5F);
      Arts.Mark.CODEC.encode(buffer, mark);
      Arts.Change.CODEC.encode(buffer, change);
      Arts.Call.CODEC.encode(buffer, call);
      Arts.Poise.CODEC.encode(buffer, poise);
      assertTrue(mark.equals(Arts.Mark.CODEC.decode(buffer)) && change.equals(Arts.Change.CODEC.decode(buffer)) && call.equals(Arts.Call.CODEC.decode(buffer)) && poise.equals(Arts.Poise.CODEC.decode(buffer)) && buffer.readableBytes() == 0);
   }

   /** What can be used against a giant reaches every screen, and every giant has something of its own. */
   @Test
   void everyoneHasAFace() throws Exception {
      String wrong = FolkView.check();
      assertTrue(wrong == null, wrong);
      Set<String> speakers = new java.util.HashSet<>();
      for (Lore.Tale tale : Lore.ALL) {
         for (Lore.Step step : tale.steps()) {
            if (step.who() != null && !step.who().isEmpty()) {
               speakers.add(step.who());
            }
         }
      }
      for (String who : speakers) {
         assertTrue(Folk.NAMED.containsKey(who), who);
         assertTrue(FolkView.class.getResource("/assets/aetherfall/textures/folk/" + Folk.NAMED.get(who).id() + "_f.png") != null, who);
      }
      for (int town = 0; town < 7; town++) {
         for (int i = 0; i < 200; i++) {
            assertTrue(Folk.plain(java.util.UUID.randomUUID(), town) != null);
         }
      }
      for (String voice : new String[] {"man", "woman", "yes", "no"}) {
         assertTrue(FolkView.class.getResource("/assets/aetherfall/sounds/folk/" + voice + "0.ogg") != null, voice);
      }
      var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      Folk.Face face = new Folk.Face(300, "luminar_a");
      Folk.Face.CODEC.encode(buffer, face);
      assertTrue(face.equals(Folk.Face.CODEC.decode(buffer)) && buffer.readableBytes() == 0);
   }

   @Test
   void everyFlawIsTold() throws Exception {
      var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      var v = new net.minecraft.world.phys.Vec3(1.5, -60, 3);
      Flaws.Stage stage = new Flaws.Stage(16, 300, Flaws.TIPS[16].name(), Flaws.TIPS[16].hint(), 1, 3, List.of(new Flaws.Spot(300, 2, v, 1.35F, Flaws.RING), new Flaws.Spot(301, -1, v, 0.9F, Flaws.PREY)), List.of(new Flaws.Thing(9, Flaws.CRYSTAL, v, 12.5F, 2)));
      Flaws.Burst burst = new Flaws.Burst(2, Flaws.SOUL, 300, v, v, 13);
      Flaws.Stage.CODEC.encode(buffer, stage);
      Flaws.Burst.CODEC.encode(buffer, burst);
      assertTrue(stage.equals(Flaws.Stage.CODEC.decode(buffer)) && burst.equals(Flaws.Burst.CODEC.decode(buffer)) && buffer.readableBytes() == 0);
      assertTrue(Foes.ALL.length == Flaws.TIPS.length);
      Set<String> names = new java.util.HashSet<>();
      for (int n = 0; n < Foes.ALL.length; n++) {
         assertTrue(names.add(Flaws.TIPS[n].name()) && !Flaws.TIPS[n].hint().isEmpty() && !Flaws.TIPS[n].how().isEmpty());
         assertTrue(Flaws.make(n).need > 0);
      }
      for (String thing : new String[] {"royal", "mirror", "brazier", "briar", "candle", "pillar", "crystal", "moonshard", "starshard", "riftarrow"}) {
         assertTrue(FoeModel.get(thing).corners() > 100 && LoadTest.class.getResource("/assets/aetherfall/textures/boss/" + thing + ".png") != null, thing);
      }
   }

   /** Every giant has a field that is wide, level, open to the sky above its head, and harmless to stand on. */
   @Test
   void everyFieldIsWide() throws Exception {
      Set<String> harmful = Set.of("magma_block", "lava", "fire", "soul_fire", "campfire", "soul_campfire", "powder_snow", "sculk_sensor", "sculk_shrieker", "water", "cactus", "sweet_berry_bush");
      for (int n = 0; n < Foes.ALL.length; n++) {
         String who = Foes.ALL[n].model();
         Towns.Plan plan = Arena.plan(n);
         int[] middle = plan.ints("middle"), spawn = plan.ints("spawn"), gate = plan.ints("gate");
         int up = (int)Math.ceil(Foes.ALL[n].size() * 2.6), floor = middle[1] - 1, wide = plan.sx;
         boolean[] open = new boolean[plan.sx * plan.sz];
         BlockState[] states = plan.states[0];
         for (int c = 0; c < plan.chunks.length; c++) {
            byte[] all;
            try (java.util.zip.InflaterInputStream in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(plan.chunks[c]))) {
               all = in.readAllBytes();
            }
            for (int i = 0, at = 0; i < 256; i++) {
               int runs = (all[at] & 255) << 8 | all[at + 1] & 255, y = plan.y0;
               boolean ground = false, free = true;
               at += 2;
               for (int k = 0; k < runs; k++, at += 4) {
                  int id = (all[at] & 255) << 8 | all[at + 1] & 255, size = (all[at + 2] & 255) << 8 | all[at + 3] & 255;
                  BlockState state = states[id];
                  if (state != null && !state.isAir()) {
                     boolean solid = !state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).isEmpty();
                     if (y <= floor && y + size > floor) {
                        ground = solid && !harmful.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
                     }
                     if (solid && y + size > floor + 1 && y <= floor + up) {
                        free = false;
                     }
                  }
                  y += size;
               }
               open[(c / (wide / 16) * 16 + i / 16) * wide + c % (wide / 16) * 16 + i % 16] = ground && free;
            }
         }
         int cells = 0;
         double round = 999;
         for (int z = 0; z < plan.sz; z++) {
            for (int x = 0; x < wide; x++) {
               if (open[z * wide + x]) {
                  cells++;
               } else {
                  round = Math.min(round, Math.hypot(x - middle[0], z - middle[2]));
               }
            }
         }
         System.out.printf("FIELDS %s round %.1f across, %d open blocks, %.0f bosses wide%n", who, 2 * round, cells, 2 * round / Foes.ALL[n].size());
         if (round < 38) {
            problems.add(who + " has only " + round + " blocks around the middle");
         }
         if (!open[spawn[2] * wide + spawn[0]] || !open[gate[2] * wide + gate[0]] || !plan.floats) {
            problems.add(who + " has a blocked entrance");
         }
      }
      done("fields");
   }

   /** All seven towns are complete: a stone, a place to arrive, people, and nothing but blocks this game knows. */
   @Test
   void everyTownIsWhole() throws Exception {
      long blocks = 0;
      for (int town = 0; town < Towns.KEYS.length; town++) {
         Towns.Plan plan = Towns.plan(town);
         if (plan.ints("stone").length < 3 || plan.ints("spawn").length < 4) {
            problems.add(Towns.KEYS[town] + " has no stone or no door");
         }
         blocks += (long)plan.sx * plan.sz;
         long began = System.nanoTime();
         Skyline.Shape shape = Skyline.Shape.of(plan, 1);
         System.out.println("TOWNS " + Towns.KEYS[town] + " skyline " + shape.quads + " quads in " + (System.nanoTime() - began) / 1000000 + " ms");
         if (shape.quads < 2000 || shape.quads > 700000) {
            problems.add(Towns.KEYS[town] + " skyline has " + shape.quads);
         }
         org.lwjgl.system.MemoryUtil.memFree(shape.corners);
         org.lwjgl.system.MemoryUtil.memFree(shape.order);
         exists(Towns.KEYS[town], "/assets/aetherfall/textures/gui/town_" + Towns.KEYS[town] + ".png");
      }
      System.out.println("TOWNS " + Towns.KEYS.length + " cover " + blocks);
      done("towns");
   }

   @Test
   void clientStarts() {
      AetherfallClient.connect();
      String category = AetherfallClient.FINISH.getCategory().label().getContents().toString();
      System.out.println("KEY " + AetherfallClient.FINISH.getName() + " in " + category);
      assertTrue(category.contains("key.category.aetherfall.combat"));
   }

   /** Lines through every limb of every boss meet it, in every move, and lines beside the body do not. */
   @Test
   void everyLimbCanBeHit() {
      int boxes = 0;
      for (int n = 0; n < Foes.ALL.length; n++) {
         Body.Shape shape = Body.shape(n);
         double size = Foes.ALL[n].size();
         boxes += shape.bone.length;
         assertTrue(shape.girth > 0.6 && shape.girth < 4, Foes.ALL[n].model() + " is " + shape.girth + " wide");
         for (String move : shape.moves.keySet()) {
            float[] bone = shape.pose(move, shape.moves.get(move).length() * 0.5, 0);
            Body.Look look = new Body.Look(100, 64, -40, 1.1, bone);
            double s = Math.sin(-1.1), c = Math.cos(-1.1), top = 0;
            for (int i = 0; i < shape.bone.length; i++) {
               int o = shape.bone[i] * 12;
               double x = (shape.box[i * 6] + shape.box[i * 6 + 3]) / 2, y = (shape.box[i * 6 + 1] + shape.box[i * 6 + 4]) / 2, z = (shape.box[i * 6 + 2] + shape.box[i * 6 + 5]) / 2;
               double mx = bone[o] * x + bone[o + 1] * y + bone[o + 2] * z + bone[o + 3], my = bone[o + 4] * x + bone[o + 5] * y + bone[o + 6] * z + bone[o + 7], mz = bone[o + 8] * x + bone[o + 9] * y + bone[o + 10] * z + bone[o + 11];
               net.minecraft.world.phys.Vec3 mid = new net.minecraft.world.phys.Vec3(100 + (mx * c + mz * s) * size, 64 + my * size, -40 + (mz * c - mx * s) * size);
               top = Math.max(top, my * size);
               for (net.minecraft.world.phys.Vec3 way : new net.minecraft.world.phys.Vec3[] {new net.minecraft.world.phys.Vec3(1, 0, 0), new net.minecraft.world.phys.Vec3(0, 0, -1), new net.minecraft.world.phys.Vec3(0.6, -0.5, 0.6)}) {
                  assertTrue(Body.clip(shape, look, size, mid.add(way.scale(-30)), mid.add(way.scale(30)), 0) <= 0.5, Foes.ALL[n].model() + " " + move + " limb " + i + " cannot be hit");
               }
            }
            net.minecraft.world.phys.Vec3 over = new net.minecraft.world.phys.Vec3(100, 64 + top + 12, -40);
            assertTrue(Body.clip(shape, look, size, over.add(-30, 0, 0), over.add(30, 0, 0), 0) > 1, Foes.ALL[n].model() + " " + move + " is hit in the air above it");
         }
      }
      System.out.println("LIMBS " + boxes);
   }
}
