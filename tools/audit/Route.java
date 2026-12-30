package yj.aetherfall;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import static java.lang.Math.*;

/** What every chant is worth, scene by scene, and a quick search for orders with these numbers. */
final class Route {
  static final int WINDOW = 160, ALL = 1555, SCENES = Arena.SCENE.length;
  /** [scene][chant] The seconds are those in which an average enemy cannot strike, or cannot go where it wants. */
  static final double[][] damage = new double[SCENES][ALL], safety = new double[SCENES][ALL], grip = new double[SCENES][ALL];
  static final int[][] done = new int[SCENES][ALL], points = new int[SCENES][ALL];
  static final Grimoire.Plan[] plan = new Grimoire.Plan[ALL];

  static {
    for (int c = 1; c < ALL; c++) plan[c] = Arena.rules.new Plan(Grimoire.code(c));
  }

  /** Casts every chant once in every scene. */
  static void table() {
    double[] idle = new double[SCENES];
    for (int s = 0; s < SCENES; s++) {
      var a = new Arena(s);
      for (int t = 0; t < WINDOW; t++) a.tick();
      idle[s] = a.threat;
    }
    IntStream.range(0, SCENES * 1554).parallel().forEach(k -> {
      int s = k / 1554, c = 1 + k % 1554;
      var a = new Arena(s);
      String err = a.w.cast(Arena.HERO, a.book, plan[c].code);
      if (!err.isEmpty()) throw new AssertionError(plan[c].code + err);
      for (int t = 0; t < WINDOW || !a.w.casts.isEmpty() && t < 400; t++) {
        if (t == WINDOW) safety[s][c] = (idle[s] - a.threat) / 20 / a.mobs.length;
        a.tick();
        if (done[s][c] == 0 && a.w.casts.stream().noneMatch(x -> !x.echo && !x.dead)) done[s][c] = t + 1;
      }
      if (safety[s][c] == 0) safety[s][c] = (idle[s] - a.threat) / 20 / a.mobs.length;
      grip[s][c] = a.held / 20 / a.mobs.length;
      points[s][c] = a.book.charge;
      damage[s][c] = a.dealt;
    });
  }

  static void write(Path file) throws IOException {
    try (var out = new PrintWriter(Files.newBufferedWriter(file))) {
      out.print("code,mp");
      for (String s : Arena.SCENE) out.printf(",%s,safe,held,ticks,points", s);
      out.println();
      for (int c = 1; c < ALL; c++) {
        out.print(plan[c].code + "," + plan[c].price);
        for (int s = 0; s < SCENES; s++) out.printf(Locale.ROOT, ",%.1f,%.2f,%.2f,%d,%d", damage[s][c], safety[s][c], grip[s][c], done[s][c], points[s][c]);
        out.println();
      }
    }
  }

  /** Dashes and doors alone score only when somebody is close enough to be dodged, which nobody can plan. */
  static final String BAN = System.getProperty("ban", "[45]+");

  /** Chants that score fully in these scenes and use none of the spells in "without". */
  static int[] pool(int[] scenes, String without) {
    return IntStream.range(1, ALL)
        .filter(c -> Arrays.stream(scenes).allMatch(s -> points[s][c] == plan[c].n) && plan[c].code.chars().noneMatch(x -> without.indexOf(x) >= 0) && !plan[c].code.matches(BAN))
        .toArray();
  }

  static final int L = 18;
  static final Grimoire.Book FULL = new Arena(0).book;
  static final double CAP = FULL.capacity(), REGEN = FULL.regen(), HASTE = FULL.growth.haste, ULT = 900 * 1.3;
  static final int[] MOBS = IntStream.range(0, SCENES).map(s -> new Arena(s).mobs.length).toArray();

  /** One way to 50 points, put together from the table. */
  static final class Run implements Fight.Measure {
    final int[] scenes, order = new int[L];
    final double[] cd = new double[7], sum = new double[SCENES], safe = new double[SCENES], ahead = new double[SCENES],
        held = new double[SCENES], until = new double[SCENES], early = new double[SCENES], at = new double[L];
    /** The rule of the display, or one entry after the other. */
    final boolean strict;
    double t, mana, lock, surge, time;
    int charge, casts;

    Run(int[] scenes, boolean strict) { this.scenes = scenes; this.strict = strict; }

    void pass(double dt) {
      if (dt <= 0) return;
      double fast = min(surge, dt), work = (dt + fast) * HASTE;
      for (int s = 1; s < 7; s++) if (cd[s] > 0) cd[s] = max(0, cd[s] - work);
      if (lock > 0) lock = max(0, lock - work);
      surge -= fast;
      mana = min(CAP, mana + REGEN * dt);
      t += dt;
    }

    double due(double debt) { debt /= HASTE; return debt <= 0 ? 0 : debt <= 2 * surge ? debt / 2 : debt - surge; }

    /** Ticks until this chant can be cast. */
    double wait(int c) {
      double w = plan[c].n > 1 ? due(lock) : 0, p = plan[c].price;
      int[] need = plan[c].cool;
      for (int s = 1; s < 7; s++) if (need[s] > 0 && cd[s] > 0) w = max(w, due(cd[s]));
      if (surge > 0) {
        double w2 = max(w, (2 * p - mana) / REGEN);
        if (2 * p <= CAP && w2 <= surge) return w2;
        w = max(w, surge);
      }
      return max(w, (p - mana) / REGEN);
    }

    /** False if the list does not lead to 50 points. */
    boolean go(int[] list, boolean after) {
      for (double[] x : new double[][] {cd, sum, safe, ahead, held, until, early}) Arrays.fill(x, 0);
      t = lock = 0;
      mana = CAP;
      surge = after ? 300 : 0;
      charge = casts = 0;
      int used = 0;
      double end = 0, run1 = -1, run2 = -1;
      while (charge < 50) {
        int pick = -1, seen = 0;
        double soon = 1e9, w = 0;
        for (int j = 0; j < L && seen < (strict ? 1 : Combo.CHOICE); j++) if ((used >> j & 1) == 0) { seen++; soon = min(soon, wait(list[j])); }
        for (int j = 0; j < L && pick < 0; j++) if ((used >> j & 1) == 0) {
          double x = wait(list[j]);
          if (x <= soon + Combo.PATIENCE) { pick = j; w = x; }
        }
        if (pick < 0) return false;
        int c = list[pick], n = plan[c].n;
        used |= 1 << pick;
        // Two chants at the same time at most.
        if (n > 1 && run1 > t && run2 > t) w = max(w, min(run1, run2) - t);
        pass(max(0, w) + (casts == 0 ? 0 : 10));
        double boost = (1 + charge * .006) * (surge > 0 ? 1.5 : 1);
        int ready = 0;
        for (int s : scenes) {
          sum[s] += damage[s][c] * boost;
          if (t < 300) early[s] += damage[s][c] * boost;
          // Distance gained adds up, but nobody gets more than eight seconds ahead.
          double from = max(ahead[s], t), to = min(t + 160, from + safety[s][c] * 20);
          if (to > from) safe[s] += to - from;
          ahead[s] = max(ahead[s], to);
          // Nobody is held twice.
          to = t + grip[s][c] * 20;
          if (to > until[s]) { held[s] += to - max(until[s], t); until[s] = to; }
          ready = max(ready, done[s][c]);
        }
        mana -= surge > 0 ? 2 * plan[c].price : plan[c].price;
        for (int s = 1; s < 7; s++) if (plan[c].cool[s] > 0) cd[s] = plan[c].cool[s];
        if (n > 1) { lock = 40; if (run1 <= t) run1 = t + ready; else run2 = t + ready; }
        end = max(end, t + ready);
        order[casts] = c;
        at[casts++] = t;
        charge += n;
      }
      time = end;
      for (int s : scenes) safe[s] = max(0, safe[s] - max(0, ahead[s] - end));
      return true;
    }

    public double time() { return time / 20; }
    public double rate(int s) { return (sum[s] + ULT * MOBS[s]) / (time + 300) * 20; }
    public double calm(int s) { return min(1, safe[s] / time); }
    public double guard(int s) { return calm(s); }
    public double held(int s) { return held[s] / (time + Fight.RITE); }
    public double early(int s) { return early[s]; }
  }

  static double value(Run r, int[] list, Fight.Goal goal) {
    double sum = 0;
    for (boolean after : goal.starts) {
      if (!r.go(list, after)) return -1;
      for (int s : goal.scenes) sum += goal.of(r, s);
    }
    return sum / goal.starts.length / goal.scenes.length;
  }

  /** Simulated annealing over lists of chants. */
  static int[] search(Fight.Goal goal, int[] pool, boolean strict, long seed, int steps) {
    var rnd = new SplittableRandom(seed);
    var run = new Run(goal.scenes, strict);
    var in = new BitSet();
    int[] now = new int[L];
    for (int j = 0; j < L; j++) { int c; do c = pool[rnd.nextInt(pool.length)]; while (in.get(c)); in.set(c); now[j] = c; }
    int[] best = now;
    double value = value(run, now, goal), top = value;
    for (int k = 0; k < steps; k++) {
      double heat = .03 * pow(.0004 / .03, (double) k / steps);
      int a = rnd.nextInt(L), b = rnd.nextInt(L), kind = rnd.nextInt(10), fresh = 0, gone = 0;
      int[] next = now.clone();
      if (kind < 5) {
        fresh = pool[rnd.nextInt(pool.length)];
        if (in.get(fresh)) continue;
        gone = next[a];
        next[a] = fresh;
      } else Fight.shuffle(next, a, b, kind < 8);
      double v = value(run, next, goal);
      if (v >= value || rnd.nextDouble() < exp((v - value) / heat)) {
        if (fresh != 0) { in.set(fresh); in.clear(gone); }
        now = next;
        value = v;
        if (v > top) { top = v; best = now; }
      }
    }
    return best;
  }
}
