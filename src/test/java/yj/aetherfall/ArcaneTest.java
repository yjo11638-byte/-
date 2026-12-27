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

  final class Lab implements Space {
    final ArcaneWorld w = new ArcaneWorld(g, this);
    final Grimoire.Book b = g.new Book();
    Vec3 eye = ZERO, dir = LOOK, target = ZERO.add(0, 0, 14);
    double wall = 999, edge = 999, damage;
    int hits;
    boolean empty, engaged = true;

    Lab() {
      b.mode = true;
    }

    public Aim aim(UUID u) {
      return new Aim(eye, dir, dir, false);
    }

    public Vec3 sight(UUID u, double r) {
      return eye.add(dir.scale(Math.min(r, Math.min(wall - eye.z - .01, eye.distanceTo(target)))));
    }

    public boolean loaded(Vec3 p) {
      return p.z < edge;
    }

    public double wall(Vec3 a, Vec3 b) {
      return b.z >= wall && a.z < wall
          ? (wall - a.z) / (b.z - a.z) * a.distanceTo(b)
          : Double.POSITIVE_INFINITY;
    }

    public boolean safe(UUID u, Vec3 e) {
      return e.z + .3 < wall && loaded(e);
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
  }

  @Test
  void multiplication() {
    Lab t = new Lab();
    Cast c = t.cast("3333");
    t.run(80);
    assertArrayEquals(new int[] {6, 18, 36, 72}, c.counts);
    assertEquals(773, t.damage, .01); // 132 spawned; 5 last-generation shots spread beyond this box
    System.out.println("3333 generated=132 damage=" + t.damage + " hit batches=" + t.hits);
    assertEquals(4, t.b.charge);
    assertTrue(t.hits < 20);
    t = new Lab();
    c = t.cast("323");
    t.run(85);
    assertEquals(18, c.counts[2]);
    t = new Lab();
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
    assertEquals(438, t.damage, .01);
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
    assertEquals(798, env.damage, .001);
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
    var f = t.w.new Field(g, 5, 0, ZERO.add(0, 0, 7.5), ZERO, LOOK, 120);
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
    t.run(25);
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
    assertEquals(90, t.damage, .01);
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
    assertEquals(0, t.b.charge);
    assertEquals(44, t.b.cd[1]);
    // Miss at tick 14, halve remaining 226 / 186 ticks once, then advance two more.
    assertEquals(111, t.b.cd[3]);
    assertEquals(91, t.b.cd[2]);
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
