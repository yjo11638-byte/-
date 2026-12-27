package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import org.junit.jupiter.api.Test;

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
}
