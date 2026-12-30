package yj.aetherfall;

import java.util.*;

/**
 * Ten ways to the ultimate, each for another situation, and a round for ordinary days. The display shows the
 * chosen one, chant after chant. tools/audit/Fight.java looks for the ways and Hunt.java for the round, both by
 * playing whole fights with the rules of the game.
 */
final class Combo {
  /**
   * The first chants of a route make fifty points. The others take over where one of them breaks off.
   *
   * @param route for a mage who has hardly any points in the six stats
   * @param grown for one with a hundred points in each of them, who has three times the mana, waits half as long
   *     and gets an echo of every chant
   * @param round no way to the ultimate, but a few chants that are cast again and again
   */
  record Way(String name, String use, String route, String grown, boolean round) {
    Way(String name, String use, String route, String grown) { this(name, use, route, grown, false); }

    Grimoire.Plan[] plans(Grimoire g, double capacity) {
      return Arrays.stream((capacity < GROWN ? route : grown).split(" ")).map(c -> g.new Plan(c)).toArray(Grimoire.Plan[]::new);
    }
  }

  /** From this much mana on the second route of a way is the better one. */
  static final double GROWN = 200;

  static final Way[] WAYS = {
    new Way("균형", "딜 반, 안전 반",
        "4241 6611 4214 4211 414 2113 4611 2141 4414 2111 4641 2112 4114 4111 "
            + "1141 565 3454 3632 4614 411 6111 2414 2411 464",
        "2134 2611 2141 5612 3453 3413 2114 2613 2133 2641 4516 1442 1414 3111 "
            + "1141 4111 5522 6122 1651 2314 2154 6241 4134 2511"),
    new Way("최속 궁", "50점까지 가장 빨리",
        "1111 5545 1411 1141 4111 411 2222 5151 222 3554 5155 1114 1414 255 "
            + "3255 114 1254 3 1222 141 4411 113 14 111",
        "5111 4434 1111 222 5155 3344 111 6666 1411 1141 265 4432 1444 2222 "
            + "3355 4113 6424 442 3555 1414 2262 133 414 1131"),
    new Way("최대 딜", "쌓는 동안 딜 최대",
        "2111 6111 3211 1511 1213 1611 1211 1111 6211 1551 2113 6112 1113 2166 "
            + "162 2141 333 16 2115 1411 1215 5613 111 6113",
        "2161 1143 2141 3411 5612 1341 6121 2511 6412 1431 1251 2365 3333 3313 "
            + "5663 2411 662 2614 2611 11 3215 1623 111 2113"),
    new Way("보스전", "한 명에게 집중",
        "6114 3211 2111 6133 2114 1111 1213 1211 2113 6211 6111 1126 1121 2511 "
            + "333 111 1513 2512 2333 6112 6233 1411 456 1236",
        "2113 6123 1451 1213 1411 3263 2133 1251 6211 1111 4111 3333 1541 1455 "
            + "326 5451 2366 6455 6321 2621 6323 1233 3413 3623"),
    new Way("몰이 사냥", "무리를 모아 초반 폭딜",
        "2111 1121 6211 2115 2211 6611 2113 3555 1511 111 2651 6111 4122 1113 "
            + "162 6264 6212 4411 2511 5551 1211 5611 1111 564",
        "2161 1251 2611 1143 2461 6121 2511 3411 3313 2411 1261 1341 3333 2551 "
            + "1415 1431 662 2614 1612 1215 5631 2141 1131 3224"),
    new Way("CC 극대화", "적을 가장 오래 묶기",
        "2121 2112 661 4144 1121 2142 3512 2214 5545 663 5411 2222 4151 6666 "
            + "3144 154 3346 2313 1122 1146 2521 6616 2645 2115",
        "2113 221 2525 6516 2213 6365 2124 5113 2424 535 1111 6666 6116 3545 "
            + "2222 3621 1251 233 6542 2211 1132 1122 661 1243"),
    new Way("생존", "가장 적게 맞기",
        "441 4244 4241 414 6252 4414 4224 6661 1424 4441 5255 6666 3444 1444 "
            + "4141 2222 1415 34 424 6644 42 522 4434 5222",
        "2114 3424 2244 4114 1114 6161 344 1111 6666 3434 1214 2444 6366 3111 "
            + "554 2212 251 2443 5654 114 6134 1144 1614 1113"),
    new Way("제자리", "이동 없이",
        "2112 6111 11 2113 2131 3211 2111 1211 1111 2122 6611 1623 2311 6132 "
            + "6616 1131 1661 1222 2121 1611 6113 111 6366 6131",
        "6121 6123 1263 2131 1623 1236 2113 1112 3233 111 1111 6666 11 2121 "
            + "3322 3111 1663 6116 2311 6132 3123 1332 133 6112"),
    new Way("원거리", "30칸 넘게 떨어진 적",
        "1212 1612 1613 5211 3211 1213 111 1211 1111 1551 1232 121 1611 3661 "
            + "3216 5132 5111 1562 1511 1261 5632 1621 1115 5635",
        "123 1115 1615 1231 1213 1521 1251 11 1215 3213 1116 1616 1311 1551 "
            + "3211 1113 5152 161 1252 1165 1613 3131 1162 1515"),
    new Way("연속 궁", "궁 직후 과부하 15초",
        "2111 2411 5155 1141 1222 1555 1 4411 111 1111 2122 1411 1425 1114 "
            + "4441 1336 53 3213 1211 2656 5545 4453 2552 2222",
        "2113 2111 6211 1411 2411 111 1113 1111 535 4111 6666 1144 2222 2241 "
            + "4314 4411 2166 6355 2141 3414 4414 3236 1444 6634"),
    new Way("평소 사냥", "주문 셋만 계속 반복",
        "111 33 211", "111 33 211", true)
  };

  /** The keys that choose them, in the order of the keyboard. */
  static String key(int way) { return "1234567890-".substring(way, way + 1); }

  /** So many entries are looked at. The first one is taken, unless another is ready this many ticks earlier. */
  static final int CHOICE = 5, PATIENCE = 40;
  /** After so many ticks without a chant the fight is over, and a round begins with its first chant again. */
  static final int REST = 100;

  /** Ticks until the mana and the skills for a chant are there. */
  static double wait(Grimoire g, Grimoire.Plan p, double mana, double capacity, double regen, int[] cd, int surge) {
    double back = 0;
    for (int s = 1; s <= 6; s++) if (p.cool[s] > 0) back = Math.max(back, cd[s]);
    if (surge > 0) {
      double cost = g.price(p.price, true, capacity);
      double now = cost > capacity ? Double.POSITIVE_INFINITY : Math.max(back, (cost - mana) / regen);
      if (now <= surge) return now;
      back = Math.max(back, surge); // cheaper again afterwards
    }
    return p.price > capacity ? Double.POSITIVE_INFINITY : Math.max(back, (p.price - mana) / regen);
  }

  /**
   * The entry of the path to show, or -1 when nothing is left. What is shown stays until it has been
   * cast, so that it does not change while somebody types it.
   *
   * @param done chants that have scored or are on their way, by their index in the Grimoire
   * @param from the entry that comes first. The ones before it follow after the last one
   */
  static int next(Grimoire g, Grimoire.Plan[] path, BitSet done, int from, double mana, double capacity, double regen, int[] cd, int surge, int shown) {
    int[] open = new int[CHOICE];
    double[] wait = new double[CHOICE];
    double soon = Double.POSITIVE_INFINITY;
    int n = 0;
    for (int k = 0; k < path.length && n < CHOICE; k++) {
      int j = (from + k) % path.length;
      if (done.get(Grimoire.index(path[j].code))) continue;
      double w = wait(g, path[j], mana, capacity, regen, cd, surge);
      if (w == Double.POSITIVE_INFINITY) continue;
      open[n] = j;
      wait[n++] = w;
      soon = Math.min(soon, w);
    }
    int first = -1;
    for (int k = n - 1; k >= 0; k--)
      if (wait[k] <= soon + PATIENCE) {
        if (open[k] == shown) return shown;
        first = open[k];
      }
    return first;
  }
}
