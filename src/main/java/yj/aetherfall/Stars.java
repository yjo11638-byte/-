package yj.aetherfall;

/** The five constellations: thirty stars that go on giving after the last level. */
final class Stars {
   /** x and y inside a field of 100 by 62; from: star that has to shine first, -1 for the start of a constellation. */
   record Star(int sign, int x, int y, int from, boolean great, double[] gives, String name) {
   }

   static final String[] SIGNS = {"검", "방패", "바람", "달", "별"};
   static final int[] COLOR = {0xFF8A5C, 0x8FE0A0, 0x8CE8FF, 0xD0A0FF, 0xFFE08A};
   static final Star[] ALL = {
      star(0, 10, 40, -1, false, "칼끝", Gear.POWER, 2),
      star(0, 14, 30, 0, false, "칼날", Gear.POWER, 2),
      star(0, 18, 20, 1, false, "칼등", Gear.BOSS, 3),
      star(0, 11, 14, 2, false, "왼 날밑", Gear.CRITDMG, 5),
      star(0, 26, 19, 2, false, "오른 날밑", Gear.CRITDMG, 5),
      star(0, 21, 7, 2, true, "검왕성", Gear.POWER, 8, Gear.BOSS, 5),

      star(1, 38, 56, -1, false, "방패끝", Gear.HEALTH, 2),
      star(1, 30, 47, 6, false, "왼 테", Gear.GUARD, 1.5),
      star(1, 46, 47, 6, false, "오른 테", Gear.GUARD, 1.5),
      star(1, 31, 34, 7, false, "왼 어깨", Gear.HEALTH, 2),
      star(1, 45, 34, 8, false, "오른 어깨", Gear.HEALTH, 2),
      star(1, 38, 42, 7, true, "수호성", Gear.HEALTH, 6, Gear.GUARD, 5),

      star(2, 38, 24, -1, false, "실바람", Gear.SPEED, 2),
      star(2, 45, 17, 12, false, "산들바람", Gear.HASTE, 2),
      star(2, 53, 14, 13, false, "높새바람", Gear.SPEED, 3),
      star(2, 60, 18, 14, false, "소용돌이", Gear.HASTE, 3),
      star(2, 58, 27, 15, false, "질풍", Gear.HASTE, 3),
      star(2, 50, 26, 16, true, "폭풍성", Gear.HASTE, 10, Gear.SPEED, 4),

      star(3, 60, 57, -1, false, "초승", Gear.MANA, 2),
      star(3, 53, 50, 18, false, "상현", Gear.LEECH, 0.5),
      star(3, 52, 40, 19, false, "보름", Gear.MANA, 3),
      star(3, 58, 34, 20, false, "하현", Gear.LEECH, 0.8),
      star(3, 66, 33, 21, false, "그믐", Gear.MANA, 3),
      star(3, 62, 45, 19, true, "월식성", Gear.LEECH, 2.5, Gear.MANA, 4),

      star(4, 73, 52, -1, false, "첫 별", Gear.CRIT, 1.5),
      star(4, 80, 43, 24, false, "길잡이별", Gear.FIND, 8),
      star(4, 88, 49, 25, false, "쌍둥이별", Gear.CRIT, 2),
      star(4, 79, 31, 25, false, "붉은 별", Gear.CRIT, 2),
      star(4, 90, 30, 27, false, "푸른 별", Gear.FIND, 12),
      star(4, 84, 17, 27, true, "천극성", Gear.CRIT, 6, Gear.CRITDMG, 15),
   };

   private Stars() {
   }

   private static Star star(int sign, int x, int y, int from, boolean great, String name, double... gives) {
      return new Star(sign, x, y, from, great, gives, name);
   }

   static int cost(int star) {
      return ALL[star].great ? 3 : 1;
   }

   static boolean lit(int bits, int star) {
      return (bits >> star & 1) == 1;
   }

   static boolean open(int bits, int star) {
      return !lit(bits, star) && (ALL[star].from < 0 || lit(bits, ALL[star].from));
   }

   static int spent(int bits) {
      int sum = 0;
      for (int i = 0; i < ALL.length; i++) {
         sum += lit(bits, i) ? cost(i) : 0;
      }
      return sum;
   }

   static void add(double[] stat, int bits) {
      for (int i = 0; i < ALL.length; i++) {
         if (lit(bits, i)) {
            Gear.add(stat, ALL[i].gives);
         }
      }
   }

   /** Star light needed for the next point. */
   static int need(int points) {
      return 40 + 10 * points;
   }

   static String text(int star) {
      StringBuilder out = new StringBuilder();
      double[] gives = ALL[star].gives;
      for (int i = 0; i + 1 < gives.length; i += 2) {
         out.append(i > 0 ? ",  " : "").append(Gear.STAT[(int)gives[i]]).append(' ').append(Gear.amount((int)gives[i], gives[i + 1]));
      }
      return out.toString();
   }
}
