package yj.aetherfall;

import net.minecraft.server.level.ServerPlayer;

/**
 * The six abilities, what a point in each is worth, and the sheet they add up to together with gear and stars.
 * Nothing here asks for a class: a class only decides which of the numbers it leans on.
 */
public final class Stats {
   /** Highest level, and the most points one ability can hold. */
   static final int SUMMIT = 50, MOST = 60;
   static final int STR = 0, DEX = 1, INT = 2, VIT = 3, LUK = 4, WIS = 5;
   static final String[] KEYS = {"str", "dex", "int", "vit", "luk", "wis"};
   static final String[] NAMES = {"힘", "민첩", "지능", "체력", "행운", "지혜"};
   static final String[] GIVES = {"근접 공격력 · 무력화", "원거리 공격력 · 속도 · 치명타 피해", "마법 공격력 · 최대 MP", "최대 체력 · 받는 피해 감소", "치명타 확률 · 장비 발견", "MP 회복 · 치유량 · 재사용 가속"};

   static final int HEALTH = 0, MANA = 1, MELEE = 2, RANGED = 3, MAGIC = 4, GUARD = 5, CRIT = 6, CRITDMG = 7, HASTE = 8, SPEED = 9, REGEN = 10, HEAL = 11, POISE = 12, FIND = 13, LINES = 14;
   static final String[] LINE = {"최대 체력", "최대 MP", "근접 공격력", "원거리 공격력", "마법 공격력", "받는 피해 감소", "치명타 확률", "치명타 피해", "재사용 가속", "이동 속도", "MP 회복", "치유량", "무력화", "장비 발견"};
   private static final double[] CAP = {400, 900, 400, 400, 400, 60, 75, 300, 50, 45, 90, 300, 200, 150};

   private Stats() {
   }

   /** Points count in full up to 20, half up to 40 and a quarter beyond: nobody can be everything. */
   static double worth(int points) {
      int p = Math.max(0, Math.min(MOST, points));
      return p <= 20 ? p : p <= 40 ? 20 + (p - 20) * 0.5 : 30 + (p - 40) * 0.25;
   }

   /** What a level adds to a blow; the first dozen levels carry most of it. */
   static double rank(int level) {
      return Math.min(12, Math.max(0, level - 1)) + Math.max(0, level - 13) * 0.25;
   }

   /** Everything at once. six: the abilities, gear: Gear.STATS numbers from armour, sets and stars. */
   static double[] sheet(int[] six, double[] gear, int level) {
      double[] w = new double[6], out = new double[LINES];
      for (int i = 0; i < 6; i++) {
         w[i] = worth(six[i]);
      }
      out[HEALTH] = 20 + 2 * w[VIT] + Math.floor(Math.max(0, level - 1) * 0.4) + gear[Gear.HEALTH];
      out[MANA] = 100 + 4 * w[INT] + 4 * w[WIS] + Math.max(0, level - 1);
      out[MELEE] = 1.5 * w[STR] + gear[Gear.POWER];
      out[RANGED] = 1.5 * w[DEX] + gear[Gear.POWER];
      out[MAGIC] = 1.5 * w[INT] + 0.5 * w[WIS] + gear[Gear.POWER];
      out[GUARD] = 0.6 * w[VIT] + gear[Gear.GUARD];
      out[CRIT] = 1.5 * w[LUK] + gear[Gear.CRIT];
      out[CRITDMG] = 50 + 0.8 * w[DEX] + gear[Gear.CRITDMG];
      out[HASTE] = 0.7 * w[WIS] + gear[Gear.HASTE];
      out[SPEED] = 0.3 * w[DEX] + gear[Gear.SPEED];
      out[REGEN] = 6 + w[WIS];
      out[HEAL] = 1.5 * w[WIS];
      out[POISE] = 1.5 * w[STR];
      out[FIND] = w[LUK] + gear[Gear.FIND];
      for (int i = 0; i < LINES; i++) {
         out[i] = Math.min(CAP[i], out[i]);
      }
      return out;
   }

   static boolean plain(int line) {
      return line == HEALTH || line == MANA || line == REGEN;
   }

   static String show(int line, double value) {
      long tenths = Math.round(value * 10);
      String number = tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10;
      return plain(line) ? number : "+" + number + "%";
   }

   // ---- on the server ---------------------------------------------------------------------------------------------

   static int[] six(ServerPlayer player) {
      int[] out = new int[6];
      for (int i = 0; i < 6; i++) {
         out[i] = Combat.score(player, KEYS[i]);
      }
      return out;
   }

   /** The finished sheet of a player, for anything that wants to scale with it. */
   public static double[] of(ServerPlayer player) {
      return Gear.sum(player).sheet;
   }

   /** How much stronger a blow of this kind is. Skills of the old classes already carry their ability in the blow itself. */
   static double force(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
      Gear.Sum sum = Gear.sum(player);
      if (source.is(Combat.TYPE)) {
         return sum.stat[Gear.POWER];
      }
      boolean magic = source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) || source.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC) || source.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM);
      return sum.sheet[magic ? MAGIC : source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) ? RANGED : MELEE];
   }

   static void spend(ServerPlayer player, int which, int count) {
      if (which < 0 || which >= 6) {
         return;
      }
      int have = Combat.score(player, KEYS[which]), n = Math.min(Math.min(Math.max(0, Math.min(10, count)), Combat.score(player, "pt")), MOST - have);
      if (n > 0) {
         Combat.score(player, "pt", Combat.score(player, "pt") - n);
         Combat.score(player, KEYS[which], have + n);
         player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 0.9F + have * 0.012F);
         changed(player);
      }
   }

   static void reset(ServerPlayer player) {
      int back = 0;
      for (String key : KEYS) {
         back += Combat.score(player, key);
         Combat.score(player, key, 0);
      }
      Combat.score(player, "pt", Combat.score(player, "pt") + back);
      changed(player);
   }

   private static void changed(ServerPlayer player) {
      Gear.forget(player.getUUID());
      apply(player);
      Saga.touch(player);
   }

   /** Keeps the numbers the data pack works with in step with the sheet. */
   static void apply(ServerPlayer player) {
      if (Combat.score(player, "lv") < 1) {
         return;
      }
      double[] sheet = of(player);
      int most = (int)Math.round(sheet[MANA]);
      if (Combat.score(player, "max") != most) {
         Combat.score(player, "max", most);
      }
      if (Combat.score(player, "mp") > most) {
         Combat.score(player, "mp", most);
      }
      int back = (int)Math.round(sheet[REGEN]);
      if (Combat.score(player, "reg") != back) {
         Combat.score(player, "reg", back);
      }
   }
}
