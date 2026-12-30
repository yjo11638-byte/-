package yj.aetherfall;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import net.minecraft.world.phys.*;
import static java.lang.Math.*;

/**
 * Looks for the round of ordinary days: a few chants that are cast one after the other and then again from the
 * first. One small group of monsters after another has to fall, and nobody counts points.
 *
 * <pre>
 * best SECONDS LEAST MOST [without]   the best rounds with so many chants
 * tell ROUND...                       what these rounds achieve, for example "211 13 3 11"
 * ways                                the same for the ways to the ultimate in Combo, which start over at 50 points
 * </pre>
 */
public final class Hunt {
  /** The most monsters in a group. */
  static final int MOST = 6;
  /** How much written damage they can take: vanilla monsters against a grown mage, against a beginner, tough ones, and all together. */
  static final String[] KIND = {"weak", "usual", "tough", "mixed"};
  static final double[][] LIFE = {{30, 45}, {80, 105}, {170, 230}, {50, 220}};
  static { for (double[] l : LIFE) for (int k = 0; k < 2; k++) l[k] *= Double.parseDouble(System.getProperty("life", "1")); }
  /** Seconds of a hunt. */
  static final int LONG = 75;
  /** Good rounds, each at something else. The best of them at a kind of monster is the measure for it. */
  static final String[] PANEL = {"11 323", "1113 211", "211 111 3333", "111 2222 331 333 611"};
  static final double[] top = new double[KIND.length];

  record Case(int kind, long seed, boolean messy) {}
  record Result(double kills, double calm, double casts, double dealt, String log) {}

  /** The next group, some way off. Every third one shoots from ten blocks. */
  static int group(Arena a, int kind, SplittableRandom rnd) {
    int n = 3 + rnd.nextInt(MOST - 2);
    double side = (rnd.nextDouble() - .5) * 6, deep = 10 + 4 * rnd.nextDouble();
    for (int j = 0; j < n; j++) {
      double x = a.eye.x + side + (rnd.nextDouble() - .5) * 8, z = a.eye.z + deep + (rnd.nextDouble() - .5) * 5;
      a.add(j, x, z, 0, .45, .105 + .02 * rnd.nextDouble());
      a.left[j] = LIFE[kind][0] + rnd.nextDouble() * (LIFE[kind][1] - LIFE[kind][0]);
    }
    a.past.clear();
    return n;
  }

  /** @param round the chants go round, otherwise they are a way to fifty points that begins again there */
  static Result play(int[] list, boolean round, Case c) {
    var a = new Arena(4);
    var b = a.book;
    var rnd = new SplittableRandom(c.seed);
    var hand = new SplittableRandom(c.seed * 31 + 5);
    if (c.messy) { a.sway = 3 + hand.nextInt(6); a.late = 2 + hand.nextInt(6); }
    var path = new Grimoire.Plan[list.length];
    for (int j = 0; j < path.length; j++) path[j] = Route.plan[list[j]];
    var log = new StringBuilder();
    int[] cd = new int[8];
    int shown = -1, chosen = -1, wait = 0, from = 0, last = -999, casts = 0, walk = 0;
    double kills = 0, health = 0, near = 0;
    int size = group(a, c.kind, rnd);
    for (int j = 0; j < MOST; j++) health += a.left[j];
    double each = (LIFE[c.kind][0] + LIFE[c.kind][1]) / 2;
    var none = new BitSet();
    for (int t = 0; t < LONG * 20; t++) {
      if (a.standing() == 0) {
        if (walk == 0) walk = 15 + rnd.nextInt(90); // the next ones are near, or some way off
        if (--walk == 0) size = group(a, c.kind, rnd);
      }
      if (round && t - last > Combo.REST) from = 0;
      if (t % 4 == 0) {
        var done = none;
        if (!round) {
          if (b.charge >= 50) { b.used.clear(); b.charge = 0; }
          done = (BitSet) b.used.clone();
          for (var x : a.w.casts) if (!x.echo) done.set(Grimoire.index(x.plan.code));
        }
        for (int s = 1; s < 7; s++) cd[s] = b.remaining(s, b.cd[s]);
        shown = Combo.next(Arena.rules, path, done, from, b.mana, b.capacity(), b.regen(), cd, b.surge, shown);
      }
      if (shown >= 0 && a.standing() > 0 && Fight.ready(a, path[shown])) {
        int n = path[shown].n;
        if (chosen != shown) { chosen = shown; wait = (c.messy ? hand.nextInt(18) : 6) + (n == 1 ? 1 : 2 * n); }
        if (wait-- <= 0) {
          if (c.messy && hand.nextDouble() < .08) a.astray = a.ticks + 30;
          if (a.w.cast(Arena.HERO, b, path[shown].code).isEmpty()) {
            if (log.length() < 400) log.append(path[shown].code).append('@').append(t / 20).append(' ');
            casts++;
            from = (shown + 1) % path.length;
            last = t;
            chosen = shown = -1;
          }
        }
      }
      a.tick();
      a.book.charge = round ? 0 : a.book.charge; // the ultimate is kept for something bigger
    }
    return new Result(a.dealt / each / LONG * 60, 1 - a.threat / 4.5 / (LONG * 20), casts, a.dealt, log.toString());
  }

  static List<Case> cases(int from, int to) {
    var l = new ArrayList<Case>();
    for (int seed = from; seed < to; seed++) for (int k = 0; k < KIND.length; k++) l.add(new Case(k, seed, seed % 2 == 1));
    return l;
  }

  static int digits(int[] list) { return Arrays.stream(list).map(c -> Route.plan[c].n).sum(); }

  /** Monsters felled, and something for safety. */
  static double worth(int[] list, boolean round, Case c) {
    var r = play(list, round, c);
    return r.kills / top[c.kind] + .25 * r.calm;
  }

  static double score(int[] list, List<Case> cases) {
    double sum = 0;
    for (var c : cases) sum += worth(list, true, c);
    return sum / cases.size() - .004 * digits(list); // nobody wants to learn a long one that is hardly better
  }

  record Row(int[] list, double v) {}

  static Row climb(int[] pool, int size, List<Case> cases, long until, long seed) {
    var rnd = new SplittableRandom(seed);
    int[] now = new int[size];
    for (int j = 0; j < size; j++) now[j] = pool[rnd.nextInt(pool.length)];
    double v = score(now, cases);
    int[] best = now;
    double top = v;
    long begin = System.nanoTime();
    for (long t; (t = System.nanoTime()) < until; ) {
      double heat = .05 * pow(.02, (double) (t - begin) / (until - begin));
      int[] next = now.clone();
      int a = rnd.nextInt(size), b = rnd.nextInt(size), kind = rnd.nextInt(4);
      if (kind < 2) next[a] = pool[rnd.nextInt(pool.length)];
      else if (kind == 2) { // one spell of a chant changes, comes or goes
        String code = Route.plan[next[a]].code;
        int at = rnd.nextInt(code.length()), what = rnd.nextInt(3);
        char s = "1236".charAt(rnd.nextInt(4));
        String made = what == 0 ? code.substring(0, at) + s + code.substring(at + 1) : what == 1 && code.length() < 4 ? code.substring(0, at) + s + code.substring(at) : code.length() > 1 ? code.substring(0, at) + code.substring(at + 1) : code;
        int k = Grimoire.index(made);
        if (Arrays.stream(pool).noneMatch(x -> x == k)) continue;
        next[a] = k;
      } else if (a != b) Fight.shuffle(next, a, b, rnd.nextBoolean());
      if (Arrays.equals(next, now)) continue;
      double w = score(next, cases);
      if (w >= v || rnd.nextDouble() < exp((w - v) / heat)) { now = next; v = w; if (w > top) { top = w; best = next; } }
    }
    return new Row(best, top);
  }

  static void tell(String name, int[] list, boolean round) {
    var test = cases(500, 524);
    var b = new StringBuilder(String.format("%-34s", name));
    double all = 0;
    for (int k = 0; k < KIND.length; k++) {
      int kind = k;
      var res = test.parallelStream().filter(c -> c.kind == kind).map(c -> play(list, round, c)).toList();
      double kills = res.stream().mapToDouble(Result::kills).average().orElse(0), calm = res.stream().mapToDouble(Result::calm).average().orElse(0), casts = res.stream().mapToDouble(Result::casts).average().orElse(0);
      all += kills / top[k] / KIND.length;
      b.append(String.format("| %s %5.1f/min calm %2.0f%% casts %2.0f ", KIND[k], kills, 100 * calm, casts));
    }
    System.out.println(b + String.format("| %.3f, %d keys", all, digits(list)));
  }

  public static void main(String[] args) throws Exception {
    Locale.setDefault(Locale.ROOT);
    long t = System.nanoTime();
    for (String s : PANEL) for (int k = 0; k < KIND.length; k++) {
      int kind = k;
      int[] list = Fight.codes(s);
      top[k] = max(top[k], cases(500, 524).parallelStream().filter(c -> c.kind == kind).mapToDouble(c -> play(list, true, c).kills).average().orElse(1));
    }
    System.out.printf("a good round fells %.1f, %.1f, %.1f and %.1f a minute%n", top[0], top[1], top[2], top[3]);
    switch (args[0]) {
      case "best" -> {
        String without = args.length > 4 ? args[4] : "457";
        int[] pool = IntStream.range(1, Route.ALL).filter(c -> Route.plan[c].code.chars().noneMatch(x -> without.indexOf(x) >= 0)).toArray();
        double seconds = Double.parseDouble(args[1]);
        int threads = java.util.concurrent.ForkJoinPool.getCommonPoolParallelism();
        var test = cases(900, 916);
        for (int size = Integer.parseInt(args[2]); size <= Integer.parseInt(args[3]); size++) {
          int n = size;
          long until = System.nanoTime() + (long) (seconds * 1e9);
          var train = cases(1, 7);
          var rows = IntStream.range(0, threads).parallel().mapToObj(k -> climb(pool, n, train, until, 77 + 13 * k)).toList();
          var seen = new HashSet<String>();
          rows.stream().filter(r -> seen.add(Fight.text(r.list))).map(r -> new Row(r.list, score(r.list, test))).sorted(Comparator.comparingDouble(r -> -r.v)).limit(4).forEach(r -> tell(String.format("%.3f  %s", r.v, Fight.text(r.list)), r.list, true));
        }
      }
      case "tell" -> { for (int j = 1; j < args.length; j++) tell(args[j], Fight.codes(args[j]), true); }
      case "ways" -> { for (var w : Combo.WAYS) if (!w.round()) tell(w.name(), Fight.codes(Fight.order(w)), false); }
      default -> throw new IllegalArgumentException(args[0]);
    }
    System.out.printf("%.1f s%n", (System.nanoTime() - t) / 1e9);
  }
}
