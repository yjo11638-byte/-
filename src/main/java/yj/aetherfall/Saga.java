package yj.aetherfall;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The story, the daily bounties, star light and world tiers: everything a player carries through the adventure. */
public final class Saga {
   static final int JOB = 0, KILL = 1, WEAR = 2, FORGE = 3, ELITE = 4, BOSS = 5, LEVEL = 6, VISIT = 7, RANK = 8, SKY = 9, LORDS = 10, STAR = 11, DUNGEON = 12, UNDEAD = 13, METEOR = 14, ANYBOSS = 15;

   /** gift: essence, shards, star light, and a piece of gear as set, part, grade (-1: none). */
   record Step(int chapter, String title, String task, int goal, int which, int need, int[] gift, String done, String... say) {
   }

   static final String[] CHAPTERS = {"1장  별빛의 서약", "2장  깨어난 왕들", "3장  망각의 그림자", "4장  추락한 하늘", "종장  밤하늘 너머"};

   static final Step[] STORY = {
      new Step(0, "별의 목소리", "직업책을 우클릭해 직업을 고르세요", JOB, 0, 1, new int[] {3, 0, 10, 0, 1, 1},
         "그 무기, 당신 손에서 빛나고 있어요. 역시 제가 잘못 본 게 아니었네요.",
         "…들리나요? 아, 드디어 눈을 떴군요! 저는 루미. 떨어진 별의 조각이에요.",
         "하늘이 무너지던 밤, 열아홉 개의 별이 땅에 떨어져 그곳의 주인들을 미치게 했어요.",
         "그 별들을 되돌릴 수 있는 건 서약을 맺은 사람뿐이에요. 직업책을 펼쳐 당신의 길을 골라 주세요."),
      new Step(0, "첫 사냥", "적 8마리 처치", KILL, 0, 8, new int[] {4, 0, 10, 0, 3, 1},
         "좋아요! 별빛이 조금씩 당신에게 모이고 있어요.",
         "밤이 되면 별에 홀린 것들이 돌아다녀요. 몸풀기로는 딱 좋은 상대죠.", "좌클릭은 평타, 우클릭과 Shift+우클릭, 그리고 R이 기술이에요."),
      new Step(0, "모험가의 차림", "세트 장비 2개를 착용", WEAR, 0, 2, new int[] {8, 0, 10, 0, 0, 1},
         "잘 어울려요! 같은 세트를 두 개, 네 개 모으면 숨은 힘이 깨어나요.",
         "제가 드린 옷, 입어 보셨어요? 떠돌이 모험가들의 옷이에요.", "장비에는 등급이 있어요. 등급이 높을수록 붙는 옵션도 많아져요."),
      new Step(0, "벼리기", "대장간에서 장비를 한 번 강화", FORGE, 0, 1, new int[] {6, 0, 10, -1, 0, 0},
         "반짝반짝해졌어요! 실패해도 장비가 부서지진 않으니 걱정 말아요.",
         "J를 눌러 모험 일지를 펼치고, 모루 그림을 눌러 보세요.", "별의 정수로 장비를 강화하고 승급할 수 있어요. 필요 없는 장비는 분해하면 정수가 돼요."),
      new Step(0, "별을 두른 자", "정예 몬스터 2마리 처치", ELITE, 0, 2, new int[] {8, 3, 20, 0, 2, 2},
         "해냈어요! 정예들은 좋은 장비를 잘 떨어뜨리니 보이면 놓치지 마세요.",
         "가끔 이름 앞에 별이 붙은 몬스터가 보일 거예요. 별빛을 삼켜 강해진 정예예요."),
      new Step(0, "첫 번째 시험", "타락한 파수꾼 처치 (Lv.3)", BOSS, 0, 1, new int[] {12, 5, 40, 1, 3, 2},
         "첫 번째 별이 하늘로 돌아갔어요. 보세요, 저기!",
         "레벨 3이 되면 던전 탭에서 타락한 파수꾼을 불러낼 수 있어요.", "바닥에 붉은 원이 차오르면 터지기 전에 벗어나세요. 고리 모양은 안쪽이 안전해요."),

      new Step(1, "힘을 기르다", "레벨 4 달성", LEVEL, 0, 4, new int[] {8, 0, 20, -1, 0, 0},
         "준비됐어요. 이제 왕들을 만나러 가요.",
         "다음 별은 산채의 주인이 품고 있어요. 그 전에 조금만 더 강해지죠.", "레벨이 오르면 능력치 탭에서 포인트를 나눠 주세요."),
      new Step(1, "연기 나는 산채", "발가르의 산채를 찾기", VISIT, 1, 1, new int[] {6, 0, 20, -1, 0, 0},
         "저 연기… 틀림없어요. 발가르의 산채예요.",
         "숲이나 평원 어딘가에 발가르의 산채가 있어요. 지도를 드릴게요.", "일지의 여정 탭에서 '지도 받기'를 눌러 보세요."),
      new Step(1, "강철맹세", "강철맹세 발가르 처치", BOSS, 1, 1, new int[] {14, 5, 40, 1, 1, 2},
         "발가르는 왕을 지키지 못한 기사였대요. 이제 편히 쉬겠죠.",
         "발가르는 돌진한 뒤 크게 내려찍어요. 옆으로 피하고 그 틈을 노리세요."),
      new Step(1, "두 번째 서약", "2차 전직 (Lv.5)", RANK, 0, 2, new int[] {14, 5, 30, 2, 0, 2},
         "와… 무기까지 모습이 바뀌었어요!",
         "레벨 5가 되면 전직 가이드에서 두 번째 서약을 맺을 수 있어요."),
      new Step(1, "별을 잃은 점성술사", "별을 잃은 세라핀 처치", BOSS, 2, 1, new int[] {14, 6, 40, 2, 1, 2},
         "세라핀은 별을 너무 사랑해서 그 안에 갇혀 버렸어요. …저를 만든 사람이기도 해요.",
         "별빛 첨탑의 꼭대기에 세라핀이 있어요.", "기술을 모을 때가 기회예요. 다만 겨눈 직선 위에는 서 있지 마세요."),
      new Step(1, "망국의 왕", "망국의 왕 알드릭 처치", BOSS, 5, 1, new int[] {16, 6, 40, 1, 0, 2},
         "왕관이 떨어지던 소리, 들으셨어요? 발가르에게도 들렸으면 좋겠어요.",
         "발가르가 지키려던 왕이 대성채에서 아직도 왕좌에 앉아 있어요."),
      new Step(1, "녹지 않는 눈물", "얼음 여왕 이스카리아 처치", BOSS, 7, 1, new int[] {16, 6, 40, 2, 3, 3},
         "눈이 그쳤어요. 여왕도 이제 봄을 볼 수 있겠죠.",
         "눈 덮인 평원의 얼음 궁전. 그곳만 백 년째 겨울이래요."),

      new Step(2, "거인의 묘지", "망각의 군주 모르가스 처치", BOSS, 3, 1, new int[] {18, 7, 40, 3, 3, 2},
         "잊힌 이름들이 하늘로 올라가요. 이제 아무도 잊지 않을 거예요.",
         "네더의 영혼 모래 골짜기에 거인의 뼈가 누워 있어요. 모르가스는 그 안에서 이름을 먹고 살아요."),
      new Step(2, "밀림의 북소리", "밀림의 수호자 카안 처치", BOSS, 8, 1, new int[] {18, 7, 40, 3, 2, 2},
         "북소리가 멎었어요. 숲이 다시 숨을 쉬네요.",
         "정글 사원에서 밤마다 북소리가 들린대요."),
      new Step(2, "태양을 삼킨 왕", "태양왕 세트라 처치", BOSS, 6, 1, new int[] {18, 8, 40, 2, 2, 3},
         "사막에 별이 떴어요. 몇백 년 만일까요?",
         "세트라는 밤을 없애려고 태양을 삼켰어요. 사막의 대신전으로 가요."),
      new Step(2, "검은 기도", "검은 주교 말라카이 처치", BOSS, 9, 1, new int[] {20, 8, 40, 2, 0, 3},
         "종소리가 멈췄어요. 이제 그 성당에는 바람만 남았네요.",
         "어두운 숲의 대성당에서 말라카이가 거꾸로 기도하고 있어요. 하늘을 다시 떨어뜨리려고요."),
      new Step(2, "추격자", "균열의 사냥꾼 네리아 처치", BOSS, 4, 1, new int[] {20, 8, 40, 3, 1, 3},
         "네리아는 균열 너머에서 무언가를 봤대요. 그래서 도망치지 못하게 된 거죠.",
         "네더의 뒤틀린 숲에 균열의 성채가 있어요. 네리아는 순간이동을 하니 뒤를 조심하세요."),
      new Step(2, "투신의 부름", "투신 브론 처치", BOSS, 10, 1, new int[] {20, 9, 40, 1, 2, 3},
         "브론이 웃었어요. 아마 처음으로 진 걸 거예요.",
         "사바나의 투기장에서 브론이 도전자를 기다려요. 고리 안쪽이 안전하다는 것, 기억하죠?"),
      new Step(2, "세 번째 서약", "3차 전직 (Lv.10)", RANK, 0, 3, new int[] {24, 10, 60, -1, 0, 0},
         "당신은 이제 저보다 밝게 빛나요. 정말이에요.",
         "마지막 서약이 남았어요. 레벨 10이 되면 전직 가이드를 펼쳐 보세요."),
      new Step(2, "꽃잎과 칼날", "벚꽃 검귀 하쿠렌 처치", BOSS, 11, 1, new int[] {24, 10, 50, 3, 0, 3},
         "마지막 꽃잎이 떨어졌어요. …아름다운 검이었어요.",
         "벚꽃 천탑의 검귀는 천 번을 이기고도 칼을 내려놓지 못했대요."),
      new Step(2, "재앙의 심장", "재앙의 군주 이그니스 처치", BOSS, 12, 1, new int[] {28, 12, 60, 1, 1, 3},
         "땅 위의 별은 모두 돌아갔어요. 하지만 하늘이… 아직 아파요.",
         "네더의 요새에서 가장 뜨거운 별이 타고 있어요. 이그니스를 막지 못하면 전부 불타 버려요."),

      new Step(3, "균열의 문", "추락한 하늘에 들어가기", SKY, 0, 1, new int[] {20, 8, 40, 4, 3, 2},
         "여기가… 제가 떨어진 곳이에요.",
         "추락한 하늘로 가는 균열의 문이 열렸어요. 던전 탭에서 문의 지도를 구할 수 있어요."),
      new Step(3, "다섯 개의 인장", "추락한 하늘의 지역 보스 5종 처치", LORDS, 0, 5, new int[] {40, 15, 100, 4, 1, 3},
         "다섯 인장이 모였어요. 거점의 제단이 우리를 부르고 있어요.",
         "다섯 지역의 주인이 인장을 하나씩 가지고 있어요.", "엘드린, 프리즈마, 바르칸, 오르보스, 셀레네. 모두 한때는 별을 지키던 이들이에요."),
      new Step(3, "하늘을 떠받친 자", "추락한 하늘 아스테리온 처치", BOSS, 18, 1, new int[] {60, 20, 150, 4, 0, 4},
         "아스테리온은 하늘을 무너뜨린 게 아니었어요. 마지막까지 떠받치고 있던 거예요…",
         "드디어 마지막 별이에요. 천공의 거점에 인장을 바치면 아스테리온이 깨어나요.", "무서우면 제 손을 잡아도 돼요. 아, 손이 너무 작나요?"),

      new Step(4, "새로운 밤하늘", "별자리에서 별 10개만큼 밝히기", STAR, 0, 10, new int[] {40, 10, 100, 4, 2, 3},
         "저기 가장 밝은 별 보여요? 당신 이름을 붙였어요.",
         "하늘이 돌아왔어요. 하지만 아직 빈자리가 많아요. 당신의 별자리로 채워 주세요.", "세계 단계를 올리면 더 강한 적과 더 좋은 전리품이 기다려요."),
   };

   static final String[] LAIR = {null, "keep", "spire", "ossuary", "citadel", "castle", "sun", "ice", "jungle", "cathedral", "arena", "pagoda", "infernal", "starlair", "crystallair", "emberlair", "abysslair", "frostlair", null};
   static final int TIERS = 5;
   static final int REACH = 48, TOGETHER = 32;
   private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> PREY = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, Aetherfall.at("enemies"));

   private static final Map<UUID, Integer> dirty = new HashMap<>();
   private static final Map<UUID, Map<String, Integer>> used = new HashMap<>();
   /** Prizes for somebody who was dead when the giant fell. */
   private static final Map<UUID, List<ItemStack>> owed = new HashMap<>();

   private Saga() {
   }

   // ---- what is kept ----------------------------------------------------------------------------------------------

   static final class Store extends SavedData {
      static final Codec<Store> CODEC = CompoundTag.CODEC.xmap(Store::new, store -> store.all);
      static final SavedDataType<Store> TYPE = new SavedDataType<>(Aetherfall.at("chronicle"), Store::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
      final CompoundTag all;

      Store() {
         this(new CompoundTag());
      }

      Store(CompoundTag all) {
         this.all = all;
      }
   }

   static Store store(MinecraftServer server) {
      return server.getDataStorage().computeIfAbsent(Store.TYPE);
   }

   /** The page of one player. Whoever writes on it calls touch afterwards. */
   static CompoundTag page(ServerPlayer player) {
      CompoundTag players = child(store(player.level().getServer()).all, "players");
      CompoundTag page = child(players, player.getStringUUID());
      if (!page.contains("kills")) {
         page.putInt("step", 0);
         page.putInt("count", 0);
         page.putInt("told", -1);
         page.putInt("map", -1);
         page.putInt("stars", 0);
         page.putInt("light", 0);
         page.putInt("points", 0);
         page.putInt("open", 1);
         page.putInt("found", 0);
         page.putBoolean("lumi", true);
         page.putIntArray("kills", new int[Foes.ALL.length]);
         page.putInt("day", -1);
      }
      return page;
   }

   private static CompoundTag child(CompoundTag of, String name) {
      if (of.getCompound(name).isEmpty()) {
         of.put(name, new CompoundTag());
      }
      return of.getCompound(name).orElseThrow();
   }

   static void touch(ServerPlayer player) {
      store(player.level().getServer()).setDirty();
      dirty.put(player.getUUID(), 1);
   }

   static int stars(ServerPlayer player) {
      return page(player).getIntOr("stars", 0);
   }

   static int tier(Level level) {
      return level instanceof ServerLevel server ? Math.max(1, Math.min(TIERS, store(server.getServer()).all.getIntOr("tier", 1))) : 1;
   }

   /** Whether somebody is part of the fight against this giant: anywhere on its field, or close to it elsewhere. */
   private static boolean with(ServerPlayer player, LivingEntity boss) {
      return Arena.shares(player, boss) || player.distanceToSqr(boss) < REACH * REACH;
   }

   static float toughness(LivingEntity boss) {
      int near = 0;
      if (boss.level() instanceof ServerLevel level) {
         for (ServerPlayer player : level.players()) {
            near += !player.isSpectator() && with(player, boss) ? 1 : 0;
         }
      }
      return Foes.bulk(Foes.number(boss)) * (1 + 0.6F * (tier(boss.level()) - 1)) * (1 + 0.3F * Math.max(0, near - 1));
   }

   /** Powers that rest after use; true starts the rest. */
   static boolean ready(ServerPlayer player, String power, int rest) {
      Map<String, Integer> mine = used.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
      int now = player.level().getServer().getTickCount();
      Integer last = mine.get(power);
      if (last != null && now - last < rest) {
         return false;
      }
      mine.put(power, now);
      return true;
   }

   static void forget(UUID player) {
      dirty.remove(player);
   }

   // ---- progress --------------------------------------------------------------------------------------------------

   static void tick(ServerPlayer player) {
      if (Combat.score(player, "lv") < 1) {
         return;
      }
      if (player.isAlive() && player.tickCount > 20 && owed.containsKey(player.getUUID())) {
         owed.remove(player.getUUID()).forEach(stack -> Gear.give(player, stack));
      }
      if (player.tickCount % 20 == 7 && player.isAlive()) {
         check(player);
      }
      if (player.tickCount % 200 == 40 && player.isAlive()) {
         touch(player);
      }
      if (player.tickCount % 5 == 0 && dirty.remove(player.getUUID()) != null) {
         send(player);
      }
   }

   static boolean visited(ServerPlayer player, String story) {
      AdvancementHolder holder = player.level().getServer().getAdvancements().get(Aetherfall.at("story/" + story));
      return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
   }

   private static int wearing(ServerPlayer player) {
      int n = 0;
      for (var slot : Gear.SLOTS) {
         n += player.getItemBySlot(slot).getItem() instanceof Gear.Piece ? 1 : 0;
      }
      return n;
   }

   private static int lords(int[] kills) {
      int n = 0;
      for (int i = 13; i <= 17; i++) {
         n += kills[i] > 0 ? 1 : 0;
      }
      return n;
   }

   static int[] kills(CompoundTag page) {
      return Arrays.copyOf(page.getIntArray("kills").orElse(new int[0]), Foes.ALL.length);
   }

   private static int reached(ServerPlayer player, CompoundTag page, Step step) {
      return switch (step.goal) {
         case JOB -> Combat.score(player, "job") > 0 ? 1 : 0;
         case WEAR -> wearing(player);
         case BOSS -> Math.min(1, kills(page)[step.which]);
         case LEVEL -> Combat.score(player, "lv");
         case VISIT -> visited(player, LAIR[step.which]) || kills(page)[step.which] > 0 ? 1 : 0;
         case RANK -> Combat.score(player, "job") == 0 ? 0 : Armory.rank(player, Combat.score(player, "job"));
         case SKY -> visited(player, "skyfall") ? 1 : 0;
         case LORDS -> lords(kills(page));
         case STAR -> Stars.spent(page.getIntOr("stars", 0));
         default -> page.getIntOr("count", 0);
      };
   }

   private static void check(ServerPlayer player) {
      CompoundTag page = page(player);
      found(player, page);
      bounties(player, page);
      int at = page.getIntOr("step", 0);
      if (at >= STORY.length) {
         return;
      }
      Step step = STORY[at];
      if (page.getIntOr("told", -1) < at) {
         page.putInt("told", at);
         word(player, 0, at, 0);
         touch(player);
         return;
      }
      int have = Math.min(step.need, reached(player, page, step));
      if (have != page.getIntOr("count", 0)) {
         page.putInt("count", have);
         touch(player);
      }
      if (have >= step.need) {
         page.putInt("step", at + 1);
         page.putInt("count", 0);
         reward(player, step.gift);
         word(player, 1, at, 0);
         player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6F, 1.2F);
         touch(player);
      }
   }

   private static void reward(ServerPlayer player, int[] gift) {
      if (gift[0] > 0) {
         Gear.give(player, Gear.essence(gift[0]));
      }
      if (gift[1] > 0) {
         Gear.give(player, shards(gift[1]));
      }
      light(player, gift[2]);
      if (gift[3] >= 0) {
         Gear.give(player, Gear.make(player.getRandom(), gift[3], gift[4], gift[5]));
      }
   }

   static ItemStack shards(int count) {
      ItemStack stack = new ItemStack(Items.AMETHYST_SHARD, count);
      stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(java.util.List.of(7501.0F), java.util.List.of(), java.util.List.of(), java.util.List.of()));
      stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("별의 파편").withStyle(style -> style.withColor(net.minecraft.ChatFormatting.YELLOW).withItalic(false)));
      stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
         Component.literal("/trigger af 메뉴에서 20개를 부적으로 교환").withStyle(style -> style.withColor(net.minecraft.ChatFormatting.GRAY).withItalic(false)))));
      net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean("afShard", true));
      return stack;
   }

   /** Star light fills the next star point. */
   static void light(ServerPlayer player, int amount) {
      if (amount <= 0) {
         return;
      }
      CompoundTag page = page(player);
      int light = page.getIntOr("light", 0) + amount, points = page.getIntOr("points", 0), before = points;
      while (light >= Stars.need(points) && points < 60) {
         light -= Stars.need(points);
         points++;
      }
      page.putInt("light", light);
      page.putInt("points", points);
      if (points > before) {
         word(player, 3, points - Stars.spent(page.getIntOr("stars", 0)), 0);
         player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.4F);
      }
      touch(player);
   }

   /** Remembers every kind of piece that was ever in the bag. */
   private static void found(ServerPlayer player, CompoundTag page) {
      int bits = page.getIntOr("found", 0), now = bits;
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         if (player.getInventory().getItem(i).getItem() instanceof Gear.Piece piece) {
            now |= 1 << piece.set * 4 + piece.part;
         }
      }
      if (now != bits) {
         page.putInt("found", now);
         touch(player);
      }
   }

   /** Something countable happened. */
   static void did(ServerPlayer player, int goal, int amount) {
      CompoundTag page = page(player);
      int at = page.getIntOr("step", 0);
      if (at < STORY.length && STORY[at].goal == goal && page.getIntOr("told", -1) >= at) {
         page.putInt("count", Math.min(STORY[at].need, page.getIntOr("count", 0) + amount));
         touch(player);
      }
      for (int i = 0; i < 3; i++) {
         int[] job = page.getIntArray("b" + i).orElse(null);
         if (job != null && job.length == 4 && job[0] == goal && job[2] < job[1]) {
            job = job.clone();
            job[2] = Math.min(job[1], job[2] + amount);
            page.putIntArray("b" + i, job);
            if (job[2] >= job[1]) {
               word(player, 2, i, 0);
            }
            touch(player);
         }
      }
   }

   // ---- bounties --------------------------------------------------------------------------------------------------

   static final int[] POOL = {KILL, ELITE, DUNGEON, UNDEAD, ANYBOSS, FORGE, METEOR};

   static String task(int goal, int need) {
      return switch (goal) {
         case KILL -> "적 " + need + "마리 처치";
         case ELITE -> "정예 몬스터 " + need + "마리 처치";
         case DUNGEON -> "던전의 적 " + need + "마리 처치";
         case UNDEAD -> "언데드 " + need + "마리 처치";
         case ANYBOSS -> "보스 " + need + "마리 토벌";
         case FORGE -> "장비 강화 " + need + "회 성공";
         default -> "떨어진 별 " + need + "개 차지";
      };
   }

   static String errand(int goal) {
      return switch (goal) {
         case KILL -> "밤길 청소";
         case ELITE -> "별빛 사냥꾼";
         case DUNGEON -> "던전 정리";
         case UNDEAD -> "잠들지 못한 자들";
         case ANYBOSS -> "거물 토벌";
         case FORGE -> "대장장이의 부탁";
         default -> "별을 줍는 밤";
      };
   }

   /** Essence, shards, star light, emeralds. */
   static int[] pay(int goal) {
      return switch (goal) {
         case KILL -> new int[] {8, 2, 30, 4};
         case UNDEAD -> new int[] {8, 2, 30, 4};
         case ELITE -> new int[] {10, 4, 40, 5};
         case DUNGEON -> new int[] {10, 3, 40, 6};
         case ANYBOSS -> new int[] {16, 6, 60, 10};
         case FORGE -> new int[] {8, 2, 20, 3};
         default -> new int[] {14, 5, 50, 6};
      };
   }

   private static void bounties(ServerPlayer player, CompoundTag page) {
      int day = (int)(player.level().getServer().overworld().getOverworldClockTime() / 24000);
      if (page.getIntOr("day", -1) == day) {
         return;
      }
      page.putInt("day", day);
      RandomSource random = player.getRandom();
      Set<Integer> taken = new HashSet<>();
      int level = Combat.score(player, "lv");
      for (int i = 0; i < 3; i++) {
         int goal;
         do {
            goal = POOL[random.nextInt(POOL.length)];
         } while (!taken.add(goal) || level < 4 && (goal == ANYBOSS || goal == DUNGEON) && taken.size() < 5);
         int need = switch (goal) {
            case KILL -> 20 + random.nextInt(3) * 5;
            case UNDEAD -> 12 + random.nextInt(3) * 4;
            case ELITE -> 2 + random.nextInt(2);
            case DUNGEON -> 8 + random.nextInt(3) * 2;
            case FORGE -> 2;
            default -> 1;
         };
         page.putIntArray("b" + i, new int[] {goal, need, 0, 0});
      }
      touch(player);
   }

   private static void claim(ServerPlayer player, int which) {
      CompoundTag page = page(player);
      int[] job = page.getIntArray("b" + which).orElse(null);
      if (job == null || job.length != 4 || job[2] < job[1] || job[3] != 0) {
         return;
      }
      job = job.clone();
      job[3] = 1;
      page.putIntArray("b" + which, job);
      int[] pay = pay(job[0]);
      reward(player, new int[] {pay[0], pay[1], pay[2], -1, 0, 0});
      Gear.give(player, new ItemStack(Items.EMERALD, pay[3]));
      player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.5F);
      touch(player);
   }

   // ---- kills, called from yj.aetherfall.mix ----------------------------------------------------------------------

   public static void slain(LivingEntity dead, DamageSource source) {
      if (!(dead.level() instanceof ServerLevel level) || dead instanceof ServerPlayer) {
         return;
      }
      ServerPlayer killer = source.getEntity() instanceof ServerPlayer direct ? direct : dead.getKillCredit() instanceof ServerPlayer credit ? credit : null;
      Set<String> tags = dead.entityTags();
      Tales.slain(dead);
      int boss = Foes.number(dead);
      if (boss >= 0) {
         if (killer == null && level.players().stream().noneMatch(player -> Arena.shares(player, dead))) {
            return;
         }
         for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isSpectator() && with(player, dead)) {
               felled(player, dead, boss);
            }
         }
         for (ServerPlayer player : Arena.fallen(dead)) {
            felled(player, dead, boss);
            run(player, "function aetherfall:boss/share");
            player.sendSystemMessage(Component.literal("✦  친구들이 " + Foes.ALL[boss].name() + " 토벌에 성공했습니다. 함께 싸운 몫을 받았습니다.").withColor(0xFFD27A));
         }
         return;
      }
      if (killer == null || !(dead instanceof Enemy)) {
         return;
      }
      RandomSource random = level.getRandom();
      double find = Stats.of(killer)[Stats.FIND];
      double luck = (1 + find / 100) * (1 + 0.15 * (tier(level) - 1));
      int lv = Combat.score(killer, "lv");
      Gear.slain(killer);
      did(killer, KILL, 1);
      if (dead.is(EntityTypeTags.UNDEAD)) {
         did(killer, UNDEAD, 1);
      }
      boolean elite = tags.contains("afElite"), dungeon = tags.contains("afDun");
      if (dungeon) {
         did(killer, DUNGEON, 1);
      }
      if (elite) {
         did(killer, ELITE, 1);
      }
      light(killer, elite ? 5 : dungeon ? 2 : 1);
      // whoever hunts together learns together, no matter who strikes last
      for (ServerPlayer friend : List.copyOf(level.players())) {
         if (friend == killer || !friend.isAlive() || friend.isSpectator() || Combat.score(friend, "lv") < 1 || friend.distanceToSqr(dead) > TOGETHER * TOGETHER) {
            continue;
         }
         did(friend, KILL, 1);
         if (dead.is(EntityTypeTags.UNDEAD)) {
            did(friend, UNDEAD, 1);
         }
         if (dungeon) {
            did(friend, DUNGEON, 1);
         }
         if (elite) {
            did(friend, ELITE, 1);
         }
         light(friend, elite ? 5 : dungeon ? 2 : 1);
         if (dead.is(PREY) && Combat.score(friend, "lv") < Stats.SUMMIT) {
            Combat.score(friend, "xp", Combat.score(friend, "xp") + (elite ? 3 : 1));
            run(friend, "function aetherfall:gain");
         }
      }
      if (random.nextDouble() < (elite ? 0.40 : dungeon ? 0.06 : 0.012) * luck) {
         Gear.drop(killer, dead.position(), Gear.make(random, any(random, lv, level), random.nextInt(4), Gear.grade(random, find + 25 * (tier(level) - 1), elite ? 1 : 0)));
      }
      if (random.nextDouble() < (elite ? 1 : dungeon ? 0.25 : 0.06) * luck) {
         Gear.drop(killer, dead.position(), Gear.essence(elite ? 2 + random.nextInt(3) : 1));
      }
   }

   /** A set that suits the level. The gear of the fallen sky stays there. */
   static int any(RandomSource random, int level, ServerLevel where) {
      if (where.dimension().identifier().equals(Aetherfall.at("skyfall")) && random.nextInt(3) == 0) {
         return 4;
      }
      int n = 1;
      while (n < 4 && Gear.KINDS[n].level() <= level) {
         n++;
      }
      return random.nextInt(n);
   }

   private static void run(ServerPlayer player, String command) {
      MinecraftServer server = player.level().getServer();
      server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(player.level()).withPosition(player.position()).withEntity(player).withSuppressedOutput(), command);
   }

   /** The prize of a giant lies where it fell; whoever is dead or elsewhere finds it in the bag later. */
   private static void prize(ServerPlayer player, LivingEntity dead, ItemStack stack) {
      if (player.isAlive() && player.level() == dead.level()) {
         Gear.drop(player, dead.position(), stack);
      } else {
         owed.computeIfAbsent(player.getUUID(), id -> new java.util.ArrayList<>()).add(stack);
      }
   }

   private static void felled(ServerPlayer player, LivingEntity dead, int boss) {
      CompoundTag page = page(player);
      int[] kills = kills(page);
      boolean first = kills[boss]++ == 0;
      page.putIntArray("kills", kills);
      RandomSource random = player.getRandom();
      int tier = tier(player.level());
      double find = Stats.of(player)[Stats.FIND] + 50 * (tier - 1);
      int least = Math.min(4, (boss == 18 ? 3 : boss >= 13 ? 2 : Foes.ALL[boss].level() >= 7 ? 1 : 0) + (first ? 1 : 0) + (tier >= 4 ? 1 : 0));
      prize(player, dead, Gear.make(random, Gear.FROM[boss], random.nextInt(4), Gear.grade(random, find, least)));
      if (random.nextDouble() < 0.45 + 0.1 * (tier - 1)) {
         prize(player, dead, Gear.make(random, Gear.FROM[boss], random.nextInt(4), Gear.grade(random, find, 0)));
      }
      prize(player, dead, Gear.essence(4 + Foes.ALL[boss].level() / 2 + 3 * (tier - 1)));
      light(player, 30 + Foes.ALL[boss].level() * 2);
      Tales.felled(player, boss);
      Gear.slain(player);
      // a giant teaches more than its share of the hunt
      if (Combat.score(player, "lv") < Stats.SUMMIT) {
         Combat.score(player, "xp", Combat.score(player, "xp") + Foes.ALL[boss].level() * 2);
         MinecraftServer server = player.level().getServer();
         server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(player.level()).withPosition(player.position()).withEntity(player).withSuppressedOutput(), "function aetherfall:gain");
      }
      did(player, ANYBOSS, 1);
      did(player, KILL, 1);
      if (boss == 18 && tier < TIERS && page.getIntOr("open", 1) <= tier) {
         page.putInt("open", tier + 1);
         player.sendSystemMessage(Component.literal("✦  세계 " + (tier + 1) + "단계가 열렸습니다. 모험 일지의 던전 탭에서 고를 수 있어요.").withColor(0xFFD27A));
      }
      touch(player);
   }

   // ---- wishes from the journal -----------------------------------------------------------------------------------

   static void handle(ServerPlayer player, int what, int a, int b) {
      // the stones know everybody, even those who have not chosen a job yet
      if (Combat.score(player, "lv") < 1 && what != 12 && what != 15 && what != 16 && what < 17 || player.isSpectator()) {
         return;
      }
      CompoundTag page = page(player);
      switch (what) {
         case 0 -> touch(player);
         case 1 -> {
            if (a >= 0 && a < 3) {
               claim(player, a);
            }
         }
         case 2 -> {
            int bits = page.getIntOr("stars", 0);
            if (a >= 0 && a < Stars.ALL.length && Stars.open(bits, a) && page.getIntOr("points", 0) - Stars.spent(bits) >= Stars.cost(a)) {
               page.putInt("stars", bits | 1 << a);
               Gear.forget(player.getUUID());
               player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 0.8F + a % 6 * 0.12F);
               touch(player);
            }
         }
         case 3 -> {
            page.putInt("stars", 0);
            Gear.forget(player.getUUID());
            touch(player);
         }
         case 4, 5, 6, 7 -> Gear.forge(player, a, what - 4);
         case 8 -> map(player, page);
         case 9 -> {
            // maps and charms still belong to the data pack
            if (a >= 41 && a <= 57 || a >= 61 && a <= 79 || a == 81 || a == 82 || a == 107 || a >= 110 && a <= 116) {
               trigger(player, a);
            }
         }
         case 10 -> {
            if (a >= 1 && a <= page.getIntOr("open", 1) && a != tier(player.level())) {
               Store store = store(player.level().getServer());
               store.all.putInt("tier", a);
               store.setDirty();
               for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
                  other.sendSystemMessage(Component.literal("✦  세계가 " + a + "단계로 바뀌었습니다").withColor(0xFFD27A));
                  touch(other);
               }
            }
         }
         case 12 -> Waystone.wish(player, a);
         case 15 -> Waystone.touch(player);
         case 16 -> Waystone.lead(player, a);
         case 17, 18, 19, 20 -> Tales.wish(player, what, a, b);
         case 13 -> Stats.spend(player, a, b);
         case 14 -> Stats.reset(player);
         case 11 -> {
            page.putBoolean("lumi", a != 0);
            touch(player);
         }
         default -> {
         }
      }
   }

   private static void trigger(ServerPlayer player, int value) {
      var board = player.level().getServer().getScoreboard();
      var objective = board.getObjective("af");
      if (objective != null) {
         board.getOrCreatePlayerScore(player, objective).set(value);
         touch(player);
      }
   }

   static int lairDimension(int boss) {
      return boss == 3 || boss == 4 || boss == 12 ? 1 : boss >= 13 ? 2 : 0;
   }

   /** One free map for every place the story sends the player to. */
   private static void map(ServerPlayer player, CompoundTag page) {
      int at = page.getIntOr("step", 0);
      if (at >= STORY.length || page.getIntOr("map", -1) >= at) {
         return;
      }
      Step step = STORY[at];
      String lair = step.goal == SKY ? "gate" : (step.goal == VISIT || step.goal == BOSS) && step.which >= 0 ? LAIR[step.which] : null;
      if (lair == null) {
         return;
      }
      int where = step.goal == SKY ? 0 : lairDimension(step.which);
      Identifier here = player.level().dimension().identifier();
      Identifier need = where == 0 ? Identifier.withDefaultNamespace("overworld") : where == 1 ? Identifier.withDefaultNamespace("the_nether") : Aetherfall.at("skyfall");
      if (!here.equals(need)) {
         player.sendOverlayMessage(Component.literal((where == 0 ? "오버월드" : where == 1 ? "네더" : "추락한 하늘") + "에서 받을 수 있는 지도예요").withColor(0xFF8A7A));
         return;
      }
      if (player.getInventory().getFreeSlot() < 0) {
         player.sendOverlayMessage(Component.literal("가방 한 칸을 비워 주세요").withColor(0xFF8A7A));
         return;
      }
      page.putInt("map", at);
      MinecraftServer server = player.level().getServer();
      server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(player.level()).withPosition(player.position()).withEntity(player).withSuppressedOutput(),
         "loot give @s loot aetherfall:map/" + lair);
      touch(player);
   }

   // ---- messages --------------------------------------------------------------------------------------------------

   private static void word(ServerPlayer player, int kind, int a, int b) {
      Aetherfall.send(player, new Word(kind, a, b));
   }

   static void send(ServerPlayer player) {
      CompoundTag out = page(player).copy();
      out.putInt("tier", tier(player.level()));
      Gear.Sum sum = Gear.sum(player);
      int[] stat = new int[Gear.STATS];
      for (int i = 0; i < stat.length; i++) {
         stat[i] = (int)Math.round(sum.stat[i] * 10);
      }
      out.putIntArray("sum", stat);
      out.putIntArray("sets", sum.sets.clone());
      int[] score = new int[8];
      String[] keys = {"str", "dex", "int", "vit", "luk", "wis", "pt", "raid"};
      for (int i = 0; i < keys.length; i++) {
         score[i] = Combat.score(player, keys[i]);
      }
      out.putIntArray("score", score);
      Aetherfall.send(player, new Page(out));
   }

   record Page(CompoundTag tag) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Page> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("page"));
      static final StreamCodec<FriendlyByteBuf, Page> CODEC = StreamCodec.of((buf, m) -> buf.writeNbt(m.tag), buf -> {
         CompoundTag tag = buf.readNbt();
         return new Page(tag == null ? new CompoundTag() : tag);
      });

      @Override
      public CustomPacketPayload.Type<Page> type() {
         return TYPE;
      }
   }

   /** kind: 0 a step begins, 1 a step is done, 2 a bounty is done, 3 star points are waiting. */
   record Word(int kind, int a, int b) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Word> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("word"));
      static final StreamCodec<FriendlyByteBuf, Word> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.kind);
         buf.writeVarInt(m.a);
         buf.writeVarInt(m.b);
      }, buf -> new Word(buf.readByte(), buf.readVarInt(), buf.readVarInt()));

      @Override
      public CustomPacketPayload.Type<Word> type() {
         return TYPE;
      }
   }

   record Wish(int what, int a, int b) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Wish> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("wish"));
      static final StreamCodec<FriendlyByteBuf, Wish> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.what);
         buf.writeVarInt(m.a);
         buf.writeVarInt(m.b);
      }, buf -> new Wish(buf.readByte(), buf.readVarInt(), buf.readVarInt()));

      @Override
      public CustomPacketPayload.Type<Wish> type() {
         return TYPE;
      }
   }
}
