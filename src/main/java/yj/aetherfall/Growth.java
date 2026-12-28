package yj.aetherfall;

import java.io.*;
import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Server-owned point ledger. The six tracks have no game-level ceiling. */
final class Growth {
  enum Stat {
    spirit("정신력"), power("주문력"), haste("주문 가속"),
    echo("잔향"), transfer("전이"), seal("각인");
    final String title;
    Stat(String title) { this.title = title; }
  }
  private final Grimoire rules;
  private final EnumMap<Stat, BigInteger> points = new EnumMap<>(Stat.class);
  BigInteger free = BigInteger.ZERO;
  double mana, regen, power = 1, haste = 1, ratio, seal, stored;
  private BigInteger repeats = BigInteger.ZERO;
  private int percent;

  Growth(Grimoire rules) { this.rules = rules; }
  BigInteger get(Stat s) { return points.getOrDefault(s, BigInteger.ZERO); }

  boolean invest(Stat s, BigInteger n) {
    if (n.signum() <= 0 || free.compareTo(n) < 0) return false;
    free = free.subtract(n);
    points.merge(s, n, BigInteger::add);
    update();
    return true;
  }

  void refund() {
    points.values().forEach(n -> free = free.add(n));
    points.clear();
    update();
  }

  private double value(Stat s, String key) {
    return Math.min(Double.MAX_VALUE / 1024, get(s).doubleValue() * rules.d("growth." + key));
  }

  private void update() {
    mana = value(Stat.spirit, "spiritMana");
    regen = value(Stat.spirit, "spiritRegen");
    power = 1 + value(Stat.power, "spellPower");
    haste = 1 + value(Stat.haste, "haste");
    var qr = get(Stat.echo).divideAndRemainder(BigInteger.valueOf(100));
    repeats = qr[0];
    percent = qr[1].intValueExact();
    double half = rules.d("growth.transferHalf");
    ratio = 1 - half / (get(Stat.transfer).doubleValue() + half);
    seal = get(Stat.seal).signum() == 0 ? 0 : rules.d("growth.sealBase") + value(Stat.seal, "sealPower");
  }

  BigInteger echoes(int roll) { return roll < percent ? repeats.add(BigInteger.ONE) : repeats; }
  BigInteger echoes() { return echoes(ThreadLocalRandom.current().nextInt(100)); }

  String describe() {
    StringJoiner j = new StringJoiner("  ");
    for (Stat s : Stat.values()) j.add(s.title + " " + get(s));
    return String.format(Locale.ROOT,
        "§6마법사 · 남은 전용 포인트 %s§r\n%s\n마나 +%.4g · 초당 +%.4g · 주문력 ×%.4g · 회복 ×%.4g\n잔향 %s회 + %d%% · 전이 %.2f%% · 저장 %.4g · 각인 %.4g",
        free, j, mana, regen, power, haste, repeats, percent, 100 * ratio, stored, seal);
  }

  private static void writeNumber(DataOutputStream out, BigInteger n) throws IOException {
    byte[] bytes = n.toByteArray();
    out.writeInt(bytes.length);
    out.write(bytes);
  }

  private static BigInteger readNumber(DataInputStream in) throws IOException {
    int size = in.readInt();
    if (size < 1 || size > in.available()) throw new IOException("Invalid mage rank");
    return new BigInteger(1, in.readNBytes(size));
  }

  void save(DataOutputStream out) throws IOException {
    writeNumber(out, free);
    for (Stat s : Stat.values()) writeNumber(out, get(s));
    out.writeDouble(stored);
  }

  void load(DataInputStream in) throws IOException {
    free = readNumber(in);
    for (Stat s : Stat.values()) points.put(s, readNumber(in));
    stored = in.readDouble();
    if (stored < 0 || !Double.isFinite(stored)) throw new IOException("Bad transfer value");
    update();
  }
}
