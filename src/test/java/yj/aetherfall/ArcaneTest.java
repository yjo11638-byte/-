package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;
import static yj.aetherfall.ArcaneWorld.*;

import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;
import yj.aetherfall.ArcaneWorld.*;

class ArcaneTest {
  static final Vec3 ZERO = new Vec3(0, 1.5, 0), LOOK = new Vec3(0, 0, 1);
  static final UUID HERO = UUID.randomUUID(), MOB = UUID.randomUUID();
  final Grimoire g = new Grimoire(Grimoire.DEFAULT);
  /** The same rules without the strikes of the links, where only swords and slashes are counted. */
  final Grimoire bare = new Grimoire(Grimoire.DEFAULT + "\nlink.damage=0,0,0,0\n");

  final class Lab implements Space {
    final ArcaneWorld w;
    final Grimoire.Book b;
    Vec3 eye = ZERO, dir = LOOK, target = ZERO.add(0, 0, 14);
    double wall = 999, edge = 999, floor = -999, damage;
    int hits;
    final int[] births=new int[4];
    public void effect(Flash f) {
      if (f.kind()>=11 && f.kind()<=16) births[f.stage()]++;
    }
    boolean empty, engaged = true;

    Lab() {
      this(g);
    }

    Lab(Grimoire rules) {
      w = new ArcaneWorld(rules, this);
      b = rules.new Book();
      b.mode = true;
    }

    public Aim aim(UUID u) {
      return new Aim(eye, dir, dir, false);
    }

    public Vec3 sight(UUID u, double r) {
      double free = Math.min(r, Math.min(wall - eye.z - .01, eye.distanceTo(target)));
      return eye.add(dir.scale(Math.min(free, wall(eye, eye.add(dir.scale(r))) - .01)));
    }

    public boolean loaded(Vec3 p) {
      return p.z < edge;
    }

    public double wall(Vec3 a, Vec3 b) {
      double far = a.distanceTo(b);
      return Math.min(
          b.z >= wall && a.z < wall ? (wall - a.z) / (b.z - a.z) * far : Double.POSITIVE_INFINITY,
          b.y <= floor && a.y > floor
              ? (a.y - floor) / (a.y - b.y) * far
              : Double.POSITIVE_INFINITY);
    }

    public boolean safe(UUID u, Vec3 e) {
      return e.z + .3 < wall && e.y - 1.62 > floor - .001 && loaded(e);
    }

    public Vec3 gatePoint(UUID u, Vec3 e) { // as in the game: an aimed point is lifted off the floor
      if (safe(u, e)) return e;
      Vec3 up = new Vec3(e.x, floor + 1.621, e.z);
      return e.y > floor && safe(u, up) ? up : null;
    }

    public boolean open(Vec3 v, double d) {
      return true;
    }

    public boolean move(UUID u, Vec3 e, double rot) {
      eye = e;
      return true;
    }

    public boolean damage(UUID u, UUID v, double amount) {
      damage += amount;
      hits++;
      return true;
    }

    public Collection<Body> enemies(AABB area) {
      if (empty) return List.of();
      AABB box = around(target, 2);
      return box.intersects(area) ? List.of(new Body(MOB, box, 0, engaged)) : List.of();
    }

    public double pull(Body b, Vec3 dv) {
      target = target.add(dv);
      return dv.length();
    }

    public boolean pushed(Body b) {
      return false;
    }

    public boolean transport(Body b, Vec3 to, double rot) {
      target = to;
      return true;
    }

    public boolean engaged(UUID u) {
      return engaged;
    }

    Cast cast(String code) {
      assertEquals("", w.cast(HERO, b, code), code);
      return w.casts.getLast();
    }

    void run(int n) {
      while (n-- > 0) {
        b.tick();
        w.tick();
      }
    }
  }

  @Test
  void all() throws Exception {
    int n = 0, max = 0, full = 0, peak = 0;
    for (String line : GrimoireTest.vectors()) {
      String[] a = line.split("\t");
      String code = a[0];
      Lab t = new Lab();
      Cast c = t.cast(code);
      while (!t.w.casts.isEmpty() && t.w.now <= 205) {
        t.run(1);
        peak = Math.max(peak, t.w.shots.size());
        for (Shot s : t.w.shots) assertTrue(s.passes <= 3 && s.stopped <= 80);
      }
      assertTrue(t.w.now <= 200 && c.finished && t.w.shots.isEmpty(), code);
      for (int j = 0; j < c.plan.n; j++) assertTrue(c.counts[j] <= c.plan.cap[j], code);
      assertTrue(c.spawned <= 132 && c.activations <= 64, code);
      assertTrue(c.spawned <= Integer.parseInt(a[8]), code);
      assertTrue(t.b.charge <= c.reached && t.b.mana <= 100 && t.b.mana >= 0, code);
      max = Math.max(max, t.w.now);
      if (c.reached == code.length()) full++;
      t.run(245);
      assertTrue(t.w.fields.isEmpty() && t.w.frozen.isEmpty(), code);
      n++;
    }
    System.out.printf("ALL n=%d fully reached=%d max ticks=%d max live=%d%n", n, full, max, peak);
    assertEquals(1548, n);
    assertEquals(n, full); // no chant may end before its last step while its victim stands there
  }

  /** The gate after a field on the victim, or at arm's length, used to have both mouths in one place. */
  @Test
  void everyLinkGoesOn() {
    everyLink(false);
  }

  /** The same on the ground, where the caster looks down at a victim nearby. */
  @Test
  void everyLinkGoesOnOnTheGround() {
    everyLink(true);
  }

  void everyLink(boolean ground) {
    for (double far : new double[] {.4, 1, 1.6, 2, 2.6, 3.4, 5, 9, 14, 17})
      for (int k = 1; k <= 1554; k++) {
        String code = Grimoire.code(k);
        Lab t = new Lab();
        t.target = ZERO.add(0, ground ? -.6 : 0, far);
        if (ground) {
          t.floor = ZERO.y - 1.62;
          t.dir = t.target.subtract(t.eye).normalize();
        }
        if (code.equals("5") && far < 2.75) { // a lone gate that leads nowhere costs nothing
          if (!t.w.cast(HERO, t.b, code).isEmpty()) assertEquals(100, t.b.mana);
          continue;
        }
        Cast c = t.cast(code);
        for (int n = 0; n < 200 && !t.w.casts.isEmpty(); n++) {
          Vec3 to = t.target.subtract(t.eye); // the caster keeps looking at the victim
          if (to.length() > .01) t.dir = to.normalize();
          t.run(1);
        }
        assertEquals(code.length(), c.reached, code + " at " + far);
      }
    Lab t = new Lab();
    t.cast("25");
    t.run(9);
    Field hole = t.w.fields.get(0), gate = t.w.fields.get(1);
    assertEquals(5, gate.kind);
    assertEquals(2, gate.p.distanceTo(t.eye), .01); // from the caster
    assertTrue(gate.exit.distanceTo(hole.p) < .01); // to the singularity
    t = new Lab(); // aimed elsewhere, it still starts at the field and leads there
    t.cast("25");
    t.run(4);
    t.dir = new Vec3(1, 0, 0);
    t.run(5);
    gate = t.w.fields.get(1);
    assertTrue(gate.p.distanceTo(t.w.fields.get(0).p) < .01);
    assertTrue(gate.exit.x > 10);
    t = new Lab(bare); // swords leave the singularity at the caster's old place in a straight line
    t.cast("423");
    t.run(60);
    assertEquals(96, t.damage, .01);
  }

  @Test
  void dashFindsAWay() {
    Lab t = new Lab(); // into the ground: along it
    t.floor = ZERO.y - 1.62;
    t.dir = new Vec3(0, -.8, .6);
    t.cast("4");
    t.run(1);
    assertEquals(8, t.eye.z, .01);
    assertEquals(ZERO.y, t.eye.y, .01);
    t = new Lab(); // a lone dash into a wall costs nothing
    t.wall = .7;
    assertFalse(t.w.cast(HERO, t.b, "4").isEmpty());
    assertEquals(100, t.b.mana);
    t = new Lab(); // inside a chant it slips past
    t.wall = .7;
    Cast c = t.cast("24");
    t.run(20);
    assertEquals(2, c.reached);
    assertEquals(6, Math.abs(t.eye.x), 2.01);
    assertEquals(ZERO.z, t.eye.z, .01);
  }

  @Test
  void multiplication() {
    Lab t = new Lab(bare);
    Cast c = t.cast("3333");
    t.run(80);
    assertArrayEquals(new int[] {6, 18, 36, 72}, c.counts);
    assertEquals(643.2, t.damage, .01); // 16 * (6 + 18*.5 + 36*.3 + 72*.2): all four generations land.
    System.out.println("3333 generated=132 damage=" + t.damage + " hit batches=" + t.hits);
    assertEquals(4, t.b.charge);
    assertTrue(t.hits < 20);
    t = new Lab();
    c = t.cast("323");
    t.run(85);
    assertEquals(18, c.counts[2]);
    t = new Lab(bare);
    c = t.cast("6333");
    t.run(17);
    assertEquals(60, t.w.shots.size());
    assertEquals(0, t.damage);
    assertTrue(t.w.shots.stream().allMatch(s -> s.locked));
    double m = t.b.mana;
    int cd = t.b.cd[6];
    assertEquals("", t.w.cast(HERO, t.b, "6"));
    assertEquals(cd, t.b.cd[6]);
    assertEquals(m, t.b.mana);
    t.run(1);
    assertTrue(t.w.shots.stream().noneMatch(s -> s.locked));
    t.run(6);
    assertTrue(t.w.frozen.isEmpty());
    assertTrue(t.w.immune.containsKey(MOB));
    assertEquals(412.8, t.damage, .01);
  }

  /** The passage between two steps cuts what it runs through: once per link, not through walls. */
  @Test
  void links() {
    double[] sum = {0, 45, 110, 210};
    for (int k = 1; k <= 1554; k++) {
      String code = Grimoire.code(k);
      if (code.matches(".*[13].*")) continue;
      Lab t = new Lab();
      Cast c = t.cast(code);
      t.run(120);
      assertTrue(c.finished, code);
      // A field left behind by a dash strikes only who stands there. Everything else meets the victim.
      if (!code.contains("4")) assertEquals(sum[code.length() - 1], t.damage, .01, code);
      else assertTrue(t.damage <= sum[code.length() - 1] + .01, code);
      assertTrue(t.hits < code.length(), code);
    }
    Lab t = new Lab(); // the victim at arm's length: the singularity at the old place strikes it too
    t.target = ZERO.add(0, 0, 3);
    t.cast("42");
    t.run(20);
    assertEquals(45, t.damage, .01);
    t = new Lab(); // a wall between the passage and the victim
    t.wall = 11.5;
    t.cast("22");
    t.run(20);
    assertEquals(0, t.damage);
    t = new Lab(); // a strike earns nothing towards the ultimate, but the chant's own deeds still do
    t.cast("55");
    t.run(140);
    assertEquals(45, t.damage, .01);
    assertEquals(0, t.b.charge);
    t = new Lab();
    t.cast("31");
    t.run(60);
    assertEquals(2, t.b.charge);
    assertEquals(16 * 6 + 45 + 56 * .4 * 3, t.damage, .01);
  }

  @Test
  void exactCeiling() {
    Lab env = new Lab();
    var perfect = new Grimoire(Grimoire.DEFAULT + "\ns3.scatter=0,0,0,0\n");
    var w = new ArcaneWorld(perfect, env);
    var book = perfect.new Book();
    book.mode = true;
    assertEquals("", w.cast(HERO, book, "3333"));
    for (int j = 0; j < 80; j++) w.tick();
    assertEquals(643.2 + 45 + 65 + 100, env.damage, .001);
  }

  @Test
  void deployment() {
    Lab t = new Lab();
    t.empty = true;
    Cast c = t.cast("5555");
    t.run(26);
    assertEquals(1, t.w.fields.size());
    Field f = t.w.fields.getFirst();
    assertEquals(240, f.end - f.start);
    t = new Lab();
    c = t.cast("6666");
    t.run(26);
    assertEquals(80, t.w.fields.getFirst().end);
    t.run(54);
    assertTrue(t.w.frozen.containsKey(MOB));
    t.run(1);
    assertFalse(t.w.frozen.containsKey(MOB));
    t = new Lab();
    t.empty = true;
    c = t.cast("5454");
    t.run(26);
    assertEquals(4, c.reached);
    assertEquals(2, t.w.fields.stream().filter(k -> k.kind == 5).count());
    assertTrue(t.eye.z >= 25);
    t = new Lab();
    t.empty = true;
    c = t.cast("424");
    t.run(26);
    assertEquals(3, c.reached);
    assertEquals(14, t.eye.z, .01);
    assertEquals(ZERO, t.w.fields.stream().filter(k -> k.kind == 2).findFirst().get().p);
  }

  @Test
  void interruption() {
    Lab t = new Lab();
    t.wall = 2;
    t.cast("3333");
    t.run(4);
    assertEquals(0, t.b.charge);
    assertEquals(49.575 + 4 * g.regeneration, t.b.mana, .01);
    assertFalse(t.w.cast(HERO, t.b, "3").isEmpty());
    t = new Lab();
    t.wall = .49;
    assertFalse(t.w.cast(HERO, t.b, "4").isEmpty());
    assertEquals(100, t.b.mana);
    t = new Lab();
    t.wall = 3;
    t.cast("4");
    assertTrue(t.eye.z <= 2.7);
    t = new Lab();
    t.edge = 3;
    t.cast("33");
    t.run(12);
    assertEquals(0, t.damage);
    assertTrue(t.w.shots.isEmpty());
    t = new Lab();
    Cast c = t.cast("3333");
    t.run(4);
    t.w.cancel(HERO, true);
    t.run(40);
    assertTrue(t.damage > 0);
    assertEquals(1, c.reached);
    assertEquals(0, t.b.charge);
    assertTrue(t.b.mana < 30);
    t = new Lab();
    t.cast("6333");
    t.run(18);
    t.w.cancel(HERO, false);
    assertTrue(
        t.w.fields.isEmpty() && t.w.shots.isEmpty() && t.w.casts.isEmpty() && t.w.frozen.isEmpty());
  }

  @Test
  void sharedFields() {
    Lab t = new Lab();
    t.cast("6");
    var b = g.new Book();
    b.mode = true;
    UUID other = UUID.randomUUID();
    assertEquals("", t.w.cast(other, b, "3333"));
    t.run(20);
    assertEquals(6, t.w.shots.size());
    assertEquals(0, t.damage);
    t.run(23);
    assertEquals("", t.w.cast(UUID.randomUUID(), gBook(), "6"));
    t.run(2);
    assertTrue(t.w.frozen.isEmpty());
  }

  Grimoire.Book gBook() {
    var b = g.new Book();
    b.mode = true;
    return b;
  }

  @Test
  void hardStops() {
    Lab t = new Lab();
    t.empty = true;
    Cast g = t.cast("5");
    t.w.fields.clear();
    var f = t.w.new Field(g, 5, 0, ZERO.add(0, 0, 10.5), ZERO, LOOK, 120);
    t.w.fields.add(f);
    t.run(10);
    t.cast("3");
    int max = 0;
    for (int k = 0; k < 60; k++) {
      t.run(1);
      for (Shot s : t.w.shots) {
        assertTrue(s.passes <= 3);
        max = Math.max(max, s.passes);
      }
    }
    assertEquals(3, max);
    assertTrue(t.w.shots.isEmpty());
    t = new Lab();
    t.empty = true;
    Cast ice = t.cast("6");
    t.w.fields.clear();
    t.w.fields.add(t.w.new Field(ice, 6, 0, ZERO, ZERO, LOOK, 200));
    t.cast("3");
    t.run(80);
    assertTrue(t.w.shots.stream().allMatch(s -> s.stopped == 80 && s.locked));
    t.run(1);
    assertTrue(t.w.shots.stream().noneMatch(s -> s.locked));
    t.run(32); // 44 blocks at 2 per tick plus the release
    assertTrue(t.w.shots.isEmpty());
    assertEquals(0, t.b.charge);
  }

  @Test
  void echoAndImmunity() {
    Lab t = new Lab();
    t.cast("4");
    t.dir = LOOK;
    t.cast("3");
    assertEquals(12, t.w.shots.size());
    t.run(40);
    assertEquals(144, t.damage, .01);
    assertEquals(1, t.b.charge); // no danger, only the volley counts
    t = new Lab();
    t.cast("4");
    t.cast("33");
    assertEquals(6, t.w.shots.size());
    t = new Lab();
    t.engaged = false;
    t.cast("6333");
    t.run(70);
    assertEquals(0, t.b.charge);
    t = new Lab();
    t.cast("6");
    t.run(5);
    assertEquals(1, t.b.charge);
    var other = gBook();
    other.ignore = true;
    assertEquals("", t.w.cast(UUID.randomUUID(), other, "3"));
    t.run(20);
    assertTrue(t.damage > 0);
    assertEquals(1, other.charge);
  }

  @Test
  void noLateCreditOrRefundAbuse() {
    Lab t = new Lab();
    t.empty = true;
    t.cast("1332");
    t.run(16);
    assertEquals(224,t.b.cd[3]); // the 40-block slash is still travelling
    t.run(6);
    assertEquals(0, t.b.charge);
    assertEquals(38, t.b.cd[1]);
    // Miss at tick 17, halve remaining 223 / 183 ticks once, then advance five more.
    assertEquals(107, t.b.cd[3]);
    assertEquals(87, t.b.cd[2]);
    String old = t.w.cast(HERO, t.b, "1332");
    assertFalse(old.isEmpty());
    t.b.mode = false;
    assertFalse(t.w.cast(HERO, t.b, "4").isEmpty());
    t.b.mode = true;
    t.b.mana = 0;
    assertFalse(t.w.cast(HERO, t.b, "4").isEmpty());
    assertEquals(0, t.b.cd[4]);
    assertEquals(0, t.b.mana);
  }

  /** A chant that was paid for after the ultimate keeps the overload bonus to its end, others do not. */
  @Test
  void surge() {
    for (String code : new String[] {"1", "3", "213", "3333", "2563", "1354"}) {
      Lab usual = new Lab(), after = new Lab(), late = new Lab();
      after.b.surge();
      after.b.mana = 250;
      usual.cast(code);
      after.cast(code);
      after.b.surge = 0; // the state may end while the chant still runs
      late.cast(code);
      late.b.surge();
      usual.run(160);
      after.run(160);
      late.run(160);
      assertTrue(usual.damage > 0, code);
      assertEquals(usual.hits, after.hits, code);
      assertEquals(1.5 * usual.damage, after.damage, 1e-6, code);
      assertEquals(usual.damage, late.damage, 1e-6, code);
    }
  }

  /** Each long chant has one body, whose number of steps only grows and which ends by itself. */
  @Test
  void bodies() {
    for (int k = 1; k <= 1554; k++) {
      String code = Grimoire.code(k);
      Lab t = new Lab();
      t.cast(code);
      int seen = 0, most = 0;
      for (int j = 0; j < 400; j++) {
        assertTrue(t.w.bodies.size() <= 1, code);
        for (Cast c : t.w.bodies) {
          seen++;
          assertTrue(c.reached >= most && c.rest() > 0, code);
          assertEquals(k, c.whole(), code);
          assertTrue(Double.isFinite(c.heart.lengthSqr()) && Math.abs(c.way.length() - 1) < 1e-6, code);
          most = c.reached;
          // Where a dash is the last word, or a blow right after it, the body stands before the eyes of the caster.
          if (c.reached == code.length() && code.matches(".*(4|4[13])")) assertTrue(c.heart.subtract(t.eye).dot(t.dir) > 1.4, code);
        }
        t.run(1);
      }
      assertEquals(code.length() > 2, seen > 0, code);
      if (code.length() > 2) assertEquals(code.length(), most, code);
      assertTrue(t.w.bodies.isEmpty(), code);
    }
  }

  @Test
  void loop() {
    Lab t = new Lab();
    t.empty = true;
    var c = t.cast("5");
    Field f = t.w.fields.getFirst();
    f.exit = ZERO;
    t.run(9);
    t.cast("3");
    int max = 0;
    for (int j = 0; j < 60; j++) {
      t.run(1);
      for (Shot s : t.w.shots) max = Math.max(max, s.passes);
    }
    assertEquals(1, max);
    assertTrue(t.w.shots.isEmpty());
  }
}
