package yj.aetherfall;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import static java.lang.Math.*;

/**
 * Plays whole fights up to 50 points with the real rules, one tick after another, and looks for the best
 * order of the chants for each of the situations in Combo.
 *
 * <pre>
 * search SECONDS FILE [GOAL...]   the best orders for these goals, written to the file
 * cross FILE N                    which N orders of the whole file suit each goal best, with chants to spare
 * judge N [FILE]                  every order of Combo, or of the file, in N messy fights that no search has seen
 * matrix N [FILE]                 each order in the situations of all the others, in clean and in N messy fights
 * show [FILE]                     what these orders achieve when everything is ready
 * </pre>
 */
public final class Fight {
  /** Another number begins the search at other places. */
  static final long SEED = Long.getLong("seed", 0);
  /** Ticks in the air before the ultimate strikes. */
  static final int RITE = 220;

  /** What is known about a fight in a scene, from the table or from playing it. */
  interface Measure {
    /** Seconds up to 50 points. */
    double time();
    /** Damage a second, with the ultimate and the time that it takes. */
    double rate(int scene);
    /** Share of the time up to 50 points in which an enemy cannot strike the mage. */
    double calm(int scene);
    /** The same with the time until the ultimate strikes. */
    double guard(int scene);
    /** Share of the time until the ultimate strikes in which an enemy cannot go where it wants. */
    double held(int scene);
    /** Damage in the first 15 seconds. */
    double early(int scene);
  }

  record Result(boolean done, double time, double rate, double calm, double guard, double held, double early, double hurt, double back, int casts, String log) implements Measure {
    public double rate(int s) { return rate; }
    public double calm(int s) { return calm; }
    public double guard(int s) { return guard; }
    public double held(int s) { return held; }
    public double early(int s) { return early; }
  }

  /** About the most damage a second that any order deals in a scene, and in the first 15 seconds right after an ultimate or from the start. */
  static final double[] TOP = numbers("top", new double[] {118, 970, 1650, 555}), EARLY = numbers("early", new double[] {1950, 16000, 30500, 1}), BURST = numbers("burst", new double[] {2100, 17500, 32000, 1});
  static double[] numbers(String key, double[] or) {
    String s = System.getProperty(key);
    return s == null ? or : Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray();
  }

  /** How long a way to 50 points takes with these stats, compared with a mage without any. */
  static final double PACE = Double.parseDouble(System.getProperty("pace", "1"));

  /** What the ways are for: how much a fight is worth. */
  enum Goal {
    BALANCE("", 1, 0, 1, 2) { double of(Measure m, int s) { return m.rate(s) / TOP[s] + m.calm(s); } },
    FAST("", 1, 0, 1, 2) { double of(Measure m, int s) { return 60 * PACE / m.time(); } },
    DAMAGE("", 1, 0, 1, 2) { double of(Measure m, int s) { return m.rate(s) / TOP[s]; } },
    BOSS("", 1, 0) { double of(Measure m, int s) { return m.rate(s) / TOP[s]; } },
    CROWD("", 1, 1, 2) { double of(Measure m, int s) { return m.rate(s) / TOP[s] + m.early(s) / BURST[s]; } },
    HOLD("", 1, 1, 2) { double of(Measure m, int s) { return m.held(s) + 9 * PACE / m.time(); } },
    SAFE("", 1, 0, 1, 2) { double of(Measure m, int s) { return m.guard(s) + 9 * PACE / m.time(); } },
    STILL("45", 1, 0, 1, 2) { double of(Measure m, int s) { return m.rate(s) / TOP[s] + m.calm(s); } },
    FAR("4", 1, 3) { double of(Measure m, int s) { return m.rate(s) / TOP[s]; } },
    AGAIN("", 2, 0, 1, 2) { double of(Measure m, int s) { return m.early(s) / EARLY[s] + 60 * PACE / m.time(); } };

    final String without;
    final boolean[] starts;
    final int[] scenes;

    /** @param start 1: full of mana or right after an ultimate, 2: always right after one */
    Goal(String without, int start, int... scenes) {
      this.without = without;
      this.scenes = scenes;
      starts = start == 1 ? new boolean[] {false, false, true} : new boolean[] {true};
    }

    abstract double of(Measure m, int scene);
  }

  /** How a fight begins, how fast the player reacts and how often a chant goes astray. */
  record Case(int scene, boolean after, int human, double miss, long seed) {}

  static boolean ready(Arena a, Grimoire.Plan p) {
    var b = a.book;
    if (p.n > 1) {
      if (b.lock > 0) return false;
      int k = 0;
      for (var c : a.w.casts) if (!c.dead && !c.echo && c.plan.n > 1) k++;
      if (k >= 2) return false;
    }
    for (int s = 1; s < 7; s++) if (p.cool[s] > 0 && b.cd[s] > 0) return false;
    return b.mana + 1e-7 >= b.price(p);
  }

  /** The mage casts what the display shows. */
  static Result play(int[] list, Case c) {
    var a = new Arena(c.scene);
    var b = a.book;
    if (c.after) b.surge = 300;
    var rnd = new SplittableRandom(c.seed);
    if (c.seed > 0) { // somewhere in a fight: some mana is gone, some spells are not back yet
      b.mana = (35 + rnd.nextInt(66)) * b.capacity() / 100;
      for (int s = 1; s < 7; s++) if (rnd.nextInt(3) == 0) b.cd[s] = rnd.nextInt((int) (20 * Arena.rules.d("s" + s + ".cd")));
      a.sway = rnd.nextInt(9); // and a hand that is never quite where the enemy is
      a.late = rnd.nextInt(8);
    }
    var path = new Grimoire.Plan[list.length];
    for (int j = 0; j < path.length; j++) path[j] = Route.plan[list[j]];
    var log = new StringBuilder();
    int casts = 0, wait = 0, chosen = -1, shown = -1;
    double early = 0;
    int[] cd = new int[8];
    for (int t = 0; t < 3600 && b.charge < 50; t++) {
      if (t % 4 == 0) {
        var done = (BitSet) b.used.clone();
        for (var x : a.w.casts) if (!x.echo) done.set(Grimoire.index(x.plan.code));
        for (int s = 1; s < 7; s++) cd[s] = b.remaining(s, b.cd[s]);
        shown = Combo.next(Arena.rules, path, done, 0, b.mana, b.capacity(), b.regen(), cd, b.surge, shown);
      }
      if (shown >= 0 && ready(a, path[shown])) {
        if (chosen != shown) { chosen = shown; wait = casts == 0 ? 0 : c.seed == 0 ? c.human : rnd.nextInt(2 * c.human + 1); }
        if (wait-- <= 0) {
          String code = path[shown].code;
          if (rnd.nextDouble() < c.miss) a.astray = a.ticks + 30;
          // With a gate right behind the mage there is no room for a dash. That costs nothing, so once more.
          if (a.w.cast(Arena.HERO, b, code).isEmpty()) {
            log.append(code).append('@').append(t / 20).append(' ');
            casts++;
            chosen = shown = -1;
          }
        }
      }
      a.tick();
      if (a.ticks <= 300) early = a.dealt;
    }
    boolean done = b.charge >= 50;
    double time = a.ticks, n = a.mobs.length, hurt = a.dealt, back = a.back, calm = 1 - a.threat / n / time;
    double rate = (hurt + Route.ULT * n * (b.surge > 0 ? 1.5 : 1)) / (time + 300) * 20;
    for (int t = 0; t < RITE; t++) a.tick();
    return new Result(done, time / 20, rate, calm, 1 - a.threat / n / (time + RITE), a.held / n / (time + RITE), early, hurt, back, casts, log.toString());
  }

  /** Points in the mage's own stats, for example -Dgrown=50 for fifty in mana and fifty in haste. */
  static void grow(Grimoire.Book b) {
    Arena.grow(b);
  }

  static double worth(Goal g, int[] list, Case c) {
    var r = play(list, c);
    return r.done ? g.of(r, c.scene) : 0;
  }

  static double score(Goal g, int[] list, List<Case> cases) {
    double sum = 0;
    for (var c : cases) sum += worth(g, list, c);
    return sum / cases.size();
  }

  static List<Case> clean(Goal g) {
    var l = new ArrayList<Case>();
    for (int s : g.scenes) for (boolean after : g.starts) l.add(new Case(s, after, 10, 0, 0));
    return l;
  }

  /** Slower and less steady hands, a fight that is already going on, one chant in eight goes wrong. */
  static List<Case> rough(Goal g, int from, int to) {
    var l = new ArrayList<Case>();
    for (int seed = from; seed < to; seed++) for (int s : g.scenes) l.add(new Case(s, g.starts[seed % g.starts.length], 14, .125, seed));
    return l;
  }

  static int[] codes(String s) { return Arrays.stream(s.trim().split("\\s+")).mapToInt(Grimoire::index).toArray(); }
  static String text(int[] l) { return Arrays.stream(l).mapToObj(Grimoire::code).collect(Collectors.joining(" ")); }

  /** Two entries change places, or one of them moves to the other's place. */
  static void shuffle(int[] l, int a, int b, boolean swap) {
    int x = l[a];
    if (swap) l[a] = l[b];
    else if (a < b) System.arraycopy(l, a + 1, l, a, b - a);
    else System.arraycopy(l, b, l, b + 1, a - b);
    l[b] = x;
  }

  record Row(int[] list, double clean, double rough) {
    double v() { return .6 * clean + .4 * rough; }
  }

  static Row row(Goal g, int[] list, List<Case> easy, List<Case> hard) { return new Row(list, score(g, list, easy), score(g, list, hard)); }

  /** Small changes that are kept when whole fights get better, and now and then when they get a little worse. */
  static Row refine(Goal g, Row start, List<Case> easy, List<Case> hard, int[] liked, long until, long seed) {
    var rnd = new SplittableRandom(seed);
    Row now = start, best = start;
    long begin = System.nanoTime();
    var cases = new ArrayList<>(easy);
    cases.addAll(hard);
    double[] was = new double[cases.size()], is = new double[cases.size()];
    for (int k = 0; k < was.length; k++) was[k] = worth(g, now.list, cases.get(k));
    for (long t; (t = System.nanoTime()) < until; ) {
      double heat = .012 * (until - t) / (until - begin) * abs(best.v());
      int[] next = now.list.clone();
      int a = rnd.nextInt(min(16, next.length)), b = rnd.nextInt(min(16, next.length)), kind = rnd.nextInt(3);
      if (kind == 0) {
        int fresh = liked[rnd.nextInt(liked.length)];
        if (Arrays.stream(next).anyMatch(x -> x == fresh)) continue;
        next[a] = fresh;
      } else if (a != b) shuffle(next, a, b, kind == 1); else continue;
      double clean = 0, rough = 0, ahead = 0;
      int k = 0;
      // Hopeless ones are given up early. The fights against one enemy come first, they are quick.
      for (; k < is.length && ahead > -(.04 * easy.size() + .015 * k) * abs(best.v()); k++) {
        is[k] = worth(g, next, cases.get(k));
        ahead += is[k] - was[k];
        if (k < easy.size()) clean += is[k]; else rough += is[k];
      }
      if (k < is.length || clean / easy.size() < best.clean - .04 * abs(best.clean)) continue;
      var r = new Row(next, clean / easy.size(), rough / hard.size());
      if (r.v() < now.v() + heat * log(rnd.nextDouble())) continue;
      now = r;
      System.arraycopy(is, 0, was, 0, k);
      if (r.v() > best.v()) best = r;
    }
    return best;
  }

  /** The same list in the order in which it is really cast, so that what is announced is what comes. */
  static int[] canon(Goal g, int[] list) {
    int[] old = list;
    var easy = clean(g);
    for (int round = 0; round < 6; round++) {
      var order = new LinkedHashSet<Integer>();
      for (String w : play(list, new Case(g.scenes[g.scenes.length / 2], g == Goal.AGAIN, 10, 0, 0)).log.trim().split("\\s+")) order.add(Grimoire.index(w.split("@")[0]));
      for (int c : list) order.add(c);
      int[] next = order.stream().mapToInt(c -> c).toArray();
      if (Arrays.equals(next, list)) break;
      list = next;
    }
    return score(g, list, easy) > .99 * score(g, old, easy) ? list : old;
  }

  /** The order that the display shows a mage with these stats. */
  static String order(Combo.Way way) { return Route.CAP < Combo.GROWN ? way.route() : way.grown(); }

  /** The orders of a file, or those of the display. */
  static Map<Goal, List<int[]>> read(String[] args, int at) throws Exception {
    if (args.length > at) return read(args[at]);
    var out = new EnumMap<Goal, List<int[]>>(Goal.class);
    for (var g : Goal.values()) out.put(g, List.of(codes(order(Combo.WAYS[g.ordinal()]))));
    return out;
  }

  static Map<Goal, List<int[]>> read(String file) throws Exception {
    var out = new EnumMap<Goal, List<int[]>>(Goal.class);
    if (Files.exists(Path.of(file)))
      for (String line : Files.readAllLines(Path.of(file)))
        if (line.contains(":")) out.computeIfAbsent(Goal.valueOf(line.split(":")[0].trim()), g -> new ArrayList<>()).add(codes(line.split(":")[1]));
    return out;
  }

  static void search(Goal g, double seconds, Map<Goal, List<int[]>> known, Path out) throws Exception {
    long begin = System.nanoTime(), until = begin + (long) (seconds * 1e9);
    int threads = java.util.concurrent.ForkJoinPool.getCommonPoolParallelism();
    int[] pool = Route.pool(g.scenes, g.without);
    var found = new ArrayList<>(IntStream.range(0, 3 * threads).parallel().mapToObj(k -> Route.search(g, pool, k % 3 == 0, 1000 + 31 * k + 7919 * SEED, 120000)).toList());
    // Orders that were found for other goals may do as well.
    var allowed = Arrays.stream(pool).boxed().collect(Collectors.toSet());
    known.values().forEach(l -> l.forEach(x -> { if (Arrays.stream(x).allMatch(allowed::contains)) found.add(x); }));
    var easy = clean(g);
    var hard = rough(g, 1, 1 + Integer.getInteger("messy", 12));
    var rows = found.parallelStream().map(l -> new Row(l, score(g, l, easy), 0)).sorted(Comparator.comparingDouble(r -> -r.v())).limit(32).toList();
    rows = rows.parallelStream().map(r -> row(g, r.list, easy, hard)).sorted(Comparator.comparingDouble(r -> -r.v())).toList();
    double quick = (System.nanoTime() - begin) / 1e9;
    // The chants that good orders are made of come first, any other one now and then.
    int[] good = rows.stream().limit(16).flatMapToInt(r -> Arrays.stream(r.list)).toArray();
    int[] liked = IntStream.concat(Arrays.stream(good), new Random(5).ints(good.length / 2, 0, pool.length).map(j -> pool[j])).toArray();
    var start = rows;
    var end = IntStream.range(0, threads).parallel().mapToObj(k -> refine(g, start.get(k % 6), easy, hard, liked, until, 9 + k + 101 * SEED)).map(r -> row(g, canon(g, r.list), easy, hard)).sorted(Comparator.comparingDouble(r -> -r.v())).toList();
    var test = rough(g, 101, 121);
    System.out.printf("%s   %d chants, table %.0f s, first %.3f, now %.3f%n", g, pool.length, quick, rows.getFirst().v(), end.getFirst().v());
    var lines = new ArrayList<String>();
    for (var r : end.subList(0, 5)) {
      System.out.printf("   clean %.3f  messy %.3f  unseen %.3f  %s%n", r.clean, r.rough, score(g, r.list, test), text(r.list));
      lines.add(g + ": " + text(r.list));
    }
    Files.write(out, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  /** An order that is good for one goal may be better for another one than what was found for that. */
  static void cross(Map<Goal, List<int[]>> known, int best, Collection<Goal> goals) {
    var all = new LinkedHashMap<String, int[]>();
    known.values().forEach(l -> l.forEach(x -> all.put(text(x), x)));
    for (Goal g : goals) {
      var easy = clean(g);
      var test = rough(g, 101, 121);
      var rows = all.values().parallelStream().filter(l -> Arrays.stream(l).allMatch(c -> Route.plan[c].code.chars().noneMatch(x -> g.without.indexOf(x) >= 0)))
          .map(l -> row(g, l, easy, test)).filter(r -> r.clean > 0).sorted(Comparator.comparingDouble(r -> -r.v())).limit(best).toList();
      var donors = rows.stream().flatMapToInt(r -> Arrays.stream(r.list)).distinct().toArray();
      for (var r : rows) {
        // As many chants to spare as the display holds, one after the other whatever helps most in messy fights.
        int[] list = canon(g, r.list);
        while (list.length < 24) {
          int[] now = list;
          var next = Arrays.stream(donors).filter(c -> Arrays.stream(now).noneMatch(x -> x == c)).parallel().mapToObj(c -> {
            int[] l = Arrays.copyOf(now, now.length + 1);
            l[now.length] = c;
            return new Row(l, 0, score(g, l, test));
          }).max(Comparator.comparingDouble(Row::rough));
          if (next.isEmpty()) break;
          list = next.get().list;
        }
        var end = row(g, list, easy, test);
        System.out.printf("%-8s clean %.3f  messy %.3f   without spares %.3f %.3f%n%s: %s%n", g, end.clean, end.rough, r.clean, r.rough, g, text(list));
      }
    }
  }

  /** What an order achieves in fights that begin with everything ready. */
  static void show(String name, int[] list, boolean after) {
    var b = new StringBuilder(String.format("%-8s", name));
    String log = "";
    for (int s = 0; s < Arena.SCENE.length; s++) {
      var r = play(list, new Case(s, after, 10, 0, 0));
      if (!r.done) { b.append(String.format("| %s not finished ", Arena.SCENE[s])); continue; }
      b.append(s == 3 ? String.format("| far %3.0f s %6.0f ", r.time, r.hurt)
          : String.format("| %s %3.0f s %6.0f first %5.0f dps %4.0f calm %2.0f%% to the end %2.0f%% held %2.0f%% ", Arena.SCENE[s], r.time, r.hurt, r.early, r.rate, 100 * r.calm, 100 * r.guard, 100 * r.held));
      if (log.isEmpty()) log = r.log;
    }
    System.out.println(b + "| " + log);
  }

  public static void main(String[] args) throws Exception {
    Locale.setDefault(Locale.ROOT);
    long t = System.nanoTime();
    switch (args[0]) {
      case "table" -> {
        Route.table();
        Route.write(Path.of(args[1]));
      }
      case "search" -> {
        Route.table();
        var known = read(args[2]);
        for (int k = 3; k < args.length; k++) search(Goal.valueOf(args[k]), Double.parseDouble(args[1]), known, Path.of(args[2]));
      }
      case "cross" -> cross(read(args[1]), Integer.parseInt(args[2]), args.length > 3 ? Arrays.stream(args, 3, args.length).map(Goal::valueOf).toList() : List.of(Goal.values()));
      case "judge" -> {
        int n = Integer.parseInt(args[1]);
        for (var e : read(args, 2).entrySet()) for (int[] l : e.getValue()) {
          Goal g = e.getKey();
          var cases = rough(g, 1000, 1000 + n);
          var res = cases.parallelStream().map(c -> play(l, c)).toList();
          double sum = 0, time = 0;
          int stuck = 0;
          for (int k = 0; k < res.size(); k++) {
            if (res.get(k).done) sum += g.of(res.get(k), cases.get(k).scene); else stuck++;
            time += res.get(k).time;
          }
          System.out.printf("%-8s clean %.3f   messy %.3f   %.1f s   not finished %d of %d   %s%n", g, score(g, l, clean(g)), sum / res.size(), time / res.size(), stuck, res.size(), text(l));
        }
      }
      case "matrix" -> {
        var lists = read(args, 2);
        for (Goal g : Goal.values()) {
          var cases = new ArrayList<>(rough(g, 1000, 1000 + Integer.parseInt(args[1])));
          int messy = cases.size();
          cases.addAll(clean(g));
          var b = new StringBuilder(String.format("%-8s", g));
          for (Goal h : Goal.values()) {
            int[] l = lists.get(h).getFirst();
            if (Arrays.stream(l).anyMatch(c -> Route.plan[c].code.chars().anyMatch(x -> g.without.indexOf(x) >= 0))) { b.append("        -"); continue; }
            double[] v = cases.parallelStream().mapToDouble(c -> worth(g, l, c)).toArray();
            double rough = Arrays.stream(v, 0, messy).average().orElse(0), clean = Arrays.stream(v, messy, v.length).average().orElse(0);
            b.append(String.format("  %6.3f%s", (clean + rough) / 2, g == h ? "*" : " "));
          }
          System.out.println(b);
        }
      }
      case "show" -> {
        var lists = read(args, 1);
        for (boolean after : new boolean[] {false, true}) {
          System.out.println(after ? "right after an ultimate" : "with everything ready");
          lists.forEach((g, l) -> l.forEach(x -> show(g.name(), x, after)));
        }
      }
      default -> throw new IllegalArgumentException(args[0]);
    }
    System.out.printf("%.1f s%n", (System.nanoTime() - t) / 1e9);
  }
}
