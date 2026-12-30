package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;
import static yj.aetherfall.ArcaneWorld.*;

import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;
import yj.aetherfall.ArcaneWorld.*;

/** The rules of v0.18: whom a chant is meant for, weakness, the second blow of a stillness and the collapse of a singularity. */
class WoundTest {
  static final UUID HERO = UUID.randomUUID();
  final Grimoire g = new Grimoire(Grimoire.DEFAULT);
  /** Without the strikes of the links, so that the damage tells how many blades have struck. */
  final Grimoire bare = new Grimoire(Grimoire.DEFAULT + "\nlink.damage=0,0,0,0\n");

  static final class Mob {
    final UUID id = UUID.randomUUID();
    Vec3 feet, step = Vec3.ZERO;
    double health, taken, back;
    int returned;

    Mob(double x, double y, double z, double health) {
      feet = new Vec3(x, y, z);
      this.health = health;
    }

    Body body() { return new Body(id, new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.95, feet.z + .3), 0, true); }
  }

  /** Flat ground at height 0, which may rise somewhere along z, a mage at its edge and any number of enemies. */
  final class Pit implements Space {
    final ArcaneWorld w;
    final Grimoire.Book b;
    final List<Mob> mobs = new ArrayList<>();
    final List<Flash> seen = new ArrayList<>();
    Vec3 eye = new Vec3(0, 1.62, 0), look = new Vec3(0, 0, 1);
    double stepAt = 1e9, stepUp;

    Pit(Mob... all) { this(bare, all); }

    Pit(Grimoire rules, Mob... all) {
      w = new ArcaneWorld(rules, this);
      b = rules.new Book();
      b.mode = true;
      mobs.addAll(List.of(all));
    }

    void at(double x, double y, double z) { look = new Vec3(x, y, z).subtract(eye).normalize(); }

    Cast cast(String code) {
      assertEquals("", w.cast(HERO, b, code), code);
      return w.casts.getLast();
    }

    void run(int ticks) {
      for (int k = 0; k < ticks; k++) {
        for (Mob m : mobs) if (!w.frozen.containsKey(m.id)) m.feet = m.feet.add(m.step);
        w.tick();
        b.tick();
      }
    }

    /** A blow of anybody: a comrade, an arrow, the mage. */
    void hurt(Mob m, double amount) {
      double lost = Math.min(m.health, amount);
      m.health -= lost;
      m.taken += amount;
      w.wounded(m.id, lost);
    }

    /** Blows of one tick come in one piece, so the blades are counted by what they have done. */
    double blades(Mob m) { return m.taken / g.d("s3.damage"); }

    long flashes(int kind) { return seen.stream().filter(f -> f.kind() == kind).count(); }
    Mob mob(UUID id) { return mobs.stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow(); }
    double ground(double z) { return z >= stepAt ? stepUp : 0; }

    public void effect(Flash f) { seen.add(f); }
    public Aim aim(UUID u) { return new Aim(eye, look, look, false); }
    public Vec3 sight(UUID u, double r) { return eye.add(look.scale(Math.min(r, wall(eye, eye.add(look.scale(r))) - .01))); }
    public boolean loaded(Vec3 p) { return true; }

    public double wall(Vec3 a, Vec3 to) {
      double far = a.distanceTo(to);
      for (double t = 0; t <= far; t += .02) {
        Vec3 p = a.lerp(to, far == 0 ? 0 : t / far);
        if (p.y < ground(p.z)) return t;
      }
      return Double.POSITIVE_INFINITY;
    }

    public boolean safe(UUID u, Vec3 e) { return e.y - 1.62 >= ground(e.z) - .001; }
    public boolean open(Vec3 v, double d) { return true; }
    public boolean move(UUID u, Vec3 e, double rot) { eye = e; return true; }

    public boolean damage(UUID u, UUID v, double amount) {
      hurt(mob(v), amount * w.frailty(v));
      return true;
    }

    public boolean burst(Cast c, UUID v, double lost, int skill) {
      Mob m = mob(v);
      m.back += lost;
      m.returned++;
      m.health -= lost;
      return true;
    }

    public double life(Cast c, Body body) { return mob(body.id()).health; }
    public Vec3 drift(Body body) { return mob(body.id()).step; }
    public Collection<Body> enemies(AABB area) { return mobs.stream().filter(m -> m.health > 0).map(Mob::body).filter(x -> x.box().intersects(area)).toList(); }
    public double pull(Body body, Vec3 dv) { mob(body.id()).feet = mob(body.id()).feet.add(dv.x, 0, dv.z); return dv.length(); }
    public boolean pushed(Body body) { return false; }
    public boolean transport(Body body, Vec3 to, double rot) { return false; }
    public boolean engaged(UUID u) { return true; }
  }

  // ---- the collapse

  @Test
  void collapse() {
    Mob a = new Mob(0, 0, 12, 1000), near = new Mob(3, 0, 14, 1000), far = new Mob(-4, 0, 11, 1000), outside = new Mob(0, 0, 40, 1000);
    Pit t = new Pit(a, near, far, outside);
    t.at(0, 1, 12);
    Cast c = t.cast("2");
    t.run(20);
    assertEquals(3, t.w.fields.getFirst().caught.size());
    t.hurt(a, 30);
    t.hurt(near, 20); // no matter who strikes, and no matter whom
    t.hurt(outside, 500); // this one was never inside
    assertEquals(50, t.w.fields.getFirst().swallowed, 1e-9);
    assertTrue(t.w.fields.getFirst().weight() > 0);
    t.run(80);
    assertTrue(t.w.fields.isEmpty());
    double all = 50 * (g.d("s2.burst") + 2 * g.d("s2.burstPer"));
    for (Mob m : List.of(a, near, far)) {
      assertEquals(all / 3, m.back, 1e-9);
      assertEquals(1, m.returned);
    }
    assertEquals(0, outside.back);
    assertEquals(1, t.flashes(38));
    assertFalse(c.dead);
    // It draws everybody into its middle before it breaks.
    assertTrue(near.feet.distanceTo(a.feet) < 1.5, "" + near.feet.distanceTo(a.feet));
  }

  @Test
  void collapseShare() {
    Pit t = new Pit();
    assertEquals(.40, t.w.share(1), 1e-9);
    assertEquals(.42, t.w.share(2), 1e-9);
    assertEquals(.58, t.w.share(10), 1e-9);
    assertEquals(.60, t.w.share(11), 1e-9);
    assertEquals(.60, t.w.share(300), 1e-9);
  }

  /** Nothing swallowed, nothing given back. A mage who has fallen gives nothing back either. */
  @Test
  void collapseOfNothing() {
    Mob m = new Mob(0, 0, 12, 1000);
    Pit t = new Pit(m);
    t.at(0, 1, 12);
    t.cast("2");
    t.run(100);
    assertEquals(0, m.returned);
    assertEquals(0, t.flashes(38));
    t = new Pit(m);
    t.at(0, 1, 12);
    t.cast("2");
    t.run(20);
    t.hurt(m, 100);
    t.w.cancel(HERO, false);
    t.run(100);
    assertEquals(0, m.returned);
  }

  /** What comes back is not swallowed by another singularity, nor remembered by a stillness. */
  @Test
  void neverTwice() {
    Mob m = new Mob(0, 0, 12, 10000);
    Pit t = new Pit(m);
    t.at(0, 1, 12);
    Cast c = t.cast("2");
    t.run(10);
    Field first = t.w.fields.getFirst();
    t.hurt(m, 100);
    Field late = t.w.new Field(c, 2, 0, first.p, first.p, t.look, 200), still = t.w.new Field(c, 6, 0, first.p, first.p, t.look, 60);
    t.w.fields.add(late);
    t.w.fields.add(still);
    while (t.w.fields.contains(first)) t.run(1);
    assertEquals(40, m.back, 1e-9);
    assertEquals(0, late.swallowed, 1e-9);
    assertEquals(0, t.w.wounds.get(m.id).lost, 1e-9);
  }

  // ---- the second blow

  @Test
  void rewind() {
    Mob m = new Mob(0, 0, 12, 1000), calm = new Mob(2, 0, 12, 1000);
    Pit t = new Pit(m, calm);
    t.at(0, 1, 12);
    t.cast("6");
    while (t.w.wounds.isEmpty()) t.run(1);
    t.hurt(m, 40);
    int end = t.w.fields.getFirst().end;
    while (t.w.now < end + 10) t.run(1);
    assertFalse(t.w.frozen.containsKey(m.id));
    t.hurt(m, 10); // time goes on again, but the clock still counts
    while (t.w.now < end + g.i("s6.rewindTicks")) { assertEquals(0, m.returned); t.run(1); }
    t.run(1);
    assertEquals(25, m.back, 1e-9);
    assertEquals(1, m.returned);
    assertEquals(0, calm.returned);
    assertEquals(1, t.flashes(39));
    t.hurt(m, 100);
    t.run(100);
    assertEquals(1, m.returned);
    assertTrue(t.w.wounds.isEmpty());
  }

  /** An enemy that cannot be stopped again so soon is not stopped, but its wounds count and it is weakened. */
  @Test
  void rewindWithoutStillness() {
    Mob m = new Mob(0, 0, 12, 1000);
    Pit t = new Pit(m);
    t.at(0, 1, 12);
    t.w.immune.put(m.id, 10000);
    t.cast("6");
    t.run(15);
    assertFalse(t.w.frozen.containsKey(m.id));
    t.hurt(m, 60);
    assertEquals(g.d("weak.mul"), t.w.frailty(m.id));
    t.run(100);
    assertEquals(30, m.back, 1e-9);
  }

  /** The damage of a friend counts like the mage's own, and the mage's own chant takes part by itself. */
  @Test
  void rewindOfAChant() {
    Mob m = new Mob(0, 0, 12, 1e6);
    Pit t = new Pit(m);
    t.at(0, 1, 12);
    t.cast("6311");
    double before = m.health;
    t.run(150);
    double dealt = before - m.health - m.back;
    assertTrue(m.back > .3 * dealt && m.back < .5 * dealt + 1e-6, m.back + " of " + dealt);
  }

  // ---- weakness

  @Test
  void weakness() {
    Mob m = new Mob(0, 0, 12, 1000), free = new Mob(0, 0, 45, 1000);
    Pit t = new Pit(m, free);
    assertEquals(1, t.w.frailty(m.id));
    t.at(0, 1, 12);
    t.cast("2");
    t.run(15);
    assertEquals(1.15, t.w.frailty(m.id));
    assertEquals(1, t.w.frailty(free.id));
    int since = t.w.weak.get(m.id).since();
    while (!t.w.fields.isEmpty()) t.run(1);
    int until = t.w.weak.get(m.id).until();
    assertEquals(since, t.w.weak.get(m.id).since()); // it is one weakness from the first moment to the last
    assertEquals(120, until - t.w.now, 2);
    while (t.w.now < until - 1) t.run(1);
    assertEquals(1.15, t.w.frailty(m.id));
    t.run(2);
    assertEquals(1, t.w.frailty(m.id));
    assertTrue(t.w.weak.isEmpty());
  }

  /** A server can do without any of the three. Then there is nothing to be seen of them either. */
  @Test
  void switchedOff() {
    String off = "\nweak.mul=1\ns6.rewind=0\ns2.burst=0\ns2.burstPer=0\ns2.burstMost=0\n";
    for (String code : List.of("2", "6")) {
      Mob m = new Mob(0, 0, 12, 1000);
      Pit t = new Pit(new Grimoire(Grimoire.DEFAULT + off), m);
      t.at(0, 1, 12);
      t.cast(code);
      t.run(20);
      t.hurt(m, 100);
      assertEquals(1, t.w.frailty(m.id));
      assertTrue(t.w.weak.isEmpty() && t.w.wounds.isEmpty());
      assertEquals(0, t.w.fields.getFirst().weight());
      t.run(120);
      assertEquals(0, m.returned);
      assertEquals(0, t.flashes(38) + t.flashes(39));
    }
  }

  // ---- whom a chant is meant for

  /** The first blow fells the enemy. The swords after it go to whoever stands beside it. */
  @Test
  void neighbour() {
    Mob weak = new Mob(0, 0, 12, 1), next = new Mob(5, 0, 13, 1e6);
    Pit t = new Pit(weak, next);
    t.at(0, 1, 12);
    t.cast("13");
    t.run(60);
    assertTrue(weak.health <= 0);
    assertEquals(6, t.blades(next), 1e-9);
  }

  /** Nobody is near any more: the swords go where the mage looks by then. */
  @Test
  void lookedAt() {
    Mob weak = new Mob(0, 0, 10, 1), next = new Mob(12, 0, 16, 1e6), behind = new Mob(-3, 0, -9, 1e6);
    Pit t = new Pit(weak, next, behind);
    t.at(0, 1, 10);
    t.cast("13");
    while (weak.health > 0) t.run(1);
    t.at(12, 1, 16);
    t.run(60);
    assertEquals(6, t.blades(next), 1e-9);
    assertEquals(0, behind.taken);
  }

  /** Nobody gets more blades than it takes, as long as others still stand. */
  @Test
  void shared() {
    double blade = g.d("s3.damage");
    Mob[] m = {new Mob(0, 0, 12, 2 * blade - 1), new Mob(1.6, 0, 12.6, 2 * blade - 1), new Mob(-1.6, 0, 12.6, 2 * blade - 1)};
    Pit t = new Pit(m);
    t.at(0, 1, 12);
    t.cast("3");
    t.run(40);
    for (Mob k : m) assertTrue(k.health <= 0, k.health + " left of " + (2 * blade - 1));
  }

  /** A blade looks once when it sets out. It leads a runner, and it never turns in flight. */
  @Test
  void noHoming() {
    Mob m = new Mob(-3, 0, 16, 1e6);
    m.step = new Vec3(.22, 0, 0);
    Pit t = new Pit(m);
    t.at(-3, 1, 16);
    t.cast("3");
    Map<Integer, Vec3> way = new HashMap<>();
    boolean turned = false;
    for (int k = 0; k < 40; k++) {
      t.run(1);
      if (k == 9) { m.step = new Vec3(-.4, 0, 0); turned = true; } // it runs back: whatever flies now may miss
      for (Shot s : t.w.shots) if (s.aimed) {
        Vec3 was = way.putIfAbsent(s.id, s.dir);
        if (was != null) assertEquals(0, was.distanceTo(s.dir), 1e-9);
      }
    }
    assertTrue(turned && !way.isEmpty());
    // A runner that keeps its way is struck by all of them.
    m = new Mob(-3, 0, 16, 1e6);
    m.step = new Vec3(.22, 0, 0);
    t = new Pit(m);
    t.at(-3, 1, 16);
    t.cast("3");
    t.run(40);
    assertEquals(6, t.blades(m), 1e-9);
  }

  /** A hand that is a little unsteady still hits, one that looks elsewhere does not. */
  @Test
  void unsteadyHand() {
    for (String code : List.of("1", "3")) for (double degrees : new double[] {4, -4, 20, -20}) {
      Mob m = new Mob(0, 0, 14, 1e6);
      Pit t = new Pit(m);
      t.at(14 * Math.tan(Math.toRadians(degrees)), 1, 14);
      t.cast(code);
      t.run(50);
      assertEquals(Math.abs(degrees) < 10, m.taken > 0, code + " " + degrees);
    }
  }

  /** A cut runs up a step of one block and is stopped by a cliff. */
  @Test
  void overAStep() {
    for (double up : new double[] {1, 5}) {
      Mob m = new Mob(0, up, 14, 1e6);
      Pit t = new Pit(m);
      t.stepAt = 8;
      t.stepUp = up;
      t.look = new Vec3(0, -.05, 1).normalize();
      t.cast("1");
      t.run(40);
      assertEquals(up == 1, m.taken > 0, "step " + up);
    }
  }
}
