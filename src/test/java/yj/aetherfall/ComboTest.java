package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;
import java.util.*;
import org.junit.jupiter.api.Test;

class ComboTest {
  final Grimoire g = new Grimoire(Grimoire.DEFAULT);

  static int[] back(Grimoire.Book b) {
    int[] cd = new int[8];
    for (int s = 1; s < 7; s++) cd[s] = b.remaining(s, b.cd[s]);
    return cd;
  }

  int next(Grimoire.Plan[] path, Grimoire.Book b, BitSet done, int shown) {
    return Combo.next(g, path, done, 0, b.mana, b.capacity(), b.regen(), back(b), b.surge, shown);
  }

  /** A mage with this many points in each of the six stats. */
  ArcaneTest.Lab lab(int points) {
    var t = new ArcaneTest().new Lab();
    if (points == 0) return t;
    t.b.growth.free = BigInteger.valueOf(6L * points);
    for (var s : Growth.Stat.values()) assertTrue(t.b.growth.invest(s, BigInteger.valueOf(points)));
    t.b.mana = t.b.capacity();
    return t;
  }

  static int running(ArcaneTest.Lab t) {
    return (int) t.w.casts.stream().filter(c -> !c.dead && !c.echo && c.plan.n > 1).count();
  }

  @Test void entries() {
    assertEquals(11, Combo.WAYS.length); // one for every key from 1 to 0, and the minus after them
    var different = new HashSet<String>();
    for (int k = 0; k < Combo.WAYS.length; k++) assertTrue(different.add(Combo.key(k)));
    for (var way : Combo.WAYS) {
      assertTrue(different.add(way.name()) && different.add(way.use()) && different.add(way.route()), way.name());
      assertTrue(way.round() || different.add(way.grown()), way.name());
      for (double capacity : new double[] {100, 300}) {
        var seen = new HashSet<String>();
        int points = 0;
        for (var p : way.plans(g, capacity)) {
          assertTrue(seen.add(p.code), way.name() + " " + p.code);
          assertTrue(p.price <= capacity, way.name() + " " + p.code);
          points += p.n;
        }
        if (way.round()) { // short enough to know it by heart, and it neither moves the mage nor needs a second place
          assertTrue(seen.size() >= 3 && seen.size() <= 4 && points <= 12, way.route());
          assertTrue(way.route().matches("[1236 ]+"), way.route());
        } else assertTrue(points >= g.required + 15, way.name() + " " + points);
      }
    }
    assertTrue(Combo.WAYS[10].round());
    assertEquals(1, Arrays.stream(Combo.WAYS).filter(Combo.Way::round).count());
    for (String route : List.of(Combo.WAYS[7].route(), Combo.WAYS[7].grown())) assertFalse(route.matches(".*[45].*"), "stays where it is");
    for (String route : List.of(Combo.WAYS[8].route(), Combo.WAYS[8].grown())) assertTrue(route.matches("([135][^4 ]* ?)+"), "begins with a spell that reaches far");
  }

  /** The mana tells the display which of the two orders fits. */
  @Test void grownMages() {
    for (int points : new int[] {0, 25, 49, 50, 100, 1000}) {
      double capacity = lab(points).b.capacity();
      for (var way : Combo.WAYS) {
        String shown = String.join(" ", Arrays.stream(way.plans(g, capacity)).map(p -> p.code).toList());
        assertEquals(points < 50 ? way.route() : way.grown(), shown, way.name() + " with " + points);
      }
    }
  }

  /** Does what is shown and nothing else, from an empty track to the ultimate and once more in the state after it. */
  @Test void leadToTheUltimate() {
    for (int points : new int[] {0, 50, 100}) for (var way : Combo.WAYS) {
      if (way.round()) continue;
      var t = lab(points);
      var path = way.plans(g, t.b.capacity());
      for (int round = 0; round < 2; round++) {
        var sent = new BitSet();
        var log = new ArrayList<String>();
        int shown = -1, tick = 0, held = 0;
        for (; tick < 3000 && t.b.charge < g.required; tick++) {
          var done = (BitSet) t.b.used.clone();
          done.or(sent);
          int was = shown;
          shown = next(path, t.b, done, shown);
          assertTrue(shown >= 0, way.name() + " " + log);
          // It gives way to another one only while it cannot be cast for more than two seconds yet, never while somebody types it.
          if (was >= 0 && was != shown && !done.get(Grimoire.index(path[was].code))) {
            double[] w = {Combo.wait(g, path[was], t.b.mana, t.b.capacity(), t.b.regen(), back(t.b), t.b.surge), Combo.wait(g, path[shown], t.b.mana, t.b.capacity(), t.b.regen(), back(t.b), t.b.surge)};
            if (points == 0) System.out.printf("COMBO %s: %s in %.0f ticks gives way to %s in %.0f, mana %.0f, charge %d after %s%n", way.name(), path[was].code, w[0], path[shown].code, w[1], t.b.mana, t.b.charge, log);
            assertTrue(w[0] > Combo.PATIENCE + w[1], "changed while it was shown: " + log);
          }
          var plan = path[shown];
          double wait = Combo.wait(g, plan, t.b.mana, t.b.capacity(), t.b.regen(), back(t.b), t.b.surge);
          int running = running(t);
          String no = t.b.reject(plan, running);
          if (wait <= 0 && t.b.lock == 0 && running < 2) {
            assertEquals("", no, plan.code);
            t.cast(plan.code);
            sent.set(Grimoire.index(plan.code));
            log.add(plan.code);
          } else if (wait > 1.5) assertNotEquals("", no, plan.code + " could have been cast already");
          if (wait <= 0 && t.b.lock == 0 && running >= 2) held++;
          t.eye = ArcaneTest.ZERO; // walks back after every dash
          t.target = ArcaneTest.ZERO.add(0, 0, 14 + 2.5 * Math.sin(tick * .09)); // an enemy that will not stand still
          t.run(1);
        }
        System.out.println("COMBO " + points + " " + way.name() + (round == 0 ? "" : ", after the ultimate") + " " + tick / 20. + " s " + log + (held > 0 ? ", waited " + held / 20. + " s for one of two chants to end" : ""));
        assertEquals(g.required, t.b.charge, way.name() + " " + log);
        assertTrue(tick < (points < 100 ? 2400 : 1200), way.name() + " " + tick + " ticks " + log);
        t.run(100);
        t.b.consume();
        t.b.mana = t.b.capacity();
        t.b.surge();
      }
    }
  }

  /** Two minutes of the round: it never stops, every chant of it has its turn, and they come in their order. */
  @Test void goesRound() {
    for (int points : new int[] {0, 100}) goesRound(points);
  }

  private void goesRound(int points) {
    var way = Combo.WAYS[10];
    var t = lab(points);
    var path = way.plans(g, t.b.capacity());
    var none = new BitSet();
    int[] times = new int[path.length];
    int shown = -1, from = 0, last = 0, longest = 0, skipped = 0, casts = 0;
    for (int tick = 0; tick < 2400; tick++) {
      shown = Combo.next(g, path, none, from, t.b.mana, t.b.capacity(), t.b.regen(), back(t.b), t.b.surge, shown);
      assertTrue(shown >= 0);
      if (t.b.lock == 0 && t.b.reject(path[shown], running(t)).isEmpty()) {
        t.cast(path[shown].code);
        times[shown]++;
        casts++;
        skipped += (shown - from + path.length) % path.length;
        from = (shown + 1) % path.length;
        shown = -1;
        longest = Math.max(longest, tick - last);
        last = tick;
      }
      t.target = ArcaneTest.ZERO.add(0, 0, 12 + 2 * Math.sin(tick * .09));
      t.run(1);
    }
    System.out.println("COMBO " + points + " " + way.name() + " " + casts + " chants in 120 s, " + Arrays.toString(times) + ", skipped " + skipped + ", longest pause " + longest / 20. + " s");
    for (int n : times) assertTrue(n >= casts / path.length / 2, Arrays.toString(times));
    assertTrue(longest <= 160, longest + " ticks");
    assertTrue(casts >= 24, casts + " chants");
  }

  @Test void patience() {
    var path = Combo.WAYS[0].plans(g, 100);
    var b = g.new Book();
    var none = new BitSet();
    assertEquals(0, next(path, b, none, -1));
    // The skills of the first one are away for long: another one is shown, and it stays.
    int far = -1;
    for (int s = 2; s < 7; s++) if (path[0].cool[s] > 0) far = s;
    b.cd[far] = 200;
    int other = next(path, b, none, -1);
    assertNotEquals(0, other);
    assertEquals(0, path[other].cool[far]);
    b.cd[far] = 30;
    assertEquals(other, next(path, b, none, other));
    assertEquals(0, next(path, b, none, -1)); // a short wait is worth it
    // What has scored is not shown again.
    none.set(Grimoire.index(path[0].code));
    assertNotEquals(0, next(path, b, none, -1));
    for (var p : path) none.set(Grimoire.index(p.code));
    assertEquals(-1, next(path, b, none, -1));
  }

  @Test void dearerAfterTheUltimate() {
    var b = g.new Book();
    b.surge = 300;
    for (var way : Combo.WAYS) for (var p : way.plans(g, 100)) {
      double w = Combo.wait(g, p, 100, 100, b.regen(), back(b), b.surge);
      if (2 * p.price > 100) assertEquals(300, w, 1e-9, p.code); else assertEquals(0, w, 1e-9, p.code);
    }
    assertEquals(Double.POSITIVE_INFINITY, Combo.wait(g, g.new Plan("3333"), 80, 80, 1, new int[8], 0));
  }
}
