package yj.aetherfall;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Immutable rules shared with the HUD. No external list of combos on the gameplay path. */
final class Grimoire {
  static final String FILE = "mage_rules.properties";
  static final String[] NAME = {"", "차원절개", "특이점", "천체병장", "허수보행", "차원문", "시간동결", "창세 이전"};
  static final String DEFAULT;
  /** v0.4 defaults that v0.5 replaced. An installed file that still holds one of them moves on. */
  static final Map<String, Map<String, String>> BEFORE =
      Map.of(
          "", // v0.4 wrote no number
          Map.of(
              "chant.lockoutTicks", "20",
              "s1.damage", "24",
              "s1.pierceDecay", "0.7",
              "s1.branchDamage", "0.6",
              "s3.damage", "10",
              "s3.genDamage", "1.0, 0.8, 0.65, 0.5"),
          "5", // v0.5 to v0.10
          Map.of(
              "rules.version", "5",
              "s3.genDamage", "1.0, 0.5, 0.4, 0.285",
              "ultimate.damage", "550"),
          "11", // v0.11
          Map.of("rules.version", "11"),
          "12", Map.of("rules.version", "12", "surge.damageMul", "2"),
          "13", Map.of("rules.version", "13"),
          "14", // v0.14 and v0.15: the reach was the same as now, the width was not
          Map.ofEntries(
              Map.entry("rules.version", "14"), Map.entry("s3.assist", "1.4"),
              Map.entry("s1.range", "40"), Map.entry("s2.range", "25"), Map.entry("s3.range", "44"),
              Map.entry("s5.range", "36"), Map.entry("s6.range", "24"),
              Map.entry("s1.halfWidth", "2.35"), Map.entry("s1.halfHeight", "0.85"), Map.entry("s2.radius", "7.5"),
              Map.entry("s3.radius", "0.72"), Map.entry("s6.radius", "6.25"), Map.entry("link.radius", "4.2")),
          "16", Map.of("rules.version", "16", "s3.assist", "1.75"));

  /** What every release before v0.14 had, and the speeds up to v0.16. */
  static final Map<String,String> AIM_DEFAULTS = Map.ofEntries(
      Map.entry("s1.speed","2.0"), Map.entry("s3.speed","1.5"),
      Map.entry("s1.range","28"), Map.entry("s1.halfWidth","1.5"),
      Map.entry("s2.range","18"), Map.entry("s2.radius","6"),
      Map.entry("s3.range","32"), Map.entry("s3.radius","0.25"), Map.entry("s5.range","28"),
      Map.entry("s6.range","16"), Map.entry("s6.radius","5"), Map.entry("link.radius","3.6"));

  static {
    try (var in = Grimoire.class.getResourceAsStream("/" + FILE)) {
      DEFAULT = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** What item tooltips and the guide quote. The client replaces it with the server's rules. */
  static volatile Grimoire shown = new Grimoire(DEFAULT);

  private final Map<String, double[]> values = new TreeMap<>();
  final String wire;
  final int maximum, required;
  final double regeneration;

  Grimoire(String text) {
    Properties p = read(DEFAULT), actual = read(text);
    StringBuilder b = new StringBuilder();
    for (String key : new TreeSet<>(p.stringPropertyNames())) {
      String val = actual.getProperty(key, p.getProperty(key)).trim();
      double[] array = numbers(val);
      if (array.length != p.getProperty(key).split(",").length)
        throw new IllegalArgumentException(key);
      for (double d : array) {
        if (!Double.isFinite(d)
            || d < 0
            || d > 100000
            || d == 0
                && !key.matches(
                    "resist.*|mage.*|growth.kill|growth.eliteKill|s3.assist|surge.seconds|s2.burst.*|s6.rewind|s1.climbs|aim.lead|.*(damage|mana|cd|refund|lead|regenPerSec|regenPerWis|perInt|scatter|Penalty)"))
          throw new IllegalArgumentException(key);
      }
      values.put(key, array);
      b.append(key).append('=').append(val).append('\n');
    }
    wire = b.toString();
    maximum = i("mana.max");
    required = i("ultimate.required");
    regeneration = d("mana.regenPerSec") / 20;
    int product = 1, sum = 0;
    for (int k = 0; k < 4; k++) {
      double mult = v("s3.mult", k);
      if (mult > 72 || mult != (int) mult) throw new IllegalArgumentException("s3.mult");
      product *= (int) mult;
      sum += product;
    }
    if (sum > 512
        || required < 1
        || maximum < 1
        || i("limit.projectiles") > 512
        || i("limit.chants") > 4
        || i("limit.fields") > 4
        || d("chant.refund") > 1
        || i("s1.maxBranch") > 8
        || i("s5.maxPass") > 8
        || d("s3.assist") > 5
        || d("s1.halfWidth") > 12 || d("s1.halfHeight") > 8 || d("s3.radius") > 6
        || d("s2.radius") > 32
        || d("s6.radius") > 32
        || d("s5.range") > 128
        || d("s1.speed") > 16
        || d("s3.speed") > 16
        || d("resist.magic") > 1
        || d("mage.healthPenalty") >= 1
        || d("mage.armourPenalty") > 1
        || d("surge.seconds") > 600
        || d("surge.manaMul") > 10
        || d("surge.damageMul") > 10
        || d("surge.cooldownMul") > 10
        || d("weak.mul") < 1 || d("weak.mul") > 10
        || d("s2.burstMost") > 10 || d("s6.rewind") > 10 || d("s2.gatherPull") > 10
        || d("aim.leap") > 32 || d("aim.lead") > 16
        || wire.length() > 8192) throw new IllegalArgumentException("Unsafe mage settings");
    for (var kv : values.entrySet())
      for (double x : kv.getValue()) {
        String key = kv.getKey();
        if ((key.endsWith("Ticks") || key.matches(".*(Period|Hits|Branch|Pass)|limit\\..*"))
                && x < 1
            || key.startsWith("resist.") && !key.equals("resist.magic") && x > 1
            || key.startsWith("power.") && x > 100
            || (key.endsWith(".range") || key.endsWith(".dist")) && x > 128)
          throw new IllegalArgumentException(key);
      }
  }

  static Properties read(String s) {
    try {
      Properties p = new Properties();
      p.load(new StringReader(s));
      return p;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static Grimoire load(Path config) {
    try {
      Path f = config.resolve(FILE);
      if (!Files.exists(f)) {
        Files.createDirectories(config);
        Files.writeString(f, DEFAULT, StandardOpenOption.CREATE_NEW);
      }
      String text = Files.readString(f), next = upgrade(text);
      Grimoire g = new Grimoire(next);
      if (!next.equals(text)) save(f, next);
      return g;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Keeps a copy of the previous file. A file that cannot be written does not stop the server. */
  private static void save(Path f, String text) {
    try {
      if (!Files.isWritable(f)) throw new AccessDeniedException(f.getFileName().toString());
      Path old = null;
      for (int n = 1; old == null; n++)
        try {
          old = Files.copy(f, f.resolveSibling("mage_rules.old" + n + ".properties"));
        } catch (FileAlreadyExistsException taken) {
          // An earlier copy stays untouched.
        }
      Files.writeString(f, text);
      System.out.println("[Mage] " + FILE + " updated, previous file kept as " + old.getFileName());
    } catch (IOException e) {
      System.err.println("[Mage] " + FILE + " could not be updated, new values apply until restart: " + e);
    }
  }

  /** Brings a file from an older release to the current defaults and keeps what its owner changed. */
  static String upgrade(String text) {
    Properties now = read(DEFAULT), mine = read(text);
    Map<String, String> before = BEFORE.get(mine.getProperty("rules.version", "").trim());
    if (before == null) return text;
    StringBuilder b = new StringBuilder();
    for (String line : DEFAULT.split("\\R")) {
      int cut = line.startsWith("#") ? -1 : line.indexOf('=');
      String key = cut < 0 ? "" : line.substring(0, cut).trim(), val = mine.getProperty(key);
      if (val != null
          && !same(val, now.getProperty(key))
          && !same(val, before.getOrDefault(key, AIM_DEFAULTS.getOrDefault(key, now.getProperty(key)))))
        line = key + " = " + val.trim();
      b.append(line).append('\n');
    }
    return b.toString();
  }

  private static boolean same(String a, String b) {
    try {
      return Arrays.equals(numbers(a), numbers(b));
    } catch (NumberFormatException e) {
      return false;
    }
  }

  static double[] numbers(String s) {
    return Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray();
  }

  /** Weapon rank as shown to players, for example ×1.12. */
  static String rank(int tier) {
    return "×" + new java.math.BigDecimal("" + shown.v("power.tier", tier - 1)).stripTrailingZeros().toPlainString();
  }

  /** Share of the written damage that a caster really deals. Grows like the other jobs' weapons. */
  double power(int level, int intelligence, int tier) {
    return v("power.level", Math.clamp(level, 1, values.get("power.level").length) - 1)
        * (1 + d("power.perInt") * Math.max(0, intelligence))
        * v("power.tier", Math.clamp(tier, 1, values.get("power.tier").length) - 1);
  }

  /**
   * The mana for something of this usual price, inside or outside of the state after the ultimate.
   */
  int price(int usual, boolean surge, double capacity) {
    if (!surge) return usual;
    return Math.max(usual, (int) Math.ceil(usual * d("surge.manaMul") - 1e-9));
  }

  /** The words of the guide for what a singularity, a stillness and both of them do besides. Empty where a server does without. */
  String collapse() {
    double least = d("s2.burst"), most = Math.min(d("s2.burstMost"), least + 60 * d("s2.burstPer"));
    if (most <= 0) return "";
    return "붕괴  2 안에서 준 피해의 " + (percent(least).equals(percent(most)) ? "" : percent(least).replace("%", "") + "~") + percent(most) + "가 닫힐 때 폭발";
  }

  String rewind() {
    return d("s6.rewind") <= 0 ? "" : "되감기  6으로 멈춘 동안 준 피해의 " + percent(d("s6.rewind")) + "가 한 번 더";
  }

  String weakness() {
    if (d("weak.mul") <= 1 || i("weak.ticks") <= 0) return "";
    double s = i("weak.ticks") / 20.;
    return "취약  2나 6에 걸린 적은 " + (s == Math.rint(s) ? "" + (int) s : "" + s) + "초간 받는 피해 +" + percent(d("weak.mul") - 1);
  }

  private static String percent(double share) { return Math.round(100 * share) + "%"; }

  /** What the state after the ultimate does, in a few words. */
  String surge() {
    return "마나 " + times("surge.manaMul") + " · 피해 " + times("surge.damageMul") + " · 회복 속도 ×" + java.math.BigDecimal.valueOf(1 / d("surge.cooldownMul")).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
  }

  private String times(String key) {
    return "×" + new java.math.BigDecimal("" + d(key)).stripTrailingZeros().toPlainString();
  }

  double d(String key) {
    return values.get(key)[0];
  }

  int i(String key) {
    return (int) Math.round(d(key));
  }

  double v(String key, int n) {
    return values.get(key)[n];
  }

  static boolean valid(String code) {
    if (code == null || code.isEmpty() || code.length() > 4) return false;
    for (int n = 0; n < code.length(); n++)
      if (code.charAt(n) < '1' || code.charAt(n) > '6') return false;
    return true;
  }

  static int index(String code) {
    int k = 0;
    for (int j = 0; j < code.length(); j++) k = 6 * k + code.charAt(j) - '0';
    return k;
  }

  static String code(int index) {
    String s = "";
    while (index > 0) {
      index--;
      s = (1 + index % 6) + s;
      index /= 6;
    }
    return s;
  }

  final class Plan {
    final String code;
    final int[] skill = new int[4], ordinal = new int[4], cool = new int[7], cap = new int[4];
    final boolean[] split = new boolean[4];
    final double[] costs = new double[4];
    final int n, price;
    /** Share of the usual price that was really paid. */
    double rate = 1;

    Plan(String input) {
      if (!valid(input)) throw new IllegalArgumentException("chant");
      code = input;
      n = code.length();
      int[] count = new int[7];
      double sum = 0;
      int swords = 1;
      for (int k = 0; k < n; k++) {
        int s = skill[k] = code.charAt(k) - '0', ord = ordinal[k] = count[s]++;
        cool[s] = (int) Math.round(20 * d("s" + s + ".cd") * v("chant.cdStackMul", ord));
        split[k] = s == 1 && k > 0 && (skill[k - 1] == 3 || split[k - 1]);
        if (s == 3) swords *= (int) v("s3.mult", ord);
        cap[k] = s == 3 ? swords : split[k] ? i("s1.maxBranch") : 1;
        double load =
            switch (s) {
              case 3 -> v("s3.genCost", ord);
              case 1 -> split[k] ? 1 + d("s1.branchCost") * (cap[k] - 1) : 1;
              case 4 -> 1;
              default -> v("repeat.deployCost", ord);
            };
        sum += costs[k] = d("s" + s + ".mana") * v("chant.stageCostMul", k) * load;
      }
      price = (int) Math.ceil(sum - 1e-9);
    }
  }

  /** All times are server ticks. Cycle prevents a lingering gate scoring into the next ultimate. */
  final class Book {
    double mana = maximum, power = 1, bonus;
    int charge, cycle, lock, evade;
    long earned;
    boolean mode, ignore;
    final BitSet used = new BitSet(1555);
    final int[] cd = new int[7], total = new int[7];
    final int[] stamp = new int[7];
    int serial;
    /** Ticks that are left of the state after the ultimate. */
    int surge;

    final Growth growth = new Growth(Grimoire.this);
    final double[] progress = new double[7]; // index zero tracks the chant interval
    int ultimateCd, ultimateTotal;

    void surge() {
      surge = (int) Math.round(20 * d("surge.seconds"));
    }

    double capacity() { return maximum + growth.mana; }
    double regen() { return regeneration + bonus + growth.regen / 20; }

    // Keep the debt in original ticks. Only elapsed time can retire it.
    int recover(int s, int debt, double speed) {
      if (debt <= 0) return 0;
      double paid = progress[s] + speed;
      int whole = (int) Math.floor(paid + 1e-9);
      progress[s] = whole >= debt ? 0 : Math.max(0, paid - whole);
      return Math.max(0, debt - whole);
    }

    int remaining(int s, int debt) {
      double normal = growth.haste, fast = normal / d("surge.cooldownMul");
      double due = Math.max(0, debt - progress[s]);
      double during = Math.min(surge, due / fast);
      return due == 0 ? 0 : Math.max(1, (int)Math.ceil(during + Math.max(0, due - during * fast) / normal - 1e-9));
    }

    double boost() {
      return (1 + Math.min(50, charge) * .006) * (surge > 0 ? d("surge.damageMul") : 1);
    }

    /** The mana that a chant takes now. */
    int price(Plan q) {
      return Grimoire.this.price(q.price, surge > 0, capacity());
    }

    void tick() {
      double speed = growth.haste / (surge > 0 ? d("surge.cooldownMul") : 1);
      lock = recover(0, lock, speed);
      for (int i = 1; i <= 6; i++) cd[i] = recover(i, cd[i], speed);
      if (ultimateCd > 0) ultimateCd--;
      if (surge > 0) surge--;
      mana = Math.min(capacity(), mana + regen());
      if (evade > 0) evade--;
    }

    String reject(Plan q, int running) {
      if (!mode) return "전투 모드가 꺼져 있습니다";
      if (q.n > 1 && lock > 0) return "영창 간격 · " + Math.ceil(remaining(0, lock) / 2.) / 10 + "초";
      if (q.n > 1 && running >= i("limit.chants")) return "동시 영창 한도";
      for (int s = 1; s <= 6; s++)
        if (q.cool[s] > 0 && cd[s] > 0) return NAME[s] + " · " + Math.ceil(remaining(s, cd[s]) / 2.) / 10 + "초";
      if (mana + 1e-7 < price(q)) return "마나 부족 · " + price(q) + " 필요";
      return "";
    }

    int pay(Plan q) {
      serial++;
      int cost = price(q);
      q.rate = (double) cost / Math.max(1, q.price);
      mana = Math.max(0, mana - cost);
      if (q.n > 1) { lock = i("chant.lockoutTicks"); progress[0] = 0; }
      for (int s = 1; s <= 6; s++)
        if (q.cool[s] > 0) {
          stamp[s] = serial;
          total[s] = cd[s] = q.cool[s];
          progress[s] = 0;
        }
      return serial;
    }

    double refund(Plan q, int reached, int ticket) {
      double amount = 0;
      boolean[] done = new boolean[7];
      for (int k = 0; k < q.n; k++) {
        int s = q.skill[k];
        if (k >= reached) {
          amount += q.costs[k] * d("chant.refund") * q.rate;
          if (!done[s] && stamp[s] == ticket)
            cd[s] = (int) Math.ceil(cd[s] * (1 - d("chant.refund")));
        }
        done[s] = true;
      }
      mana = Math.min(capacity(), mana + amount);
      return amount;
    }

    int credit(String code, int reached, boolean useful, int fromCycle) {
      if (!useful
          || reached <= 0
          || fromCycle != cycle
          || used.get(index(code))
          || charge >= required) return 0;
      used.set(index(code));
      int grant = Math.min(required - charge, Math.min(code.length(), reached));
      charge += grant;
      return grant;
    }

    void consume() {
      charge = 0;
      used.clear();
      cycle++;
    }
  }
}
