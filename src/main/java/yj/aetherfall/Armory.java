package yj.aetherfall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

final class Armory {
   static final String[] NAMES = {"", "blade", "mage", "ranger", "shade", "paladin", "reaper", "berserk", "storm", "oracle", "frost"};
   static final List<Relic> WEAPONS = new ArrayList<>();
   static Tome BOOK;
   static Tome GUIDE;
   static final Map<UUID, int[]> previous = new HashMap<>();

   private static <T extends Item> T register(String name, Rarity rarity, Function<Item.Properties, T> make) {
      ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Aetherfall.at(name));
      return Registry.register(BuiltInRegistries.ITEM, key, make.apply(new Item.Properties().setId(key).stacksTo(1).rarity(rarity).fireResistant()));
   }

   static void install() {
      BOOK = register("codex", Rarity.UNCOMMON, properties -> new Tome(properties, false));
      GUIDE = register("guide", Rarity.EPIC, properties -> new Tome(properties, true));
      for (int job = 1; job <= 10; job++) {
         for (int rank = 1; rank <= 3; rank++) {
            int j = job;
            int r = rank;
            WEAPONS.add(register(Paths.key(j, r), r == 3 ? Rarity.EPIC : r == 2 ? Rarity.RARE : Rarity.UNCOMMON, properties -> new Relic(properties, j, r)));
         }
      }
      CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("combat"))).register(output -> {
         output.accept(BOOK);
         WEAPONS.forEach(output::accept);
      });
   }

   static Relic weapon(int var0, int var1) {
      return WEAPONS.get((var0 - 1) * 3 + var1 - 1);
   }

   static int rank(ServerPlayer var0, int var1) {
      return var1 == 0 ? 0 : Paths.stage(Combat.score(var0, "rank" + var1));
   }

   static int tier(ItemStack stack) {
      return stack != null && stack.getItem() instanceof Relic relic ? relic.rank : 1;
   }

   static boolean holding(ServerPlayer var0) {
      return var0.getMainHandItem().getItem() instanceof Tome || var0.getOffhandItem().getItem() instanceof Tome;
   }

   static void book(ServerPlayer var0, int var1, boolean var2) {
      Inventory var3 = var0.getInventory();
      boolean var4 = false;

      for (int var5 = 0; var5 < var3.getContainerSize(); var5++) {
         ItemStack var6 = var3.getItem(var5);
         if (var6.getItem() instanceof Tome) {
            var4 = true;
            Item var7 = var1 == 0 ? BOOK : GUIDE;
            if (!var6.is(var7) || Aetherfall.data(var6).getIntOr("afBook", -1) != var1) {
               var3.setItem(var5, tome(var1));
               var3.setChanged();
            }
         }
      }

      if (!var4 && var2) {
         if (var3.getFreeSlot() < 0) {
            if (var0.tickCount % 100 == 0) {
               var0.sendOverlayMessage(Component.literal("직업책을 받으려면 가방 한 칸을 비워 주세요."));
            }

            return;
         }

         var3.add(tome(var1));
         var4 = true;
      }

      if (var4 && var2) {
         Combat.score(var0, "book", 1);
      }
   }

   static ItemStack tome(int var0) {
      ItemStack var1 = new ItemStack(var0 == 0 ? BOOK : GUIDE);
      CustomData.update(DataComponents.CUSTOM_DATA, var1, tag -> tag.putInt("afBook", var0));
      if (var0 > 0) {
         var1.set(DataComponents.CUSTOM_NAME, Component.literal(Paths.job(var0, 1) + "의 전직 가이드").withStyle(ChatFormatting.GOLD));
      }

      return var1;
   }

   static boolean grantWeapon(ServerPlayer var0, int var1, int var2) {
      Inventory var3 = var0.getInventory();
      Relic var4 = weapon(var1, var2);

      for (int var5 = 0; var5 < var3.getContainerSize(); var5++) {
         if (var3.getItem(var5).is(var4)) {
            return true;
         }
      }

      return var3.getFreeSlot() < 0 ? false : var3.add(new ItemStack(var4));
   }

   static void handle(ServerPlayer var0, int var1) {
      if (var0.isAlive() && !var0.isSpectator() && holding(var0) && Combat.score(var0, "lv") >= 1) {
         int var2 = Combat.score(var0, "job");
         if (var1 >= 1 && var1 <= 10 && var1 != var2) {
            Combat.clear(var0.getUUID());
            Combat.score(var0, "job", var1);
            var2 = var1;
            Combat.score(var0, "equip", 1);
         } else if (var1 == 11 && var2 > 0) {
            int var3 = rank(var0, var2);
            if (!Paths.eligible(var3, Combat.score(var0, "lv"))) {
               return;
            }

            Combat.score(var0, "rank" + var2, var3 + 1);
            Combat.score(var0, "equip", 1);
            var0.sendSystemMessage(Component.literal(Paths.job(var2, var3 + 1) + " 전직 완료!").withStyle(ChatFormatting.GOLD));
         } else if (var1 == 12 && var2 > 0) {
            Combat.score(var0, "equip", 1);
         } else if (var1 != 0) {
            return;
         }

         book(var0, var2, false);
         sync(var0, true);
      }
   }

   static void sync(ServerPlayer var0, boolean var1) {
      Combat.score(var0, "job");
      int[] var2 = new int[23];
      int var3 = 0;

      for (String var4 : Panel.KEYS) {
         var2[var3++] = Combat.score(var0, var4);
      }

      for (int var8 = 1; var8 <= 10; var8++) {
         var2[12 + var8] = rank(var0, var8);
      }

      if (var1 || !Arrays.equals(var2, previous.get(var0.getUUID())) || var0.tickCount % 60 == 0) {
         previous.put(var0.getUUID(), var2);
         Panel.send(var0, new Panel(var2, var1));
      }
   }

   static void update(ServerPlayer var0) {
      if (var0.isAlive() && !var0.isSpectator() && Combat.score(var0, "lv") >= 1) {
         int var1 = Combat.score(var0, "job");
         boolean var2 = Combat.score(var0, "book") == 0;
         boolean var3 = Combat.score(var0, "equip") != 0;
         if (var2 || var3 || var0.tickCount % 20 == 0) {
            book(var0, var1, var2);
         }

         if (var3 && var1 > 0) {
            if (grantWeapon(var0, var1, rank(var0, var1))) {
               Combat.score(var0, "equip", 0);
            } else if (var0.tickCount % 100 == 0) {
               var0.sendOverlayMessage(Component.literal("전용 무기 지급 대기 중  ·  가방 한 칸을 비워 주세요."));
            }
         }

         if (var0.tickCount % 2 == 0) {
            sync(var0, false);
         }
      }
   }

   static final class Relic extends Item {
      final int number;
      final int rank;

      Relic(Properties properties, int number, int rank) {
         super(properties);
         this.number = number;
         this.rank = rank;
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         if (this.number==2) {
            lines.accept(Component.literal(this.rank+"차  ·  "+Paths.job(2,this.rank)+"  /  재귀영창  ·  주문력 "+Grimoire.rank(this.rank)).withStyle(ChatFormatting.GOLD));
            lines.accept(Component.translatable("key.aetherfall.mode").append("  ·  1–6 / 7").withStyle(ChatFormatting.AQUA));
            for(int k=1;k<4;k++) lines.accept(Component.literal(Paths.INFO[2][k]).withStyle(ChatFormatting.GRAY));
            return;
         }
         lines.accept(Component.literal(this.rank + "차  ·  " + Paths.job(this.number, this.rank) + "  /  기본 피해 " + (Combat.BASE[this.number] + Paths.BONUS[this.rank]))
            .withStyle(ChatFormatting.GOLD));
         for (int line = 1; line < 4; line++) {
            lines.accept(Component.translatable("relic.aetherfall." + NAMES[this.number] + "." + line).withStyle(ChatFormatting.GRAY));
         }
      }
   }

   static final class Tome extends Item {
      final boolean bound;

      Tome(Properties properties, boolean bound) {
         super(properties);
         this.bound = bound;
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         lines.accept(Component.literal(this.bound ? "우클릭  ·  스킬과 전직 조건 확인" : "우클릭  ·  10개 직업 살펴보기").withStyle(ChatFormatting.GOLD));
      }
   }
}
