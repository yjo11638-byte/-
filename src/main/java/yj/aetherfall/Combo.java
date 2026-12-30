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
   * @param round no way to the ultimate, but a few chants that are cast again and again
   */
  record Way(String name, String use, String route, boolean round) {
    Way(String name, String use, String route) { this(name, use, route, false); }

    Grimoire.Plan[] plans(Grimoire g) {
      return Arrays.stream(route.split(" ")).map(c -> g.new Plan(c)).toArray(Grimoire.Plan[]::new);
    }
  }

  static final Way[] WAYS = {
    new Way("균형", "딜 반, 안전 반",
        "4241 6611 4214 4211 414 2113 4611 2141 4414 2111 4641 2112 4114 4111 "
            + "1141 565 3454 3632 4614 411 6111 2414 2411 464"),
    new Way("최속 궁", "50점까지 가장 빨리",
        "1111 5545 1411 1141 4111 411 2222 5151 222 3554 5155 1114 1414 255 "
            + "3255 114 1254 3 1222 141 4411 113 14 111"),
    new Way("최대 딜", "쌓는 동안 딜 최대",
        "2111 6111 3211 1511 1213 1611 1211 1111 6211 1551 2113 6112 1113 2166 "
            + "162 2141 333 16 2115 1411 1215 5613 111 6113"),
    new Way("보스전", "한 명에게 집중",
        "6114 3211 2111 6133 2114 1111 1213 1211 2113 6211 6111 1126 1121 2511 "
            + "333 111 1513 2512 2333 6112 6233 1411 456 1236"),
    new Way("몰이 사냥", "무리를 모아 초반 폭딜",
        "2111 1121 6211 2115 2211 6611 2113 3555 1511 111 2651 6111 4122 1113 "
            + "162 6264 6212 4411 2511 5551 1211 5611 1111 564"),
    new Way("CC 극대화", "적을 가장 오래 묶기",
        "2121 2112 661 4144 1121 2142 3512 2214 5545 663 5411 2222 4151 6666 "
            + "3144 154 3346 2313 1122 1146 2521 6616 2645 2115"),
    new Way("생존", "가장 적게 맞기",
        "441 4244 4241 414 6252 4414 4224 6661 1424 4441 5255 6666 3444 1444 "
            + "4141 2222 1415 34 424 6644 42 522 4434 5222"),
    new Way("제자리", "이동 없이",
        "2112 6111 11 2113 2131 3211 2111 1211 1111 2122 6611 1623 2311 6132 "
            + "6616 1131 1661 1222 2121 1611 6113 111 6366 6131"),
    new Way("원거리", "30칸 넘게 떨어진 적",
        "1212 1612 1613 5211 3211 1213 111 1211 1111 1551 1232 121 1611 3661 "
            + "3216 5132 5111 1562 1511 1261 5632 1621 1115 5635"),
    new Way("연속 궁", "궁 직후 과부하 15초",
        "2111 2411 5155 1141 1222 1555 1 4411 111 1111 2122 1411 1425 1114 "
            + "4441 1336 53 3213 1211 2656 5545 4453 2552 2222"),
    new Way("평소 사냥", "주문 셋만 계속 반복",
        "111 33 211", true)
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
