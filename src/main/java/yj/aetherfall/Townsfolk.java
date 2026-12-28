package yj.aetherfall;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Everyone who lives in a town: what the merchants sell, and what the others have to say. */
public final class Townsfolk {
   private static final int ENDLESS = 1 << 20;
   /** The set each town's smiths work on. */
   private static final int[] CRAFT = {0, 1, 0, 2, 2, 1, 3};

   private static final String[][] ELDER = {
      {"루미나르에 온 걸 환영해요. 한 번 찾아가 소환석을 저장한 마을이라면, 광장의 소환석으로 언제든 단숨에 갈 수 있답니다.", "대성당까지는 큰길을 따라 곧장 올라가세요. 꼭대기에서 보는 바다는 평생 잊지 못할 거예요.", "시장은 광장 북서쪽, 모험가 길드는 북동쪽 단에 있어요.", "귀환석을 잃어버렸다면 길잡이 토마를 찾아가세요."},
      {"불가로 오게, 이방인. 프로스트헬름에서는 손님의 잔이 비는 법이 없네.", "빙하 너머에서 들리는 소리는 바람이 아니야. 밤에는 성벽 안에 있게.", "강철 맹세의 갑옷은 토르발이 가장 잘 만들지."},
      {"나무가 당신을 받아들였군요. 그렇다면 우리도 그러겠습니다.", "뿌리 아래의 버섯은 먹지 마세요. 핀이 파는 것만 빼고요.", "이 나무는 하늘이 무너지던 날에도 서 있었습니다."},
      {"술탄께서는 물을 아끼는 자와 이야기를 아끼지 않는 자를 좋아하십니다.", "사막의 무덤에는 잠들지 못한 왕이 있습니다. 부디 문을 함부로 열지 마십시오.", "해가 진 뒤 탑에 올라 보십시오. 등불이 별보다 많습니다."},
      {"발밑을 조심하세요. 여기서는 떨어지는 시간이 꽤 깁니다.", "이 섬들은 추락한 하늘에서 떨어지지 않은 마지막 조각이에요.", "바람이 좋은 날에는 비행선 종소리가 바다까지 들린답니다."},
      {"깊이 내려올수록 뜨겁고, 뜨거울수록 좋은 쇠가 나오지!", "세계의 모루는 한 번도 식은 적이 없다. 식는 날이 세상 끝나는 날이야.", "브론 그 녀석도 한때는 여기서 망치를 잡았지. 그 이야기는 술 없이는 못 해."},
      {"먼 길 오셨네요. 우선 온천에 몸부터 담그세요.", "오층탑 꼭대기의 종은 봄이 끝나는 날에만 울립니다. 이곳의 봄은 끝난 적이 없지만요.", "하쿠렌은 이 마을의 검사였어요. 꽃이 지던 밤까지는요."}
   };
   private static final String[] GUILD = {"의뢰는 모험 일지에서 확인하게. 세 개를 채우면 하루가 알차지.", "보스는 체력이 줄면 전혀 다른 싸움을 걸어온다. 새 동작이 보이면 욕심내지 말고 거리를 벌려.", "능력치를 어떻게 찍을지는 자네 몫이야. 다만 체력 없이 오래 산 모험가는 본 적이 없네."};
   private static final String[] PRIEST = {"별은 떨어진 뒤에도 길을 비춥니다. 별자리를 밝히세요.", "이 창의 빛은 추락한 하늘을 기억하려고 만든 것입니다.", "다치셨다면 시장의 피오나에게 물약을 받아 가세요."};
   private static final String[][] TALK = {
      {"오늘은 바람이 좋아서 배가 일찍 들어왔대요.", "광장의 소환석, 밤에 보면 정말 예뻐요.", "시장 빵은 아침에 사야 해요. 점심이면 다 팔린다니까요.", "항구 밖 석상은 도시를 세운 두 기사님이래요.", "모험가님이죠? 신발만 봐도 알아요.", "대성당 계단을 세다가 늘 까먹어요.", "등대지기는 말수가 적지만 좋은 분이에요."},
      {"손이 시리면 불가로 오세요.", "어젯밤에 빙하가 또 울었어요.", "엄니 문을 지날 땐 고개를 숙이는 게 예의예요.", "모피 없이 북쪽으로 가면 안 돼요."},
      {"쉿, 나무가 자고 있어요.", "구름다리는 뛰어도 안 무너져요. 아마도요.", "엘라리엔 님은 저 나무만큼 오래 사셨대요."},
      {"물 한 잔 하고 가세요. 샘물은 공짜랍니다.", "모래폭풍이 오면 돔 아래로 뛰세요.", "카림의 보석은 진짜예요. 값도 진짜고요."},
      {"아래를 보지 마세요. 저는 안 봐요.", "비행선이 오늘은 늦네요.", "구름은 솜사탕 맛이 안 나요. 먹어 봤어요."},
      {"망치 소리가 안 들리면 잠이 안 와요.", "용암 근처에서는 수염을 묶으세요.", "맥주집은 해 지기 전에 자리가 없어요."},
      {"온천은 저쪽이에요. 수건은 가져왔죠?", "꽃잎이 어깨에 앉으면 좋은 일이 생긴대요.", "종소리가 들리면 저녁 먹을 시간이에요."}
   };

   private Townsfolk() {
   }

   /** A right click on someone of a town; null leaves it to the game. */
   public static InteractionResult meet(Villager who, Player player) {
      if (!(player instanceof ServerPlayer guest) || !who.entityTags().contains("afTown") || who.isBaby() || who.isSleeping()) {
         return null;
      }
      Towns.Site site = Towns.within(who.level(), who.blockPosition());
      int town = site == null ? 0 : site.town();
      if (site != null && Tales.meet(guest, who, town)) {
         return InteractionResult.SUCCESS_SERVER;
      }
      if (who.entityTags().contains("afTrade")) {
         Tales.shelf(who);
         if (who.entityTags().contains("afStock") || who.getTradingPlayer() != null) {
            return null;
         }
         for (String tag : who.entityTags()) {
            if (tag.startsWith("af_")) {
               who.setOffers(stock(tag.substring(3), town, who.getRandom()));
               who.addTag("afStock");
               Tales.shelf(who);
               return null;
            }
         }
         return null;
      }
      String[] lines = who.entityTags().contains("afGuild") ? GUILD : who.entityTags().contains("afPriest") ? PRIEST : who.entityTags().contains("afElder") ? ELDER[town] : TALK[town];
      int turn = who.entityTags().contains("afElder") ? guest.tickCount / 40 : who.getRandom().nextInt(lines.length);
      String name = who.hasCustomName() ? who.getCustomName().getString() : Towns.NAMES[town] + " 주민";
      String word = lines[Math.floorMod(turn, lines.length)], news = Tales.gossip(guest, who, town);
      Tales.face(who, guest);
      Aetherfall.send(guest, new Waystone.Say(name, news == null ? word : news));
      who.playSound(net.minecraft.sounds.SoundEvents.VILLAGER_AMBIENT, 0.8F, who.getVoicePitch());
      return InteractionResult.SUCCESS_SERVER;
   }

   // ---- the goods -------------------------------------------------------------------------------------------------

   private static void sell(MerchantOffers to, int price, ItemStack what) {
      to.add(new MerchantOffer(new ItemCost(Items.EMERALD, price), what, ENDLESS, 0, 0));
   }

   private static void sell(MerchantOffers to, int price, Item what, int count) {
      sell(to, price, new ItemStack(what, count));
   }

   private static void buy(MerchantOffers to, Item what, int count, int pay) {
      to.add(new MerchantOffer(new ItemCost(what, count), new ItemStack(Items.EMERALD, pay), ENDLESS, 0, 0));
   }

   private static Item dyed(String name) {
      return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name));
   }

   private static ItemStack brew(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> what) {
      return PotionContents.createItemStack(Items.POTION, what);
   }

   private static void armour(MerchantOffers to, int set, int grade, int price, RandomSource random) {
      for (int part = 0; part < 4; part++) {
         sell(to, price + new int[] {2, 6, 4, 0}[part], Gear.make(random, set, part, grade));
      }
   }

   static MerchantOffers stock(String job, int town, RandomSource random) {
      MerchantOffers to = new MerchantOffers();
      int craft = CRAFT[town];
      switch (job) {
         case "farmer" -> {
            buy(to, Items.WHEAT, 20, 1);
            buy(to, Items.CARROT, 22, 1);
            sell(to, 1, Items.BREAD, 6);
            sell(to, 2, Items.GOLDEN_CARROT, 4);
            sell(to, 1, Items.PUMPKIN_PIE, 4);
            sell(to, 9, Items.GOLDEN_APPLE, 1);
            sell(to, 1, Items.APPLE, 8);
         }
         case "butcher" -> {
            buy(to, Items.BEEF, 8, 1);
            buy(to, Items.PORKCHOP, 8, 1);
            sell(to, 1, Items.COOKED_BEEF, 4);
            sell(to, 1, Items.COOKED_PORKCHOP, 4);
            sell(to, 1, Items.TORCH, 24);
            sell(to, 3, brew(Potions.HEALING));
            sell(to, 2, Items.RABBIT_STEW, 1);
         }
         case "fisherman" -> {
            buy(to, Items.COD, 12, 1);
            buy(to, Items.STRING, 14, 1);
            sell(to, 1, Items.COOKED_SALMON, 5);
            sell(to, 3, Items.FISHING_ROD, 1);
            sell(to, 2, Items.OAK_BOAT, 1);
            sell(to, 5, brew(Potions.WATER_BREATHING));
            sell(to, 12, Items.NAUTILUS_SHELL, 1);
         }
         case "fletcher" -> {
            buy(to, Items.STICK, 32, 1);
            buy(to, Items.FEATHER, 20, 1);
            sell(to, 1, Items.ARROW, 20);
            sell(to, 2, Items.SPECTRAL_ARROW, 12);
            sell(to, 3, Items.BOW, 1);
            sell(to, 4, Items.CROSSBOW, 1);
            sell(to, 5, brew(Potions.SWIFTNESS));
         }
         case "leatherworker" -> {
            buy(to, Items.LEATHER, 6, 1);
            buy(to, Items.RABBIT_HIDE, 9, 1);
            sell(to, 6, Items.SADDLE, 1);
            sell(to, 4, Items.LEAD, 2);
            armour(to, 0, 0, 7, random);
         }
         case "weaponsmith", "toolsmith" -> {
            buy(to, Items.IRON_INGOT, 4, 1);
            buy(to, Items.GOLD_INGOT, 3, 1);
            buy(to, Items.DIAMOND, 1, 4);
            sell(to, 6, Gear.essence(1));
            sell(to, 5, Saga.shards(2));
            sell(to, 8, Items.IRON_PICKAXE, 1);
            sell(to, 3, Items.SHIELD, 1);
            sell(to, 26, Items.DIAMOND_PICKAXE, 1);
         }
         case "armorer" -> {
            buy(to, Items.COAL, 15, 1);
            armour(to, craft, 0, 9, random);
            armour(to, craft, 1, 24, random);
         }
         case "mason" -> {
            buy(to, Items.CLAY_BALL, 10, 1);
            buy(to, Items.QUARTZ, 12, 1);
            sell(to, 1, Items.STONE_BRICKS, 32);
            sell(to, 1, Items.POLISHED_ANDESITE, 32);
            sell(to, 2, Items.CALCITE, 32);
            sell(to, 2, Items.QUARTZ_BLOCK, 8);
            sell(to, 3, Items.SEA_LANTERN, 8);
         }
         case "shepherd" -> {
            buy(to, dyed("white_wool"), 18, 1);
            sell(to, 2, dyed("white_bed"), 1);
            sell(to, 2, dyed("blue_bed"), 1);
            sell(to, 1, dyed("white_wool"), 8);
            sell(to, 1, dyed("blue_carpet"), 16);
            sell(to, 3, Items.PAINTING, 3);
         }
         case "librarian" -> {
            buy(to, Items.PAPER, 24, 1);
            buy(to, Items.BOOK, 4, 1);
            sell(to, 3, Items.EXPERIENCE_BOTTLE, 3);
            sell(to, 6, Gear.essence(1));
            sell(to, 5, Saga.shards(2));
            sell(to, 4, brew(Potions.NIGHT_VISION));
            sell(to, 7, Items.BOOKSHELF, 3);
         }
         case "cartographer" -> {
            buy(to, Items.GLASS_PANE, 11, 1);
            sell(to, 24, Waystone.HOME, 1);
            sell(to, 4, Items.COMPASS, 1);
            sell(to, 4, Items.CLOCK, 1);
            sell(to, 6, Items.SPYGLASS, 1);
            sell(to, 5, Items.ENDER_PEARL, 1);
            sell(to, 3, Items.MAP, 1);
         }
         default -> {
            buy(to, Items.ROTTEN_FLESH, 24, 1);
            buy(to, Items.BONE, 16, 1);
            buy(to, Items.GUNPOWDER, 8, 1);
            sell(to, 3, brew(Potions.HEALING));
            sell(to, 6, brew(Potions.STRONG_HEALING));
            sell(to, 6, brew(Potions.REGENERATION));
            sell(to, 6, brew(Potions.STRENGTH));
            sell(to, 9, Items.GOLDEN_APPLE, 1);
            sell(to, 5, Items.ENDER_PEARL, 1);
         }
      }
      return to;
   }
}
