package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GrimoireTest {
  Grimoire g = new Grimoire(Grimoire.DEFAULT);

  @Test
  void trioUpgrade(@TempDir Path folder) throws Exception {
    var config=folder.resolve("mage_rules.properties");
    String original="rules.version=13\ns1.range=28\ns3.radius=0.25\ns2.radius=8.5\ns1.damage=91\ns6.range=27\n";
    Files.writeString(config,original);
    var updated=Grimoire.load(folder);
    assertEquals(18,updated.i("rules.version"));
    assertEquals(40,updated.d("s1.range"));
    assertEquals(.9,updated.d("s3.radius"));
    assertEquals(8.5,updated.d("s2.radius"));
    assertEquals(91,updated.d("s1.damage"));
    assertEquals(27,updated.d("s6.range"));
    assertEquals(original,Files.readString(folder.resolve("mage_rules.old1.properties")));
    assertEquals(updated.wire,Grimoire.load(folder).wire);
    assertFalse(Files.exists(folder.resolve("mage_rules.old2.properties")));
  }

  /** The wider spells of v0.16 reach a server that still has the file of v0.14, and no damage changes. */
  @Test
  void widerFromFourteen(@TempDir Path folder) throws Exception {
    Path f=folder.resolve(Grimoire.FILE);
    String old=before("14","none");
    var was=new Grimoire(old);
    assertEquals(4.2,was.d("link.radius"));
    Files.writeString(f,old);
    var now=Grimoire.load(folder);
    assertEquals(g.wire,now.wire);
    for(String key:List.of("s1.halfWidth","s1.halfHeight","s2.radius","s3.radius","s6.radius","link.radius"))
      assertEquals(1.25,now.d(key)/was.d(key),.02,key);
    for(String line:now.wire.split("\n")) {
      String key=line.substring(0,line.indexOf('='));
      if(!key.matches("rules.version|s3.assist|s[13].speed|.*(radius|halfWidth|halfHeight)")) assertTrue(was.wire.contains(line+"\n"),line);
    }
    // Whoever had chosen a width of their own keeps it, even one that was the default long ago.
    Files.writeString(f,old.replace("s2.radius=7.5","s2.radius=6").replace("s1.range=40","s1.range=28"));
    assertEquals(6,Grimoire.load(folder).d("s2.radius"));
    assertEquals(28,Grimoire.load(folder).d("s1.range"));
  }

  /** The very file of v0.16 on a server: the aim of v0.18 and the two gimmicks arrive, no damage is lowered, choices stay. */
  @Test
  void aimAndWoundsFromSixteen(@TempDir Path folder) throws Exception {
    Path f=folder.resolve(Grimoire.FILE);
    String old;
    try(var in=GrimoireTest.class.getResourceAsStream("/mage_rules_16.properties")) { old=new String(in.readAllBytes()); }
    Files.writeString(f,old);
    var now=Grimoire.load(folder);
    assertEquals(g.wire,now.wire);
    assertEquals(old,Files.readString(folder.resolve("mage_rules.old1.properties")));
    var was=Grimoire.read(old);
    for(String line:g.wire.split("\n")) {
      String key=line.substring(0,line.indexOf('='));
      if(!was.containsKey(key)) assertTrue(key.matches("aim\\..*|weak\\..*|s1\\.climbs|s2\\.(burst|gather).*|s6\\.rewind.*"),key);
    }
    for(String key:List.of("s1.damage","s3.damage","link.damage","ultimate.damage","s1.cd","s2.cd","s3.cd","s6.cd","s1.mana","s2.mana","s3.mana","s6.mana"))
      if(was.containsKey(key)) assertArrayEquals(Grimoire.numbers(was.getProperty(key)),Grimoire.numbers(Grimoire.read(g.wire).getProperty(key)),key);
    Files.writeString(f,old.replace("s3.assist = 1.75","s3.assist = 0").replace("s1.speed = 2.0","s1.speed = 1.7"));
    assertEquals(0,Grimoire.load(folder).d("s3.assist"));
    assertEquals(1.7,Grimoire.load(folder).d("s1.speed"));
    // A server may switch every one of the new effects off.
    var off=new Grimoire(Grimoire.DEFAULT+"\ns2.burst=0\ns2.burstPer=0\ns6.rewind=0\nweak.mul=1\ns1.climbs=0\naim.lead=0\n");
    assertEquals(0,off.d("s6.rewind"));
    for(String bad:List.of("weak.mul=99","s6.rewind=-1","s2.burstMost=11")) assertThrows(IllegalArgumentException.class,()->new Grimoire(bad),bad);
  }

  @Test
  void trioTuningOnServerAndClient() {
    var custom=new Grimoire("growth.kill=0\ngrowth.eliteKill=7\ns3.assist=0\ns1.halfHeight=1.10\n");
    var synced=new Grimoire(custom.wire);
    assertEquals(0,synced.i("growth.kill"));
    assertEquals(7,synced.i("growth.eliteKill"));
    assertEquals(0,synced.d("s3.assist"));
    assertEquals(1.1,synced.d("s1.halfHeight"));
    assertThrows(IllegalArgumentException.class,()->new Grimoire("growth.kill=-1"));
    assertThrows(IllegalArgumentException.class,()->new Grimoire("s3.assist=99"));
    assertThrows(IllegalArgumentException.class,()->new Grimoire("s3.radius=NaN"));
  }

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
    // The multiplier applies to the entire chant even above starter capacity.
    for (int k = 1; k <= 1554; k++) {
      var plan = g.new Plan(Grimoire.code(k));
      int now = g.price(plan.price, true, 100);
      assertEquals(2 * plan.price, now, plan.code);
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
    assertEquals(18, Grimoire.load(dir).i("rules.version"));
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
