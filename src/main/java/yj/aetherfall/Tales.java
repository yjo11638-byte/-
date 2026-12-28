package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The tales of the towns: who tells them, how far every player has come, the fights in the streets, the door of fog that
 * leads from the last talk straight to the giant, and the things a town gives to those who heard its tale to the end.
 */
final class Tales {
   static final int COUNT = 7, FEAST = 7;
   /** Friends this close are in the same tale together. */
   private static final double TOGETHER = 64;
   /** What waits at a mark: a tale nobody has begun, a word, a delivery, something on the ground, a fight, the door of fog. */
   static final int NEW = 0, WORD = 1, GIVE = 2, SPOT = 3, FRAY = 4, DOOR = 5;

   // ---- the pages --------------------------------------------------------------------------------------------------

   static int[] row(CompoundTag page, String name) {
      int[] out = page.getIntArray(name).orElse(new int[0]);
      return java.util.Arrays.copyOf(out, Lore.ALL.length);
   }

   static int step(CompoundTag page, int tale) {
      return row(page, "tales")[tale];
   }

   private static void set(CompoundTag page, String name, int at, int value) {
      int[] row = row(page, name);
      row[at] = value;
      page.putIntArray(name, row);
   }

   static boolean over(CompoundTag page, int tale) {
      return step(page, tale) >= Lore.ALL[tale].steps().length;
   }

   /** How many of the seven have been heard to the end. */
   static int heard(CompoundTag page) {
      int n = 0;
      for (int i = 0; i < COUNT; i++) {
         n += over(page, i) ? 1 : 0;
      }
      return n;
   }

   static boolean open(CompoundTag page, int tale) {
      return tale != FEAST || heard(page) == COUNT;
   }

   /** The step this player stands at, or null when the tale is over or not open yet. */
   static Lore.Step now(CompoundTag page, int tale) {
      return over(page, tale) || !open(page, tale) ? null : Lore.ALL[tale].steps()[step(page, tale)];
   }

   /** Room for keepsakes: one, a second after three tales, a third after all. */
   static int room(CompoundTag page) {
      int heard = heard(page);
      return heard >= COUNT ? 3 : heard >= 3 ? 2 : 1;
   }

   static int[] worn(CompoundTag page) {
      return java.util.Arrays.copyOf(page.getIntArray("charms").orElse(new int[0]), 3);
   }

   static boolean wears(ServerPlayer player, int town) {
      for (int one : worn(Saga.page(player))) {
         if (one == town + 1) {
            return true;
         }
      }
      return false;
   }

   /** Where to go in every tale, in the order the client draws it: what, x, y, z. */
   private static void marks(ServerPlayer player) {
      CompoundTag page = Saga.page(player);
      for (int i = 0; i < Lore.ALL.length; i++) {
         Lore.Step step = now(page, i);
         Towns.Site site = Towns.site(Lore.ALL[i].town());
         List<Integer> out = new ArrayList<>();
         if (step != null && site != null) {
            if (step.spots() != null) {
               int part = row(page, "parts")[i];
               for (int k = 0; k < step.spots().length; k++) {
                  if (step.kind() == Lore.FIGHT || (part & 1 << k) == 0) {
                     note(out, site, step.kind() == Lore.FIGHT ? FRAY : SPOT, step.spots()[k]);
                  }
               }
            } else {
               note(out, site, step.kind() == Lore.SLAY ? DOOR : step.kind() == Lore.BRING ? GIVE : step(page, i) == 0 ? NEW : WORD, Lore.home(step.who()));
            }
         }
         page.putIntArray("m" + i, out.stream().mapToInt(Integer::intValue).toArray());
      }
      // the light that burns at sea again: in the lighthouse, or in the hand of the first who kept it
      int end = row(page, "ends")[0];
      Towns.Site port = Towns.site(0);
      if (end > 0 && port != null) {
         Vec3 lamp = place(port, end == 2 ? new int[] {387, 163, 616} : new int[] {552, 151, 536});
         page.putIntArray("beacon", new int[] {(int)Math.floor(lamp.x), (int)Math.floor(lamp.y), (int)Math.floor(lamp.z)});
      }
   }

   private static void note(List<Integer> out, Towns.Site site, int what, int[] at) {
      Vec3 where = place(site, at);
      out.add(what);
      out.add((int)Math.floor(where.x));
      out.add((int)Math.floor(where.y));
      out.add((int)Math.floor(where.z));
   }

   static Vec3 place(Towns.Site site, int[] at) {
      return new Vec3(site.worldX(at[0] + 0.5, at[2] + 0.5), at[1] + site.lift(), site.worldZ(at[0] + 0.5, at[2] + 0.5));
   }

   static void joined(ServerPlayer player) {
      marks(player);
      Saga.touch(player);
   }

   // ---- going on -----------------------------------------------------------------------------------------------------

   private static void tell(ServerPlayer player, int tale, int step, int kind, int extra) {
      Aetherfall.send(player, new Scene(tale, step, kind, extra));
   }

   private static void go(ServerPlayer player, int tale, int choice) {
      CompoundTag page = Saga.page(player);
      int at = step(page, tale);
      Lore.Tale story = Lore.ALL[tale];
      Lore.Step step = story.steps()[at];
      set(page, "tales", tale, at + 1);
      set(page, "parts", tale, 0);
      page.putInt("track", tale + 1);
      if (tale < COUNT && step.gift() == Lore.MEMORY) {
         Gear.give(player, new ItemStack(MEMORIES[tale]));
      } else if (tale < COUNT && step.gift() == Lore.FOOD) {
         Gear.give(player, new ItemStack(FOODS[tale], 2));
      }
      boolean end = at + 1 >= story.steps().length;
      if (end) {
         set(page, "ends", tale, choice + 1);
         reward(player, tale);
      }
      marks(player);
      Saga.touch(player);
      tell(player, tale, at, end ? OVER : NEXT, 0);
      player.level().playSound(null, player.blockPosition(), end ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, end ? 1 : 1.6F);
   }

   private static void reward(ServerPlayer player, int tale) {
      Lore.Tale story = Lore.ALL[tale];
      int lv = story.level();
      Gear.give(player, new ItemStack(Items.EMERALD, 8 + lv));
      Gear.give(player, Gear.essence(8 + lv));
      Gear.give(player, Saga.shards(3 + lv / 2));
      if (tale < COUNT) {
         Gear.give(player, new ItemStack(KEEPSAKES[tale]));
         Gear.give(player, new ItemStack(FOODS[tale], 3));
      } else {
         feasts.put(player.getUUID(), 20 * 45);
      }
      Saga.light(player, 40 + lv * 6);
      if (Combat.score(player, "lv") >= 1 && Combat.score(player, "lv") < Stats.SUMMIT) {
         Combat.score(player, "xp", Combat.score(player, "xp") + lv * 4);
         MinecraftServer server = player.level().getServer();
         server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(player.level()).withPosition(player.position()).withEntity(player).withSuppressedOutput(), "function aetherfall:gain");
      }
   }

   /** Everybody close by who stands at the same step. */
   private static List<ServerPlayer> together(ServerLevel level, Vec3 at, int tale, int step) {
      List<ServerPlayer> out = new ArrayList<>();
      for (ServerPlayer one : level.players()) {
         if (!one.isSpectator() && one.position().distanceToSqr(at) < TOGETHER * TOGETHER && step(Saga.page(one), tale) == step) {
            out.add(one);
         }
      }
      return out;
   }

   /** People of a town stand like statues otherwise: whoever is spoken to turns round, and back again after a while. */
   static void face(Villager who, ServerPlayer to) {
      turned.computeIfAbsent(who.getUUID(), id -> new float[] {who.getYRot(), 0})[1] = to.level().getServer().getTickCount() + 400;
      turn(who, (float)Math.toDegrees(Math.atan2(who.getX() - to.getX(), to.getZ() - who.getZ())));
   }

   private static void turn(Villager who, float yaw) {
      who.setYRot(yaw);
      who.setYBodyRot(yaw);
      who.setYHeadRot(yaw);
   }

   private static final Map<UUID, float[]> turned = new HashMap<>();

   /** A right click on somebody of a town. True when they had something to tell. */
   static boolean meet(ServerPlayer player, Villager who, int town) {
      if (!who.hasCustomName() || player.isShiftKeyDown() || !player.isAlive()) {
         return false;
      }
      String name = who.getCustomName().getString();
      CompoundTag page = Saga.page(player);
      for (int i = Lore.ALL.length - 1; i >= 0; i--) {
         Lore.Step step = Lore.ALL[i].town() == town ? now(page, i) : null;
         if (step == null || !name.equals(step.who())) {
            continue;
         }
         face(who, player);
         who.playSound(SoundEvents.VILLAGER_AMBIENT, 0.8F, who.getVoicePitch());
         if (step.kind() == Lore.BRING && count(player, step) < step.need()) {
            Aetherfall.send(player, new Waystone.Say(name, step.clues()[0] + " (" + count(player, step) + "/" + step.need() + ")"));
         } else {
            tell(player, i, step(page, i), step.kind() == Lore.SLAY ? GATE : SPEAK, step.kind() == Lore.SLAY && Saga.kills(page)[Lore.ALL[i].boss()] > 0 ? 1 : 0);
         }
         return true;
      }
      return false;
   }

   static Item wanted(Lore.Step step) {
      return BuiltInRegistries.ITEM.getValue(Identifier.parse(step.clues()[1]));
   }

   private static int count(ServerPlayer player, Lore.Step step) {
      return player.getInventory().countItem(wanted(step));
   }

   private static boolean beside(ServerPlayer player, int tale, Lore.Step step) {
      Towns.Site site = Towns.site(Lore.ALL[tale].town());
      int[] home = Lore.home(step.who());
      return site != null && home != null && player.level().dimension() == Level.OVERWORLD && player.position().distanceToSqr(place(site, home)) < 14 * 14;
   }

   /** Asked by the client: a talk came to its end, or a choice at the door of fog. */
   static void wish(ServerPlayer player, int what, int a, int b) {
      CompoundTag page = Saga.page(player);
      switch (what) {
         case 17 -> {
            int tale = a / 100, at = a % 100;
            if (tale < 0 || tale >= Lore.ALL.length) {
               return;
            }
            Lore.Step step = now(page, tale);
            if (step == null || step(page, tale) != at || step.kind() != Lore.TALK && step.kind() != Lore.BRING || !beside(player, tale, step)) {
               return;
            }
            if (step.picks().length > 0 && (b < 0 || b >= step.picks().length || !step.picks()[b].right())) {
               return;
            }
            if (step.kind() == Lore.BRING) {
               if (count(player, step) < step.need()) {
                  return;
               }
               Item wanted = wanted(step);
               player.getInventory().clearOrCountMatchingItems(stack -> stack.is(wanted), step.need(), player.inventoryMenu.getCraftSlots());
               player.inventoryMenu.broadcastChanges();
               player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 0.9F);
            }
            go(player, tale, b);
         }
         case 18 -> {
            Lore.Step step = a >= 0 && a < COUNT ? now(page, a) : null;
            if (step == null || step.kind() != Lore.SLAY || !beside(player, a, step)) {
               return;
            }
            int boss = Lore.ALL[a].boss();
            if (b == 0) {
               page.putInt("track", a + 1);
               Arena.begin(player, boss, null, player.level().getServer().getTickCount());
            } else if (b == 1) {
               map(player, page, a, boss);
            } else if (b == 2 && Saga.kills(page)[boss] > 0) {
               go(player, a, -1);
            }
         }
         case 19 -> {
            if (a >= 0 && a < Lore.ALL.length && open(page, a)) {
               page.putInt("track", page.getIntOr("track", 0) == a + 1 ? 0 : a + 1);
               Saga.touch(player);
            }
         }
         case 20 -> {
            int[] worn = worn(page);
            if (a >= 0 && a < worn.length && worn[a] > 0) {
               Gear.give(player, new ItemStack(KEEPSAKES[worn[a] - 1]));
               worn[a] = 0;
               page.putIntArray("charms", worn);
               Gear.forget(player.getUUID());
               Saga.touch(player);
            }
         }
         default -> {
         }
      }
   }

   private static void map(ServerPlayer player, CompoundTag page, int tale, int boss) {
      if ((page.getIntOr("maps", 0) & 1 << tale) != 0) {
         player.sendOverlayMessage(Component.literal("이 던전의 지도는 이미 받았습니다").withColor(0xFF8A7A));
      } else if (player.getInventory().getFreeSlot() < 0) {
         player.sendOverlayMessage(Component.literal("가방 한 칸을 비워 주세요").withColor(0xFF8A7A));
      } else {
         page.putInt("maps", page.getIntOr("maps", 0) | 1 << tale);
         MinecraftServer server = player.level().getServer();
         server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(player.level()).withPosition(player.position()).withEntity(player).withSuppressedOutput(), "loot give @s loot aetherfall:map/" + Saga.LAIR[boss]);
         Saga.touch(player);
      }
   }

   /** Called for everyone who has a share in a fallen giant. */
   static void felled(ServerPlayer player, int boss) {
      CompoundTag page = Saga.page(player);
      for (int i = 0; i < COUNT; i++) {
         Lore.Step step = now(page, i);
         if (step != null && step.kind() == Lore.SLAY && Lore.ALL[i].boss() == boss) {
            go(player, i, -1);
         }
      }
   }

   /** For whoever runs the world: straight to a step of a tale. */
   static void jump(ServerPlayer player, int tale, int step) {
      CompoundTag page = Saga.page(player);
      set(page, "tales", tale, Math.min(step, Lore.ALL[tale].steps().length));
      set(page, "parts", tale, 0);
      if (over(page, tale) && row(page, "ends")[tale] == 0) {
         set(page, "ends", tale, 1);
      }
      page.putInt("track", tale + 1);
      marks(player);
      Saga.touch(player);
   }

   /** What people of a town talk about while its tale goes on, and once it is over. */
   static String gossip(ServerPlayer player, Villager who, int town) {
      boolean over = over(Saga.page(player), town);
      if (who.entityTags().contains("afElder")) {
         return over ? Lore.THANKS[town][Math.floorMod(player.tickCount / 40, Lore.THANKS[town].length)] : null;
      }
      String[] lines = over ? Lore.AFTER[town] : Lore.BEFORE[town];
      return who.entityTags().contains("afGuild") || who.entityTags().contains("afPriest") || who.getRandom().nextInt(5) < 2 ? null : lines[who.getRandom().nextInt(lines.length)];
   }

   private static final String[] COOKS = {"빵장수 메이", "모피 상인 잉그리드", "버섯 상인 핀", "향신료 상인 야스민", "구름 찻집 주인 미르", "광부 볼린", "여관 주인 사쿠라"};

   /** The food of a town stands on the shelf of the one who makes it, also where the shop was filled long ago. */
   static void shelf(Villager who) {
      if (!who.hasCustomName() || !who.entityTags().contains("afStock") || who.entityTags().contains("afTreat")) {
         return;
      }
      for (int i = 0; i < COUNT; i++) {
         if (COOKS[i].equals(who.getCustomName().getString())) {
            who.getOffers().add(0, new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 4), new ItemStack(FOODS[i]), 999999, 0, 0));
            who.addTag("afTreat");
         }
      }
   }

   // ---- in the streets ---------------------------------------------------------------------------------------------

   private static final class Brawl {
      final Set<UUID> foes = new HashSet<>();
      Vec3 at;
      int step;
      int alone;
      /** Those who still wait behind the first ones, and how many are of the party. */
      int more;
      int many;
   }

   private static final Map<Integer, Brawl> brawls = new HashMap<>();
   private static final Map<UUID, Integer> feasts = new HashMap<>();

   static void close() {
      brawls.clear();
      turned.clear();
      feasts.clear();
      struck.clear();
   }

   static void forget(UUID player) {
      feasts.remove(player);
      struck.remove(player);
   }

   static void tick(ServerPlayer player) {
      powers(player);
      if (player.tickCount % 20 == 3) {
         CompoundTag page = Saga.page(player);
         if (page.getIntOr("meal", 0) > 0 && page.getLongOr("mealEnd", 0) <= player.level().getServer().overworld().getGameTime()) {
            page.putInt("meal", 0);
            Gear.forget(player.getUUID());
            Saga.touch(player);
         }
      }
      if (feasts.containsKey(player.getUUID())) {
         feast(player);
      }
      if (player.tickCount % 5 != 0 || !player.isAlive() || player.isSpectator()) {
         return;
      }
      Towns.Site site = Towns.within(player.level(), player.blockPosition());
      if (site == null) {
         return;
      }
      if (site.town() == 0 && player.tickCount % 40 == 0) {
         openings(player, site);
      }
      CompoundTag page = Saga.page(player);
      for (int i = 0; i < COUNT; i++) {
         Lore.Step step = Lore.ALL[i].town() == site.town() ? now(page, i) : null;
         if (step == null || step.spots() == null) {
            continue;
         }
         for (int k = 0; k < step.spots().length; k++) {
            Vec3 at = place(site, step.spots()[k]);
            double far = Math.hypot(player.getX() - at.x, player.getZ() - at.z), high = Math.abs(player.getY() - at.y);
            if (step.kind() == Lore.FIND && far < 2.6 && high < 4 && (row(page, "parts")[i] & 1 << k) == 0) {
               found(player, i, k, at);
               return;
            } else if (step.kind() == Lore.FIGHT && far < 15 && high < 8 && !brawls.containsKey(i) && settled(player.level(), at)) {
               rise(player, i, step, at);
               return;
            }
         }
      }
   }

   /** Right after a journey the land is there before its creatures are: nobody may rise until both can be seen. */
   private static boolean settled(ServerLevel level, Vec3 at) {
      for (int x = -8; x <= 8; x += 8) {
         for (int z = -8; z <= 8; z += 8) {
            BlockPos pos = BlockPos.containing(at.x + x, at.y, at.z + z);
            if (!level.isPositionEntityTicking(pos) || !level.areEntitiesLoaded(ChunkPos.containing(pos).pack())) {
               return false;
            }
         }
      }
      return true;
   }

   private static void found(ServerPlayer player, int tale, int spot, Vec3 at) {
      ServerLevel level = player.level();
      int stage = step(Saga.page(player), tale);
      Lore.Step step = Lore.ALL[tale].steps()[stage];
      if ((row(Saga.page(player), "parts")[tale] & 1 << spot) != 0) {
         return;
      }
      level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.6, at.z, 24, 0.3, 0.4, 0.3, 0.06);
      level.playSound(null, BlockPos.containing(at), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.3F);
      for (ServerPlayer one : together(level, at, tale, stage)) {
         CompoundTag page = Saga.page(one);
         int part = row(page, "parts")[tale] | 1 << spot;
         set(page, "parts", tale, part);
         tell(one, tale, stage, CLUE, spot);
         if (Integer.bitCount(part) >= step.need()) {
            go(one, tale, -1);
         } else {
            marks(one);
            Saga.touch(one);
         }
      }
   }

   static final String[][] FOES = {
      {"산채 척후병", "산채 부관", "red", "skeleton", "iron_helmet", "chainmail_chestplate", "iron_sword", ""},
      {"서리 망령", "잠들지 못한 파수꾼", "aqua", "stray", "leather_helmet", "leather_chestplate", "stone_axe", "10275327"},
      {"북소리에 홀린 사냥꾼", "홀린 사냥 대장", "green", "bogged", "leather_helmet", "leather_chestplate", "iron_axe", "3829302"},
      {"무덤 근위병", "무덤 근위대장", "yellow", "parched", "golden_helmet", "golden_chestplate", "golden_sword", ""},
      {"식은 별 그림자", "이름 없는 그림자", "light_purple", "skeleton", "leather_helmet", "leather_chestplate", "iron_sword", "1775416"},
      {"투기장의 망령", "투기장의 옛 챔피언", "gold", "skeleton", "golden_helmet", "iron_chestplate", "iron_axe", ""},
      {"꽃그늘 무사", "꽃그늘 검객", "light_purple", "stray", "leather_helmet", "leather_chestplate", "iron_sword", "16751052"}
   };

   /** Those who trouble a town step out of thin air around the place of the fight, the last of them a head taller. */
   private static void rise(ServerPlayer player, int tale, Lore.Step step, Vec3 at) {
      ServerLevel level = player.level();
      int stage = step(Saga.page(player), tale), left = step.need() - row(Saga.page(player), "parts")[tale];
      if (level.getDifficulty() == Difficulty.PEACEFUL) {
         player.sendSystemMessage(Component.literal("✦  평화로운 세계라 적이 싸우지 않고 물러갔습니다").withColor(0xFFD27A));
         go(player, tale, -1);
         return;
      }
      Brawl brawl = new Brawl();
      brawl.at = at;
      brawl.step = stage;
      brawl.many = Math.max(1, together(level, at, tale, stage).size());
      brawls.put(tale, brawl);
      int first = Math.min(left, 1 + brawl.many);
      brawl.more = left - first;
      wave(level, tale, brawl, first, player);
      level.playSound(null, BlockPos.containing(at), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 24, 1);
      for (ServerPlayer one : together(level, at, tale, stage)) {
         tell(one, tale, stage, ALARM, left);
      }
   }

   /** They come one after the other, one more at a time than there are players; whoever leads them comes last. */
   private static void wave(ServerLevel level, int tale, Brawl brawl, int count, ServerPlayer player) {
      String[] looks = FOES[tale];
      int lv = Lore.ALL[tale].level(), many = brawl.many;
      MinecraftServer server = level.getServer();
      Vec3 at = brawl.at;
      for (int i = 0; i < count; i++) {
         boolean chief = i == count - 1 && brawl.more == 0;
         BlockPos spot = count == 1 ? stand(level, at, level.getRandom().nextInt(8), 8) : stand(level, at, i, count);
         double life = (8 + lv * 4) * (chief ? 2.2 : 1) * (1 + 0.35 * Math.max(0, many - 1)), hurt = 1.4 + lv * 0.35 + (chief ? 1 : 0);
         String dye = looks[7].isEmpty() ? "" : ",components:{\"minecraft:dyed_color\":" + looks[7] + "}", mark = "afTale" + tale + "_" + i;
         String arms = i % 3 == 1 && !chief ? "bow" : looks[6];
         server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withPosition(Vec3.atBottomCenterOf(spot)).withSuppressedOutput(),
            "summon minecraft:" + looks[3] + " ~ ~ ~ {Tags:[\"afTale\",\"afSeen\",\"" + mark + "\"],PersistenceRequired:1b,DeathLootTable:\"aetherfall:none\",CustomNameVisible:" + (chief ? 1 : 0) + "b,CustomName:{text:\"" + looks[chief ? 1 : 0] + "\",color:\"" + looks[2] + "\"},Health:" + life
               + "f,attributes:[{id:\"minecraft:max_health\",base:" + life + "d},{id:\"minecraft:attack_damage\",base:" + hurt + "d},{id:\"minecraft:follow_range\",base:40d},{id:\"minecraft:scale\",base:" + (chief ? 1.4 : 1.05) + "d},{id:\"minecraft:knockback_resistance\",base:" + (chief ? 0.6 : 0.1) + "d}],equipment:{mainhand:{id:\"minecraft:" + arms
               + "\",count:1},head:{id:\"minecraft:" + looks[4] + "\",count:1" + dye + "},chest:{id:\"minecraft:" + looks[5] + "\",count:1" + dye + "}},drop_chances:{mainhand:0f,head:0f,chest:0f}}");
         for (Mob mob : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(spot).inflate(3), mob -> mob.entityTags().contains(mark))) {
            mob.removeTag(mark);
            mob.setTarget(player);
            brawl.foes.add(mob.getUUID());
            level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 1, mob.getZ(), 14, 0.3, 0.6, 0.3, 0.03);
         }
      }
   }

   private static BlockPos stand(ServerLevel level, Vec3 at, int i, int of) {
      for (int tries = 0; tries < 12; tries++) {
         double a = Math.PI * 2 * i / of + tries * 0.55, r = 6.5 - tries * 0.45;
         for (int up : new int[] {0, 1, -1, 2, -2}) {
            BlockPos pos = BlockPos.containing(at.x + Math.cos(a) * r, at.y + up, at.z + Math.sin(a) * r);
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
               && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
               return pos;
            }
         }
      }
      return BlockPos.containing(at);
   }

   /** One of them fell. */
   static void slain(LivingEntity dead) {
      if (!dead.entityTags().contains("afTale") || !(dead.level() instanceof ServerLevel level)) {
         return;
      }
      for (Map.Entry<Integer, Brawl> one : brawls.entrySet()) {
         Brawl brawl = one.getValue();
         int tale = one.getKey();
         if (!brawl.foes.remove(dead.getUUID())) {
            continue;
         }
         Lore.Step step = Lore.ALL[tale].steps()[brawl.step];
         for (ServerPlayer player : together(level, brawl.at, tale, brawl.step)) {
            // a breath between two blows
            player.heal(3);
            CompoundTag page = Saga.page(player);
            int part = Math.min(step.need(), row(page, "parts")[tale] + 1);
            set(page, "parts", tale, part);
            // nobody is left behind with one to go when the last has fallen
            if (part >= step.need() || brawl.foes.isEmpty() && brawl.more == 0) {
               go(player, tale, -1);
            } else {
               Saga.touch(player);
            }
         }
         return;
      }
   }

   static void pulse(MinecraftServer server) {
      if (server.getTickCount() % 20 != 0) {
         return;
      }
      ServerLevel level = server.overworld();
      turned.entrySet().removeIf(one -> {
         if (server.getTickCount() < one.getValue()[1]) {
            return false;
         }
         if (level.getEntity(one.getKey()) instanceof Villager who) {
            turn(who, one.getValue()[0]);
         }
         return true;
      });
      brawls.entrySet().removeIf(one -> {
         Brawl brawl = one.getValue();
         if (settled(level, brawl.at)) {
            brawl.foes.removeIf(id -> !(level.getEntity(id) instanceof LivingEntity foe) || !foe.isAlive());
         }
         brawl.alone = together(level, brawl.at, one.getKey(), brawl.step).stream().anyMatch(ServerPlayer::isAlive) ? 0 : brawl.alone + 1;
         if (brawl.more > 0 && brawl.foes.size() <= brawl.many && brawl.alone == 0) {
            brawl.more--;
            wave(level, one.getKey(), brawl, 1, together(level, brawl.at, one.getKey(), brawl.step).get(0));
            if (brawl.more == 0) {
               level.playSound(null, BlockPos.containing(brawl.at), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 24, 1.15F);
            }
         }
         for (UUID id : List.copyOf(brawl.foes)) {
            if (level.getEntity(id) instanceof Mob foe) {
               if (brawl.alone > 12) {
                  foe.discard();
               } else if (foe.position().distanceToSqr(brawl.at) > 34 * 34 || foe.getY() < brawl.at.y - 12) {
                  // whoever was pushed off a roof or an island climbs back into the fight
                  BlockPos back = stand(level, brawl.at, Math.floorMod(id.hashCode(), 8), 8);
                  foe.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                  foe.resetFallDistance();
               }
            }
         }
         return brawl.foes.isEmpty() && brawl.more == 0 || brawl.alone > 12;
      });
      if (server.getTickCount() % 100 == 0) {
         // whoever is left of a fight that is no more, after the world was closed in the middle of it
         for (Mob stray : level.getEntities(EntityTypeTest.forClass(Mob.class), mob -> mob.entityTags().contains("afTale"))) {
            if (brawls.values().stream().noneMatch(brawl -> brawl.foes.contains(stray.getUUID()))) {
               stray.discard();
            }
         }
      }
   }

   /** Rails of the harbour that stand in the way of its own piers and of the mole to the lighthouse: x, z, x, z at a height. */
   private static final int[][] OPENINGS = {
      {147, 67, 469, 153, 67, 469}, {219, 67, 469, 225, 67, 469}, {314, 67, 469, 326, 67, 469}, {415, 67, 469, 421, 67, 469}, {487, 67, 469, 493, 67, 469},
      {533, 68, 461, 536, 68, 465}, {540, 68, 520, 547, 68, 525}, {541, 68, 543, 546, 68, 549}
   };

   private static void openings(ServerPlayer player, Towns.Site site) {
      ServerLevel level = player.level();
      for (int[] one : OPENINGS) {
         Vec3 middle = place(site, new int[] {(one[0] + one[3]) / 2, one[1], (one[2] + one[5]) / 2});
         if (middle.distanceToSqr(player.position()) > 72 * 72 || !level.isLoaded(BlockPos.containing(middle))) {
            continue;
         }
         for (int x = one[0]; x <= one[3]; x++) {
            for (int z = one[2]; z <= one[5]; z++) {
               BlockPos pos = BlockPos.containing(place(site, new int[] {x, one[1], z}));
               if (level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.WALLS)) {
                  level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
      }
   }

   // ---- the feast of the seven lights ------------------------------------------------------------------------------

   private static final int[] LIGHTS = {0xFFE3A0, 0x9BE8FF, 0x8CFF9A, 0xFFB03A, 0xC9A0FF, 0xFF6A3A, 0xFF9CCB};

   private static void feast(ServerPlayer player) {
      int left = feasts.merge(player.getUUID(), -1, Integer::sum);
      if (left <= 0) {
         feasts.remove(player.getUUID());
         return;
      }
      if (left % 9 != 0 || player.level().dimension() != Level.OVERWORLD || Towns.site(0) == null) {
         return;
      }
      ServerLevel level = player.level();
      var random = level.getRandom();
      Vec3 at = place(Towns.site(0), new int[] {250 + random.nextInt(140), 74, 478 + random.nextInt(70)});
      if (at.distanceToSqr(player.position()) > 200 * 200) {
         return;
      }
      int color = LIGHTS[random.nextInt(LIGHTS.length)], other = LIGHTS[random.nextInt(LIGHTS.length)];
      ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
      var shapes = net.minecraft.world.item.component.FireworkExplosion.Shape.values();
      rocket.set(net.minecraft.core.component.DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(1 + random.nextInt(2), List.of(new net.minecraft.world.item.component.FireworkExplosion(
         shapes[random.nextInt(shapes.length)], it.unimi.dsi.fastutil.ints.IntList.of(color, other), it.unimi.dsi.fastutil.ints.IntList.of(0xFFFFFF), true, random.nextBoolean()))));
      level.addFreshEntity(new net.minecraft.world.entity.projectile.FireworkRocketEntity(level, at.x, at.y, at.z, rocket));
   }

   // ---- keepsakes, food and pieces of the past -------------------------------------------------------------------------

   static final Item[] KEEPSAKES = new Item[COUNT], FOODS = new Item[COUNT], MEMORIES = new Item[COUNT];
   static final String[] KEEPSAKE = {"샛별 렌즈 조각", "녹지 않는 눈물", "작은 북 '둥'", "태양의 눈 반지", "세라핀의 종이별", "브론의 불씨", "마지막 꽃잎"};
   static final String[] FOOD = {"메이의 소금빵", "꿀 생강차", "핀의 표고 수프", "대추야자 과자", "구름 솜사탕", "용암 스튜", "벚꽃 당고"};
   static final String[] MEMORY = {"삼백 년 전의 금화", "시그리드의 털장갑", "부러진 북채", "멈춘 해시계 바늘", "종이별 편지", "형제의 내기 장부", "금이 그어진 찻잔"};
   /** Stats of a keepsake while it is worn. */
   static final double[][] BLESS = {
      {Gear.FIND, 15, Gear.CRIT, 3}, {Gear.GUARD, 5, Gear.HEALTH, 2}, {Gear.HEALTH, 6}, {Gear.BOSS, 10}, {Gear.SPEED, 8}, {Gear.POWER, 8}, {Gear.CRIT, 5, Gear.HASTE, 5}
   };
   static final String[] BLESSING = {"장비 발견 +15%, 치명타 확률 +3%", "받는 피해 -5%, 최대 체력 +2", "최대 체력 +6", "보스 피해 +10%", "이동 속도 +8%", "공격력 +8%", "치명타 확률 +5%, 재사용 가속 +5%"};
   static final String[] POWER = {
      "어두운 곳에서 16칸 안의 적이 빛으로 드러납니다", "맞으면 주변 4칸의 적이 3초 동안 얼어붙듯 느려집니다 (8초마다)", "공격이 8번 맞을 때마다 북이 울려 8칸 안의 동료와 나를 체력 2만큼 회복합니다", "체력이 30% 아래인 적에게 주는 피해 +15%",
      "떨어져도 다치지 않고, 공중에서 웅크리면 천천히 내려옵니다", "불에 입는 피해 -80% (용암 제외), 때린 적이 불탑니다", "받는 피해를 10% 확률로 꽃잎처럼 흘려보냅니다"
   };
   static final double[][] TASTE = {
      {Gear.FIND, 20, Gear.HEALTH, 2}, {Gear.GUARD, 8}, {Gear.HEALTH, 8}, {Gear.BOSS, 10}, {Gear.SPEED, 10}, {Gear.POWER, 10}, {Gear.CRIT, 8}
   };
   static final String[] FLAVOUR = {"장비 발견 +20%, 최대 체력 +2", "받는 피해 -8%", "최대 체력 +8", "보스 피해 +10%", "이동 속도 +10%", "공격력 +10%", "치명타 확률 +8%"};
   private static final String[] SAID = {
      "겉은 바삭, 속은 짭짤. 삼백 년 묵은 기사도 울린 맛", "종소리만큼 확실하게 몸을 깨운다", "이번엔 정말로 표고다. 네리엘이 확인했다", "졸린 낙타도 벌떡 일어난다", "진짜 구름으로 만들었는데 이번엔 정말 솜사탕 맛이 난다", "용암은 안 들어갔다. 볼린 말로는 거의", "축제날에만 빚는 당고. 드디어 축제날이 왔다"
   };
   private static final String[] KEPT = {
      "등대의 렌즈에서 떨어진 조각. 불을 지키던 손의 온기가 남아 있다.", "얼음 여왕이 마지막으로 흘린 눈물. 이제는 따뜻하다.", "카안과 둥, 제일 친한 친구.", "백성이 어둠을 무서워하지 않도록 눈을 감지 못한 왕의 보물.",
      "아무 말도 적히지 않은 종이별. 무슨 말이든 될 수 있다.", "백 년 걸려 완성된 망치에서 튄 불씨. 주인 성격처럼 꺼지지 않는다.", "'늦었다. 미안하다. 축제는 재미있었나.'"
   };
   static final int MEAL = 20 * 60 * 8;

   static void install() {
      for (int i = 0; i < COUNT; i++) {
         int town = i;
         KEEPSAKES[i] = Armory.register("keepsake_" + Towns.KEYS[i], Rarity.EPIC, properties -> new Keepsake(properties, town));
         FOODS[i] = Armory.register("treat_" + Towns.KEYS[i], Rarity.UNCOMMON, properties -> new Treat(properties.stacksTo(16).food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.9F).alwaysEdible().build()), town));
         MEMORIES[i] = Armory.register("memory_" + Towns.KEYS[i], Rarity.RARE, properties -> new Memory(properties, town));
      }
   }

   static final class Keepsake extends Item {
      final int town;

      Keepsake(Properties properties, int town) {
         super(properties);
         this.town = town;
      }

      @Override
      public InteractionResult use(Level level, Player player, InteractionHand hand) {
         if (player instanceof ServerPlayer one) {
            CompoundTag page = Saga.page(one);
            int[] worn = worn(page);
            int room = room(page), free = -1;
            for (int i = 0; i < worn.length; i++) {
               if (worn[i] == this.town + 1) {
                  one.sendOverlayMessage(Component.literal("이미 같은 유품을 지니고 있습니다").withColor(0xFF8A7A));
                  return InteractionResult.FAIL;
               }
               free = free < 0 && i < room && worn[i] == 0 ? i : free;
            }
            if (free < 0) {
               one.sendOverlayMessage(Component.literal(room < 3 ? "유품 자리가 가득 찼습니다. 마을 이야기 " + (room == 1 ? 3 : COUNT) + "개를 끝내면 한 자리가 더 열립니다" : "유품 자리가 가득 찼습니다. 모험 일지의 마을 쪽에서 비울 수 있습니다").withColor(0xFF8A7A));
               return InteractionResult.FAIL;
            }
            worn[free] = this.town + 1;
            page.putIntArray("charms", worn);
            one.getItemInHand(hand).shrink(1);
            Gear.forget(one.getUUID());
            Saga.touch(one);
            one.sendOverlayMessage(Component.literal(KEEPSAKE[this.town] + "의 힘이 깨어났습니다").withColor(Towns.COLORS[this.town]));
            level.playSound(null, one.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.2F);
            level.playSound(null, one.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8F, 1.1F);
            one.level().sendParticles(ParticleTypes.END_ROD, one.getX(), one.getY() + 1, one.getZ(), 24, 0.4, 0.6, 0.4, 0.05);
         }
         return InteractionResult.SUCCESS;
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         lines.accept(Component.literal(Towns.NAMES[this.town] + "의 유품").withColor(Towns.COLORS[this.town]));
         lines.accept(Component.literal(BLESSING[this.town]).withColor(0x9CD4FF));
         lines.accept(Component.literal("✦ " + POWER[this.town]).withColor(0xFFD98A));
         lines.accept(Component.empty());
         lines.accept(Component.literal(KEPT[this.town]).withColor(0x8A93A6));
         lines.accept(Component.literal("우클릭  ·  지니기").withColor(0x9BF0A8));
      }
   }

   static final class Treat extends Item {
      final int town;

      Treat(Properties properties, int town) {
         super(properties);
         this.town = town;
      }

      @Override
      public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
         if (eater instanceof ServerPlayer player) {
            CompoundTag page = Saga.page(player);
            page.putInt("meal", this.town + 1);
            page.putLong("mealEnd", player.level().getServer().overworld().getGameTime() + MEAL);
            Gear.forget(player.getUUID());
            Saga.touch(player);
            player.heal(4);
            if (this.town == 1) {
               player.setTicksFrozen(0);
            }
         }
         return super.finishUsingItem(stack, level, eater);
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         lines.accept(Component.literal(Towns.NAMES[this.town] + "의 별미").withColor(Towns.COLORS[this.town]));
         lines.accept(Component.literal("8분 동안 " + FLAVOUR[this.town]).withColor(0x9CD4FF));
         lines.accept(Component.literal(SAID[this.town]).withColor(0x8A93A6));
         lines.accept(Component.literal("별미의 힘은 한 번에 하나만 이어집니다").withColor(0x7A8496));
      }
   }

   static final class Memory extends Item {
      final int town;

      Memory(Properties properties, int town) {
         super(properties);
         this.town = town;
      }

      @Override
      public InteractionResult use(Level level, Player player, InteractionHand hand) {
         if (player instanceof ServerPlayer one) {
            tell(one, this.town, 0, READ, 0);
         }
         return InteractionResult.SUCCESS;
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         lines.accept(Component.literal(Towns.NAMES[this.town] + "의 이야기").withColor(Towns.COLORS[this.town]));
         lines.accept(Component.literal("우클릭  ·  자세히 살펴보기").withColor(0x9BF0A8));
      }
   }

   /** Food and keepsakes among everything else that makes a player strong. */
   static void add(ServerPlayer player, double[] stat) {
      CompoundTag page = Saga.page(player);
      for (int one : worn(page)) {
         if (one > 0 && one <= COUNT) {
            Gear.add(stat, BLESS[one - 1]);
         }
      }
      int meal = page.getIntOr("meal", 0);
      if (meal > 0 && meal <= COUNT && page.getLongOr("mealEnd", 0) > player.level().getServer().overworld().getGameTime()) {
         Gear.add(stat, TASTE[meal - 1]);
      }
   }

   private static final Map<UUID, Integer> struck = new HashMap<>();

   private static void powers(ServerPlayer player) {
      if (!player.isAlive()) {
         return;
      }
      ServerLevel level = player.level();
      if (wears(player, 4)) {
         player.resetFallDistance();
         if (!player.onGround() && player.isShiftKeyDown() && player.getDeltaMovement().y < -0.1 && !player.getAbilities().flying && player.tickCount % 4 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, true, false));
         }
      }
      if (wears(player, 1) && player.getTicksFrozen() > 0) {
         player.setTicksFrozen(0);
      }
      if (player.tickCount % 30 == 11 && wears(player, 0) && level.getMaxLocalRawBrightness(player.blockPosition()) < 8) {
         for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16), mob -> mob instanceof Enemy && mob.isAlive())) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
         }
      }
   }

   /** What keepsakes make of a blow this player gives. */
   static float give(ServerPlayer player, LivingEntity target, float amount) {
      return wears(player, 3) && target.getHealth() < target.getMaxHealth() * 0.3F ? amount * 1.15F : amount;
   }

   /** And of one that is meant for them. */
   static float take(ServerPlayer player, DamageSource source, float amount) {
      if (wears(player, 5) && source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.LAVA)) {
         amount *= 0.2F;
      }
      if (wears(player, 6) && player.getRandom().nextInt(10) == 0) {
         player.level().sendParticles(ParticleTypes.CHERRY_LEAVES, player.getX(), player.getY() + 1.2, player.getZ(), 22, 0.5, 0.6, 0.5, 0.1);
         player.level().playSound(null, player.blockPosition(), SoundEvents.CHERRY_LEAVES_BREAK, SoundSource.PLAYERS, 1, 1.3F);
         amount *= 0.1F;
      }
      if (source.getEntity() instanceof LivingEntity && wears(player, 1) && Saga.ready(player, "tear", 160)) {
         for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(4), mob -> mob instanceof Enemy && !mob.entityTags().contains("afBoss"))) {
            mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3));
         }
         player.level().sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.8, player.getZ(), 60, 1.8, 0.5, 1.8, 0.05);
         player.level().playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6F, 1.6F);
      }
      return amount;
   }

   /** After a blow of this player has landed. */
   static void landed(ServerPlayer player, LivingEntity target) {
      if (wears(player, 5) && target.isAlive() && !target.entityTags().contains("afBoss")) {
         target.igniteForSeconds(3);
      }
      if (wears(player, 2) && struck.merge(player.getUUID(), 1, Integer::sum) >= 8) {
         struck.put(player.getUUID(), 0);
         ServerLevel level = player.level();
         level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 1.6F, 0.8F);
         for (ServerPlayer friend : level.players()) {
            if (friend.isAlive() && !friend.isSpectator() && friend.distanceToSqr(player) < 64) {
               friend.heal(2);
               level.sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + friend.getBbHeight() + 0.2, friend.getZ(), 2, 0.3, 0.1, 0.3, 0);
            }
         }
      }
   }

   // ---- messages -----------------------------------------------------------------------------------------------------

   /** A talk to show, the door of fog, a piece of the past to read, a step or a tale that ended, a clue, a call to arms. */
   static final int SPEAK = 0, GATE = 1, READ = 2, NEXT = 3, OVER = 4, CLUE = 5, ALARM = 6;

   record Scene(int tale, int step, int kind, int extra) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Scene> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("scene"));
      static final StreamCodec<FriendlyByteBuf, Scene> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.tale);
         buf.writeByte(m.step);
         buf.writeByte(m.kind);
         buf.writeByte(m.extra);
      }, buf -> new Scene(Math.floorMod(buf.readByte(), Lore.ALL.length), buf.readByte(), buf.readByte(), buf.readByte()));

      @Override
      public CustomPacketPayload.Type<Scene> type() {
         return TYPE;
      }
   }

   private Tales() {
   }
}