package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;

/** Armour with grades, rolled options, enhancement and set powers, and what all of that does in a fight. */
public final class Gear {
   static final int POWER = 0, CRIT = 1, CRITDMG = 2, BOSS = 3, HEALTH = 4, GUARD = 5, LEECH = 6, MANA = 7, SPEED = 8, FIND = 9, HASTE = 10, STATS = 11;
   static final String[] STAT = {"공격력", "치명타 확률", "치명타 피해", "보스 피해", "최대 체력", "받는 피해 감소", "흡혈", "처치 시 MP", "이동 속도", "장비 발견", "재사용 가속"};
   private static final double[] LOW = {2, 1, 5, 3, 1, 1, 0.5, 2, 2, 4, 2};
   private static final double[] HIGH = {6, 4, 14, 9, 4, 3.5, 2, 6, 5, 12, 6};
   static final double[] CAP = {999, 60, 999, 999, 60, 50, 12, 60, 40, 200, 40};
   static final String[] GRADES = {"일반", "고급", "희귀", "영웅", "전설"};
   static final int[] GRADE_COLOR = {0xD6D6D6, 0x6FE27A, 0x5AA8FF, 0xC77BFF, 0xFFB43C};
   static final String[] PARTS = {"helm", "chest", "legs", "feet"};
   static final String[] PART = {"머리", "몸통", "다리", "발"};
   static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   static final int MOST = 10;
   /** Essence a piece of each grade is worth, and what lifting it to the next grade costs. */
   static final int[] SCRAP = {1, 3, 7, 16, 40};
   static final int[] LIFT = {12, 24, 50, 110};
   static final int[] LIFT_SHARDS = {2, 5, 10, 20};
   static final int[] LUCK = {100, 100, 100, 100, 100, 80, 70, 60, 50, 40};

   /** two and four: stat, amount pairs of the set powers; the texts name what the numbers cannot. */
   record Kind(String key, String name, String place, int level, int color, int[] armor, int tough, double[] two, double[] four, String twice, String full, String story) {
   }

   static final Kind[] KINDS = {
      new Kind("wanderer", "떠돌이 모험가", "정예 몬스터 · 타락한 파수꾼", 1, 0x7FD08A, new int[] {2, 5, 4, 1}, 0,
         new double[] {SPEED, 6, FIND, 10}, new double[] {POWER, 5}, "이동 속도 +6%, 장비 발견 +10%", "공격력 +5%, 적을 처치하면 4초 동안 빨라지고 체력 2 회복",
         "이름 없는 여행자들이 대대로 물려 온 옷. 길은 언제나 걷는 자의 편이다."),
      new Kind("ironoath", "강철 맹세", "발가르 · 알드릭 · 브론 · 이그니스", 4, 0xFF7A4A, new int[] {3, 8, 6, 3}, 2,
         new double[] {HEALTH, 6}, new double[] {GUARD, 10}, "최대 체력 +6", "받는 피해 -10%, 체력이 30% 아래로 떨어지면 보호막 (60초마다)",
         "왕을 지키지 못한 기사들의 맹세가 쇳물에 녹아 있다."),
      new Kind("starweave", "별빛 직조", "세라핀 · 세트라 · 이스카리아 · 말라카이", 5, 0x73B8FF, new int[] {2, 6, 5, 2}, 0,
         new double[] {HASTE, 8, MANA, 3}, new double[] {POWER, 10}, "재사용 가속 +8%, 처치 시 MP +3", "공격력 +10%, 치명타가 터지면 주변 적에게 별빛이 튀어 35% 피해",
         "밤하늘을 실로 자아 만든 옷. 어둠 속에서도 길을 잃지 않는다."),
      new Kind("riftstalker", "균열 추적자", "모르가스 · 네리아 · 카안 · 하쿠렌", 7, 0xC06BFF, new int[] {2, 6, 5, 2}, 1,
         new double[] {CRIT, 8}, new double[] {CRITDMG, 30}, "치명타 확률 +8%", "치명타 피해 +30%, 적을 처치하면 기술 재사용 대기 1초 감소",
         "균열 저편을 사냥하던 자들은 돌아오지 않았다. 옷만이 돌아왔다."),
      new Kind("skybreaker", "추락한 하늘", "추락한 하늘의 보스들", 10, 0xFFD27A, new int[] {3, 8, 6, 3}, 3,
         new double[] {POWER, 8, BOSS, 10}, new double[] {POWER, 10, HEALTH, 4}, "공격력 +8%, 보스 피해 +10%", "공격력 +10%, 최대 체력 +4, 죽을 피해를 한 번 버티고 체력 절반 회복 (5분마다)",
         "무너지던 하늘을 홀로 떠받친 자의 갑주. 날개는 아직 빛을 기억한다."),
   };
   /** Which set each boss hands over. */
   static final int[] FROM = {0, 1, 2, 3, 3, 1, 2, 2, 3, 2, 1, 3, 1, 4, 4, 4, 4, 4, 4};

   static final List<Piece> PIECES = new ArrayList<>();
   static Item ESSENCE;
   /** Number of worn pieces of a set, for the tooltip; the client fills this in. */
   static IntUnaryOperator worn = set -> 0;

   private static final Map<UUID, Sum> sums = new HashMap<>();
   private static final ThreadLocal<Boolean> echo = ThreadLocal.withInitial(() -> false);

   private Gear() {
   }

   static void install() {
      ESSENCE = Armory.register("essence", net.minecraft.world.item.Rarity.RARE, properties -> new Essence(properties.stacksTo(99)));
      for (int set = 0; set < KINDS.length; set++) {
         for (int part = 0; part < 4; part++) {
            int s = set, p = part;
            PIECES.add(Armory.register(KINDS[set].key + "_" + PARTS[part], net.minecraft.world.item.Rarity.COMMON, properties -> {
               Equippable wear = Equippable.builder(SLOTS[p]).setEquipSound(switch (s) {
                  case 0 -> SoundEvents.ARMOR_EQUIP_LEATHER;
                  case 1 -> SoundEvents.ARMOR_EQUIP_IRON;
                  case 4 -> SoundEvents.ARMOR_EQUIP_NETHERITE;
                  default -> SoundEvents.ARMOR_EQUIP_ELYTRA;
               }).setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, Aetherfall.at(KINDS[s].key))).setDamageOnHurt(false).build();
               return new Piece(properties.enchantable(15).component(DataComponents.EQUIPPABLE, wear).attributes(shield(s, p)), s, p);
            }));
         }
      }
   }

   private static ItemAttributeModifiers shield(int set, int part) {
      ItemAttributeModifiers.Builder out = ItemAttributeModifiers.builder();
      EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(SLOTS[part]);
      ItemAttributeModifiers.Display quiet = ItemAttributeModifiers.Display.hidden();
      Kind kind = KINDS[set];
      out.add(Attributes.ARMOR, new AttributeModifier(Aetherfall.at("gear_armor_" + PARTS[part]), kind.armor[part], AttributeModifier.Operation.ADD_VALUE), slot, quiet);
      if (kind.tough > 0) {
         out.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(Aetherfall.at("gear_tough_" + PARTS[part]), kind.tough, AttributeModifier.Operation.ADD_VALUE), slot, quiet);
      }
      return out.build();
   }

   static Piece piece(int set, int part) {
      return PIECES.get(set * 4 + part);
   }

   // ---- one piece -------------------------------------------------------------------------------------------------

   private static CompoundTag tag(ItemStack stack) {
      return Aetherfall.data(stack).getCompoundOrEmpty("afGear");
   }

   static int grade(ItemStack stack) {
      return Math.max(0, Math.min(4, tag(stack).getIntOr("g", 0)));
   }

   static int plus(ItemStack stack) {
      return Math.max(0, Math.min(MOST, tag(stack).getIntOr("p", 0)));
   }

   /** Options as pairs: stat, roll from 0 to 100. */
   static int[] options(ItemStack stack) {
      return tag(stack).getIntArray("s").orElse(new int[0]);
   }

   private static void write(ItemStack stack, int grade, int plus, int[] options) {
      CompoundTag tag = new CompoundTag();
      tag.putInt("g", grade);
      tag.putInt("p", plus);
      tag.putIntArray("s", options);
      CustomData.update(DataComponents.CUSTOM_DATA, stack, all -> all.put("afGear", tag));
   }

   static double value(int stat, int roll, int plus) {
      return (LOW[stat] + (HIGH[stat] - LOW[stat]) * roll / 100.0) * (1 + 0.06 * plus);
   }

   static double health(int grade, int plus) {
      return grade * 0.5 + plus * 0.4;
   }

   static String amount(int stat, double value) {
      String number = String.format(Locale.ROOT, "%.1f", value).replace(".0", "");
      return "+" + number + (stat == HEALTH || stat == MANA ? "" : "%");
   }

   private static int[] roll(RandomSource random, int count, int floor) {
      List<Integer> open = new ArrayList<>();
      for (int stat = 0; stat < STATS; stat++) {
         open.add(stat);
      }
      int[] out = new int[count * 2];
      for (int i = 0; i < count; i++) {
         out[i * 2] = open.remove(random.nextInt(open.size()));
         out[i * 2 + 1] = floor + random.nextInt(101 - floor);
      }
      return out;
   }

   static ItemStack make(RandomSource random, int set, int part, int grade) {
      ItemStack stack = new ItemStack(piece(set, part));
      write(stack, grade, 0, roll(random, grade, grade * 8));
      return stack;
   }

   /** find: percent from gear and stars; least: worst grade this source may give. */
   static int grade(RandomSource random, double find, int least) {
      double luck = 1 + find / 100, r = random.nextDouble() * 100;
      int grade = r < 2 * luck ? 4 : r < 11 * luck ? 3 : r < 36 * luck ? 2 : r < 72 * luck ? 1 : 0;
      return Math.max(least, grade);
   }

   /** Lays a piece at a place that only this player can pick up. */
   static void drop(ServerPlayer player, Vec3 at, ItemStack stack) {
      ServerLevel level = player.level();
      RandomSource random = level.getRandom();
      ItemEntity item = new ItemEntity(level, at.x, at.y + 0.6, at.z, stack, (random.nextDouble() - 0.5) * 0.24, 0.32, (random.nextDouble() - 0.5) * 0.24);
      item.setTarget(player.getUUID());
      item.setUnlimitedLifetime();
      item.setDefaultPickUpDelay();
      level.addFreshEntity(item);
      if (stack.getItem() instanceof Piece piece && grade(stack) >= 3) {
         player.sendSystemMessage(Component.literal("✦  " + GRADES[grade(stack)] + " 장비  ").withColor(GRADE_COLOR[grade(stack)]).append(stack.getHoverName()));
         player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE),
            net.minecraft.sounds.SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 0.7F, grade(stack) == 4 ? 1.0F : 1.3F, random.nextLong()));
      }
   }

   static ItemStack essence(int count) {
      return new ItemStack(ESSENCE, count);
   }

   static final Predicate<ItemStack> SHARD = stack -> stack.is(Items.AMETHYST_SHARD) && Aetherfall.data(stack).getBooleanOr("afShard", false);
   static final Predicate<ItemStack> DUST = stack -> stack.is(ESSENCE);

   static int count(ServerPlayer player, Predicate<ItemStack> what) {
      int n = 0;
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.isEmpty() && what.test(stack)) {
            n += stack.getCount();
         }
      }
      return n;
   }

   private static boolean pay(ServerPlayer player, int essence, int shards) {
      if (player.hasInfiniteMaterials()) {
         return true;
      }
      if (count(player, DUST) < essence || count(player, SHARD) < shards) {
         player.sendOverlayMessage(Component.literal("재료가 부족해요").withColor(0xFF8A7A));
         return false;
      }
      take(player, DUST, essence);
      take(player, SHARD, shards);
      return true;
   }

   private static void take(ServerPlayer player, Predicate<ItemStack> what, int count) {
      for (int i = 0; i < player.getInventory().getContainerSize() && count > 0; i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.isEmpty() && what.test(stack)) {
            int n = Math.min(count, stack.getCount());
            stack.shrink(n);
            count -= n;
         }
      }
      player.getInventory().setChanged();
   }

   /** Essence and shards the next step costs. what: 0 enhance, 1 lift the grade, 2 roll the options again. */
   static int[] price(ItemStack stack, int what) {
      int grade = grade(stack), plus = plus(stack);
      return switch (what) {
         case 0 -> new int[] {(plus + 1) * (grade + 2) / 2 + 1, plus < 4 ? 0 : plus - 3};
         case 1 -> grade >= 4 ? new int[] {0, 0} : new int[] {LIFT[grade], LIFT_SHARDS[grade]};
         default -> new int[] {4 + grade * 4, 0};
      };
   }

   /** Work at the forge on whatever lies in this slot. what: 0 enhance, 1 lift, 2 roll again, 3 salvage. */
   static void forge(ServerPlayer player, int slot, int what) {
      if (slot < 0 || slot >= player.getInventory().getContainerSize() || !player.isAlive() || player.isSpectator()) {
         return;
      }
      ItemStack stack = player.getInventory().getItem(slot);
      if (!(stack.getItem() instanceof Piece)) {
         return;
      }
      int grade = grade(stack), plus = plus(stack);
      int[] options = options(stack);
      RandomSource random = player.getRandom();
      ServerLevel level = player.level();
      if (what == 3) {
         int gain = SCRAP[grade] + plus;
         player.getInventory().setItem(slot, ItemStack.EMPTY);
         give(player, essence(gain));
         player.sendOverlayMessage(Component.literal("분해  ·  별의 정수 +" + gain).withColor(0xBFE9FF));
         level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.1F);
      } else {
         if (what == 0 && plus >= MOST || what == 1 && grade >= 4 || what == 2 && grade == 0) {
            return;
         }
         int[] price = price(stack, what);
         if (!pay(player, price[0], price[1])) {
            return;
         }
         if (what == 0) {
            if (random.nextInt(100) < LUCK[plus]) {
               write(stack, grade, plus + 1, options);
               player.sendOverlayMessage(Component.literal("강화 성공  +" + (plus + 1)).withColor(0xFFE08A));
               level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1 + plus * 0.05F);
               Saga.did(player, Saga.FORGE, 1);
            } else {
               player.sendOverlayMessage(Component.literal("강화 실패  ·  장비는 그대로예요").withColor(0xFF8A7A));
               level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 0.7F);
            }
         } else if (what == 1) {
            // keeps what it has and learns one more option
            int[] more = new int[options.length + 2];
            System.arraycopy(options, 0, more, 0, options.length);
            for (int tries = 0; tries < 40; tries++) {
               int[] next = roll(random, 1, 30);
               boolean known = false;
               for (int i = 0; i < options.length; i += 2) {
                  known |= options[i] == next[0];
               }
               if (!known) {
                  more[options.length] = next[0];
                  more[options.length + 1] = next[1];
                  break;
               }
            }
            write(stack, grade + 1, plus, more);
            player.sendOverlayMessage(Component.literal(GRADES[grade + 1] + " 등급으로 승급").withColor(GRADE_COLOR[grade + 1]));
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F);
         } else {
            write(stack, grade, plus, roll(random, Math.max(1, options.length / 2), grade * 8));
            level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.1F);
         }
         player.getInventory().setItem(slot, stack);
      }
      player.getInventory().setChanged();
      sums.remove(player.getUUID());
      Saga.touch(player);
   }

   static void give(ServerPlayer player, ItemStack stack) {
      if (!player.getInventory().add(stack) && !stack.isEmpty()) {
         drop(player, player.position(), stack);
      }
   }

   // ---- everything worn together ----------------------------------------------------------------------------------

   static final class Sum {
      final double[] stat = new double[STATS];
      final int[] sets = new int[KINDS.length];
      /** Abilities, gear and stars together, in the order of Stats. */
      double[] sheet = new double[Stats.LINES];
      int when;
   }

   static Sum sum(ServerPlayer player) {
      Sum sum = sums.get(player.getUUID());
      if (sum == null || Math.abs(player.tickCount - sum.when) > 10) {
         sum = new Sum();
         sum.when = player.tickCount;
         for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof Piece piece && SLOTS[piece.part] == slot) {
               sum.sets[piece.set]++;
               int plus = plus(stack);
               int[] options = options(stack);
               for (int i = 0; i + 1 < options.length; i += 2) {
                  if (options[i] >= 0 && options[i] < STATS) {
                     sum.stat[options[i]] += value(options[i], Math.max(0, Math.min(100, options[i + 1])), plus);
                  }
               }
               sum.stat[HEALTH] += health(grade(stack), plus);
            }
         }
         for (int set = 0; set < KINDS.length; set++) {
            if (sum.sets[set] >= 2) {
               add(sum.stat, KINDS[set].two);
            }
            if (sum.sets[set] >= 4) {
               add(sum.stat, KINDS[set].full.isEmpty() ? new double[0] : KINDS[set].four);
            }
         }
         Stars.add(sum.stat, Saga.stars(player));
         Tales.add(player, sum.stat);
         for (int i = 0; i < STATS; i++) {
            sum.stat[i] = Math.min(CAP[i], sum.stat[i]);
         }
         sum.sheet = Stats.sheet(Stats.six(player), sum.stat, Combat.score(player, "lv"));
         sums.put(player.getUUID(), sum);
      }
      return sum;
   }

   static void add(double[] to, double[] pairs) {
      for (int i = 0; i + 1 < pairs.length; i += 2) {
         to[(int)pairs[i]] += pairs[i + 1];
      }
   }

   static boolean full(ServerPlayer player, int set) {
      return sum(player).sets[set] >= 4;
   }

   static void forget(UUID player) {
      sums.remove(player);
   }

   static void tick(ServerPlayer player) {
      if (!player.isAlive()) {
         return;
      }
      Sum sum = sum(player);
      if (player.tickCount % 10 == 0) {
         set(player, Attributes.MAX_HEALTH, "gear_health", sum.sheet[Stats.HEALTH] - 20, AttributeModifier.Operation.ADD_VALUE);
         set(player, Attributes.MOVEMENT_SPEED, "gear_speed", sum.sheet[Stats.SPEED] / 100, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
         Stats.apply(player);
         if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
         }
      }
      // skills come back sooner: now and then a tick counts double
      double haste = sum.sheet[Stats.HASTE] / 100;
      if (haste > 0 && Math.floor(player.tickCount * haste) != Math.floor((player.tickCount - 1) * haste)) {
         sooner(player, 1);
      }
      if (sum.sets[1] >= 4 && player.getHealth() < player.getMaxHealth() * 0.3F && Saga.ready(player, "oath", 1200)) {
         player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 2, false, false, true));
         player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0, false, false, true));
         player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.7F);
         player.sendOverlayMessage(Component.literal("강철 맹세가 몸을 감쌉니다").withColor(KINDS[1].color));
      }
   }

   static void sooner(ServerPlayer player, int ticks) {
      for (String timer : new String[] {"cd", "alt", "ult"}) {
         int left = Combat.score(player, timer);
         if (left > 0) {
            Combat.score(player, timer, Math.max(0, left - ticks));
         }
      }
   }

   private static void set(ServerPlayer player, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation how) {
      AttributeInstance value = player.getAttribute(attribute);
      if (value == null) {
         return;
      }
      AttributeModifier now = value.getModifier(Aetherfall.at(name));
      if (amount == 0 ? now != null : now == null || Math.abs(now.amount() - amount) > 1.0E-6) {
         value.removeModifier(Aetherfall.at(name));
         if (amount != 0) {
            value.addTransientModifier(new AttributeModifier(Aetherfall.at(name), amount, how));
         }
      }
   }

   // ---- in a fight, called from yj.aetherfall.mix -----------------------------------------------------------------

   /** What a blow becomes on its way in. */
   public static float strike(LivingEntity target, DamageSource source, float amount) {
      if (target.level().isClientSide() || amount <= 0 || !Float.isFinite(amount) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         return amount;
      }
      int boss = Foes.number(target);
      if (source.getEntity() instanceof ServerPlayer player && player != target) {
         Sum sum = sum(player);
         amount *= (float)(1 + Stats.force(player, source) / 100) * Arts.soft(target);
         if (boss >= 0 && !echo.get()) {
            amount *= Flaws.strike(target, player, source);
         }
         if (boss >= 0 || target.entityTags().contains("afElite")) {
            amount *= (float)(1 + sum.stat[BOSS] / 100);
         }
         if (!echo.get() && source.is(Combat.TYPE)) {
            boolean crit = Boolean.TRUE.equals(Combat.currentCrit.get());
            double more = sum.sheet[Stats.CRITDMG] / 100;
            if (crit) {
               amount *= (float)(0.5 + more);
            } else if (player.getRandom().nextDouble() * 100 < sum.stat[CRIT]) {
               amount *= (float)(1 + more);
               crit = true;
               Combat.currentCrit.set(true);
            } else {
               Combat.currentCrit.set(false);
            }
            if (crit && sum.sets[2] >= 4) {
               spark(player, target, source, amount * 0.35F);
            }
         } else if (!echo.get() && player.getRandom().nextDouble() * 100 < sum.sheet[Stats.CRIT]) {
            amount *= (float)(1 + sum.sheet[Stats.CRITDMG] / 100);
            player.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.1F);
            Vec3 spot = boss >= 0 ? Body.struck(target, source) : target.position().add(0, target.getBbHeight() * 0.6, 0);
            player.level().sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, spot.x, spot.y, spot.z, 10, 0.3, 0.4, 0.3, 0.2);
         }
         amount = Tales.give(player, target, amount);
      }
      if (boss >= 0) {
         // a harder world and a larger party both make a boss tougher, without moving the point where it rages
         amount /= Saga.toughness(target);
      } else if (target.entityTags().contains("afElite") || target.entityTags().contains("afDun")) {
         amount /= 1 + 0.4F * (Saga.tier(target.level()) - 1);
      }
      if (target instanceof ServerPlayer player) {
         if (source.is(Foes.SKILL) || source.getEntity() != null && hard(source.getEntity())) {
            amount *= 1 + 0.25F * (Saga.tier(target.level()) - 1);
         }
         amount = Tales.take(player, source, amount * (float)(1 - sum(player).sheet[Stats.GUARD] / 100));
      }
      return amount;
   }

   private static boolean boss(LivingEntity target) {
      return target.entityTags().contains("afBoss");
   }

   private static boolean hard(net.minecraft.world.entity.Entity entity) {
      return entity.entityTags().contains("afBoss") || entity.entityTags().contains("afElite") || entity.entityTags().contains("afDun");
   }

   /** Starlight that jumps from a critical blow to everyone near. */
   private static void spark(ServerPlayer player, LivingEntity target, DamageSource source, float amount) {
      Boolean crit = Combat.currentCrit.get();
      echo.set(true);
      try {
         ServerLevel level = player.level();
         for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.2), e -> e != target && e != player && e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy)) {
            Combat.currentCrit.set(false);
            other.hurtServer(level, source, amount);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, other.getX(), other.getY() + other.getBbHeight() * 0.6, other.getZ(), 6, 0.2, 0.3, 0.2, 0.06);
         }
      } finally {
         echo.set(false);
         Combat.currentCrit.set(crit);
      }
   }

   /** After a blow has landed: part of it comes back as health. */
   static void landed(DamageSource source, LivingEntity target, float lost) {
      if (lost > 0 && source.getEntity() instanceof ServerPlayer player && player != target && player.isAlive()) {
         if (boss(target)) {
            Arts.struck(target, player, lost);
            if (!echo.get()) {
               Flaws.landed(target, player);
            }
         }
         Tales.landed(player, target);
         double leech = sum(player).stat[LEECH];
         if (leech > 0 && player.getHealth() < player.getMaxHealth()) {
            player.heal((float)Math.min(4, lost * (boss(target) ? Saga.toughness(target) : 1) * leech / 100));
         }
      }
   }

   /** The four pieces of the fallen sky refuse one death. */
   public static boolean refuse(LivingEntity entity, DamageSource source) {
      if (entity instanceof ServerPlayer player && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && full(player, 4) && Saga.ready(player, "sky", 6000)) {
         player.setHealth(player.getMaxHealth() * 0.5F);
         player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 3, false, false, true));
         player.level().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 90, 0.5, 0.9, 0.5, 0.25);
         player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.3F);
         player.sendSystemMessage(Component.literal("✦  추락한 하늘이 죽음을 거부했습니다").withColor(KINDS[4].color));
         return true;
      }
      return false;
   }

   /** Powers that answer a kill. */
   static void slain(ServerPlayer player) {
      Sum sum = sum(player);
      int mana = (int)Math.round(sum.stat[MANA]);
      if (mana > 0 && Combat.score(player, "max") > 0) {
         Combat.score(player, "mp", Math.min(Combat.score(player, "max"), Combat.score(player, "mp") + mana));
      }
      if (sum.sets[0] >= 4) {
         player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1, false, false, true));
         player.heal(2);
      }
      if (sum.sets[3] >= 4) {
         sooner(player, 20);
      }
   }

   // ---- items -----------------------------------------------------------------------------------------------------

   static final class Piece extends Item {
      final int set;
      final int part;

      Piece(Properties properties, int set, int part) {
         super(properties);
         this.set = set;
         this.part = part;
      }

      @Override
      public Component getName(ItemStack stack) {
         int plus = plus(stack);
         return Component.literal(plus > 0 ? "+" + plus + " " : "").append(super.getName(stack)).withColor(GRADE_COLOR[grade(stack)]);
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         Kind kind = KINDS[set];
         int grade = grade(stack), plus = plus(stack), have = worn.applyAsInt(set);
         lines.accept(Component.literal(GRADES[grade] + "  ·  " + PART[part] + "  ·  권장 레벨 " + kind.level).withColor(GRADE_COLOR[grade]));
         String base = "방어력 " + kind.armor[part] + (kind.tough > 0 ? "   방어 강도 " + kind.tough : "");
         double health = health(grade, plus);
         lines.accept(Component.literal(base + (health > 0 ? "   최대 체력 " + amount(HEALTH, health) : "")).withColor(0xC8D0DC));
         int[] options = options(stack);
         for (int i = 0; i + 1 < options.length; i += 2) {
            if (options[i] >= 0 && options[i] < STATS) {
               lines.accept(Component.literal("◆ " + STAT[options[i]] + " " + amount(options[i], value(options[i], options[i + 1], plus))).withColor(options[i + 1] >= 85 ? 0xFFD98A : 0x9CD4FF));
            }
         }
         lines.accept(Component.empty());
         lines.accept(Component.literal(kind.name + " 세트  " + Math.min(4, have) + "/4").withColor(kind.color));
         lines.accept(Component.literal("(2) " + kind.twice).withColor(have >= 2 ? 0x9BF0A8 : 0x7A7F8A));
         lines.accept(Component.literal("(4) " + kind.full).withColor(have >= 4 ? 0x9BF0A8 : 0x7A7F8A));
      }
   }

   static final class Essence extends Item {
      Essence(Properties properties) {
         super(properties);
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
         lines.accept(Component.literal("장비 강화 · 승급 · 옵션 재설정에 쓰는 재료").withColor(0xA8B4C8));
         lines.accept(Component.literal("모험 일지의 대장간에서 사용합니다").withColor(0x7A8496));
      }
   }
}
