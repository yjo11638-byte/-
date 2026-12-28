package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GrimoireTest {
  Grimoire g = new Grimoire(Grimoire.DEFAULT);

  static String[] vectors() throws IOException {
    try (var in = GrimoireTest.class.getResourceAsStream("/expected.tsv")) {
      return new String(in.readAllBytes()).split("\\R");
    }
  }

  @Test
  void reference() throws Exception {
    int n = 6;
    for (String row : vectors()) {
      String[] a = row.split("\t");
      var q = g.new Plan(a[0]);
      assertEquals(++n, Grimoire.index(q.code));
      assertEquals(q.code, Grimoire.code(n));
      assertEquals(Integer.parseInt(a[1]), q.price, q.code);
      for (int k = 1; k <= 6; k++) assertEquals(Integer.parseInt(a[k + 1]), q.cool[k], q.code);
    }
    assertEquals(1554, n);
    System.out.println("ORACLE 1548 ordered plans, prices and 9288 cooldowns matched");
  }

  @Test
  void ledger() {
    var b = g.new Book();
    b.mode = true;
    for (int i = 0; i < 500; i++) b.credit("3333", 4, true, 0);
    assertEquals(4, b.charge);
    for (int i = 0; i < 500; i++) for (int k = 1; k <= 6; k++) b.credit("" + k, 1, true, 0);
    assertEquals(10, b.charge);
    assertEquals(0, b.credit("6333", 2, false, 0));
    assertEquals(2, b.credit("6333", 2, true, 0));
    assertEquals(0, b.credit("6333", 4, true, 0));
    assertEquals(4, b.credit("3363", 4, true, 0));
    for (int i = 7; i < 70; i++) b.credit(Grimoire.code(i), 2, true, 0);
    assertEquals(50, b.charge);
    b.consume();
    assertEquals(0, b.credit("5454", 4, true, 0));
    assertEquals(4, b.credit("3333", 4, true, 1));
    var q = g.new Plan("3333");
    int t = b.pay(q);
    assertEquals(12, b.mana);
    assertEquals(37.575, b.refund(q, 1, t), .001);
    assertEquals(400, b.cd[3]);
    assertFalse(b.reject(g.new Plan("3"), 0).isEmpty());
    assertFalse(b.reject(g.new Plan("11"), 1).isEmpty());
    assertTrue(b.reject(g.new Plan("1"), 1).isEmpty());
    for (int i = 0; i < 400; i++) b.tick();
    assertEquals(100, b.mana);
    assertTrue(b.reject(q, 0).isEmpty());
    var q2 = g.new Plan("1332");
    b.refund(q2, 1, b.pay(q2));
    assertEquals(60, b.cd[1]);
    assertEquals(120, b.cd[3]);
    assertEquals(100, b.cd[2]);
    for (String s : new String[] {"", "7", "12345", "11x", "00"})
      assertThrows(IllegalArgumentException.class, () -> g.new Plan(s));
  }

  @Test
  void growth() {
    assertEquals(.24, g.power(1, 0, 1), 1e-9);
    assertEquals(1, g.power(13, 10, 3), .001);
    for (int lv = 2; lv <= 13; lv++) {
      int now = Math.min(10, 5 * (lv - 1)), before = Math.min(10, 5 * (lv - 2));
      assertTrue(g.power(lv, now, tier(lv)) > g.power(lv - 1, before, tier(lv - 1)), "Lv." + lv);
      assertTrue(g.power(lv, 5, 1) > g.power(lv, 4, 1));
    }
    assertEquals(g.power(13, 10, 3), g.power(99, 10, 9));
    assertEquals(g.power(1, 0, 1), g.power(0, -3, 0));
    var b = g.new Book();
    b.mana = 0;
    b.bonus = 10 * g.d("mana.regenPerWis") / 20;
    for (int i = 0; i < 100; i++) b.tick();
    assertEquals(40, b.mana, .001); // 8 per second with 10 wisdom
  }

  /** Fifty points buy the life of any boss of the caster's level. Only the last one stays on its feet. */
  @Test
  void ultimateFellsItsEqual() {
    int[] hp = {220, 240, 340, 360, 300, 380, 300, 330, 340, 450, 420, 650, 460, 500, 600, 560, 620, 1000};
    int[] lv = {4, 5, 7, 9, 6, 8, 6, 7, 8, 9, 10, 12, 10, 11, 12, 12, 13, 13};
    for (int b = 0; b < 18; b++) {
      double share = g.d("ultimate.damage") * g.power(lv[b], 10, tier(lv[b])) / hp[b];
      if (b == 17) assertTrue(share > .85 && share < .95, "final boss " + share);
      else assertTrue(share > 1.2 && share < 1.65, "boss " + (b + 1) + " " + share);
    }
  }

  /** After the ultimate: twice the mana, +50% damage, double recovery, for fifteen seconds. */
  @Test
  void surge() {
    var b = g.new Book();
    b.mode = true;
    var q = g.new Plan("213");
    assertEquals(q.price, b.price(q));
    assertEquals(1, b.boost());
    b.cd[4] = b.total[4] = 91;
    b.surge();
    assertEquals(300, b.surge);
    assertEquals(91, b.cd[4]);
    assertEquals(46, b.remaining(4, b.cd[4])); // what still waits is ready sooner
    assertEquals(1.5, b.boost());
    assertEquals(2 * q.price, b.price(q));
    b.mana = 2 * q.price - 1;
    assertTrue(b.reject(q, 0).contains(2 * q.price + " 필요"));
    b.mana = 100;
    int ticket = b.pay(q);
    assertEquals(100 - 2 * q.price, b.mana);
    for (int k = 1; k <= 3; k++) assertEquals(q.cool[k] / 2, b.remaining(k,b.cd[k]));
    // What comes back is a share of what was paid.
    var c = g.new Book();
    var p = g.new Plan("213");
    double usual = c.refund(p, 1, c.pay(p));
    assertEquals(2 * usual, b.refund(q, 1, ticket), 1e-9);
    // No chant asks for more than a full bar, and none becomes cheaper. A larger bar pays the double price.
    for (int k = 1; k <= 1554; k++) {
      var plan = g.new Plan(Grimoire.code(k));
      int now = g.price(plan.price, true, 100);
      assertTrue(now >= plan.price && now <= 100 && (now == 100 || now == 2 * plan.price), plan.code);
      assertEquals(2 * plan.price, g.price(plan.price, true, 1000), plan.code);
      assertEquals(plan.price, g.price(plan.price, false, 1000), plan.code);
    }
    for (int k = 0; k < 299; k++) b.tick();
    assertEquals(1.5, b.boost());
    b.tick();
    assertEquals(1, b.boost());
    assertEquals(q.price, b.price(q));
    b.cd[1] = 0;
    b.pay(g.new Plan("1"));
    assertEquals(60, b.cd[1]);
    assertEquals("마나 ×2 · 피해 ×1.5 · 회복 속도 ×2", g.surge());
    // A server can do without it.
    var off = new Grimoire("rules.version=12\nsurge.seconds=0\n").new Book();
    off.surge();
    assertEquals(1, off.boost());
    assertEquals(0, off.surge);
  }

  static int tier(int level) {
    return level >= Paths.LEVEL[3] ? 3 : level >= Paths.LEVEL[2] ? 2 : 1;
  }

  @Test
  void upgrade(@TempDir Path dir) throws Exception {
    Path f = dir.resolve(Grimoire.FILE);
    Grimoire.load(dir);
    assertEquals(Grimoire.DEFAULT, Files.readString(f));
    // A v0.4 file: old defaults move on, the owner's own values stay.
    String old = before("", "rules|power|link").replaceAll("(?m)^(ultimate\\.damage|mana\\.regenPerWis).*\\R", "");
    Files.writeString(f, old);
    assertEquals(24, new Grimoire(old).d("s1.damage"));
    assertEquals(g.wire, Grimoire.load(dir).wire);
    assertEquals(old, Files.readString(dir.resolve("mage_rules.old1.properties")));
    String mine = old.replace("s1.damage=24", "s1.damage=30").replace("s2.cd = 10.0", "s2.cd = 8");
    Files.writeString(f, mine);
    var kept = Grimoire.load(dir);
    assertEquals(30, kept.d("s1.damage"));
    assertEquals(8, kept.d("s2.cd"));
    assertEquals(16, kept.d("s3.damage"));
    assertEquals(40, kept.i("chant.lockoutTicks"));
    assertEquals(old, Files.readString(dir.resolve("mage_rules.old1.properties")));
    assertEquals(mine, Files.readString(dir.resolve("mage_rules.old2.properties")));
    // Once upgraded, the file is the owner's again, even if a value equals an old default.
    String now = Files.readString(f).replace("s3.damage = 16", "s3.damage = 10");
    Files.writeString(f, now);
    assertEquals(10, Grimoire.load(dir).d("s3.damage"));
    assertEquals(now, Files.readString(f));
    assertTrue(Files.notExists(dir.resolve("mage_rules.old3.properties")));
    // A file that cannot be replaced still gives the current rules.
    Files.writeString(f, old);
    assertTrue(f.toFile().setReadOnly());
    assertEquals(g.wire, Grimoire.load(dir).wire);
    assertEquals(old, Files.readString(f));
    assertTrue(Files.notExists(dir.resolve("mage_rules.old3.properties")));
    assertTrue(f.toFile().setWritable(true));
    // A broken file is reported and left alone.
    Files.writeString(f, old.replace("s1.damage=24", "s1.damage=oops"));
    assertThrows(IllegalArgumentException.class, () -> Grimoire.load(dir));
    assertTrue(Files.notExists(dir.resolve("mage_rules.old3.properties")));
  }

  /** What an earlier release wrote: its own defaults, without the sections that came later. */
  static String before(String version, String later) {
    String s = Grimoire.DEFAULT.replaceAll("(?m)^(" + later + ")\\..*\\R", "");
    for (var e : Grimoire.BEFORE.get(version).entrySet())
      s = s.replaceAll("(?m)^" + e.getKey().replace(".", "\\.") + " ?= ?.*$", e.getKey() + "=" + e.getValue());
    return s;
  }

  @Test
  void upgradeFromFive(@TempDir Path dir) throws Exception {
    Path f = dir.resolve(Grimoire.FILE);
    String old = before("5", "link");
    Files.writeString(f, old);
    var was = new Grimoire(old);
    assertEquals(550, was.d("ultimate.damage"));
    assertEquals(.285, was.v("s3.genDamage", 3));
    assertEquals(g.wire, Grimoire.load(dir).wire);
    assertEquals(old, Files.readString(dir.resolve("mage_rules.old1.properties")));
    assertEquals(13, Grimoire.load(dir).i("rules.version"));
    // Whoever chose another value keeps it. The strikes of the links are new to every file.
    Files.writeString(f, old.replace("ultimate.damage=550", "ultimate.damage=300").replace("s1.damage = 56", "s1.damage = 70"));
    var kept = Grimoire.load(dir);
    assertEquals(300, kept.d("ultimate.damage"));
    assertEquals(70, kept.d("s1.damage"));
    assertEquals(.2, kept.v("s3.genDamage", 3));
    assertEquals(100, kept.v("link.damage", 3));
    String now = Files.readString(f);
    Grimoire.load(dir);
    assertEquals(now, Files.readString(f));
    assertTrue(Files.notExists(dir.resolve("mage_rules.old3.properties")));
  }
}
