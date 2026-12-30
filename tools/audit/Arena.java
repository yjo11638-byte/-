package yj.aetherfall;

import java.util.*;
import net.minecraft.world.phys.*;
import static yj.aetherfall.ArcaneWorld.*;
import static java.lang.Math.*;

/**
 * A fight without the game: the real rules of the chants against enemies that keep walking up to the
 * mage. Used to measure what a chant is worth, in damage and in time that enemies cannot strike.
 */
final class Arena implements Space {
  /** What every chant has dealt. */ final Map<Object, Double> share = new IdentityHashMap<>();
  static final Grimoire rules = new Grimoire(Reach.text());
  static final UUID HERO = new UUID(1, 0);
  static final String[] SCENE = {"boss", "pack", "crowd", "far"};
  final ArcaneWorld w = new ArcaneWorld(rules, this);
  final Grimoire.Book book = rules.new Book();
  final Body[] mobs;
  final double[] hp, speed, girth;
  final int scene;
  Vec3 eye = new Vec3(0, 1.62, 0);
  /** Ticks in which an enemy could strike the mage, added up over all enemies. */
  double threat;
  /** Ticks in which an enemy cannot go where it wants, because of a singularity or of the stillness, added up the same way. */
  double held;
  /** Share of an enemy's attacks that reach sixteen blocks: archers, and what a boss throws. */
  static double archers = Double.parseDouble(System.getProperty("archers", "1"));
  double[] far;
  /** wise: away from them, and towards them when they are far. */
  static final String DASH = System.getProperty("dash", "back");
  static final double WISE = Double.parseDouble(System.getProperty("wise", "14"));
  final Vec3[] drift;
  double dealt;
  int ticks;
  /** Damage that each of them can still take, for a hunt. Without it nobody ever falls. */
  double[] left;
  /** A hand like a real one: it aims where the enemy was some ticks ago, and a few degrees beside it. */
  static final double SLOPPY = Double.parseDouble(System.getProperty("sloppy", "0")), LAG = Double.parseDouble(System.getProperty("lag", "0"));
  double sway = SLOPPY, late = LAG;
  final SplittableRandom hand = new SplittableRandom(77);
  final ArrayDeque<Vec3[]> past = new ArrayDeque<>();
  double slip;
  /** While this lasts the mage looks past the enemies. */
  int astray;

  Arena(int scene) {
    this.scene = scene;
    int n = new int[] {1, 11, 19, 6, Hunt.MOST}[scene];
    mobs = new Body[n];
    drift = new Vec3[n];
    Arrays.fill(drift, Vec3.ZERO);
    hp = new double[n];
    speed = new double[n];
    far = new double[n];
    girth = new double[n];
    if (scene == 4) { left = new double[n]; for (int j = 0; j < n; j++) add(j, 0, 400 + 9 * j, 0, .45, .11); }
    else if (scene == 0) add(0, 0, 9, .60, 1.1, .15);
    else if (scene == 1) {
      double[][] at = {{0,12},{2.8,12},{-2.7,11.5},{1.5,15.6},{-1.8,8.2},{-.8,5.2},{4.2,14},{-5,12},{3.3,9},{0,18},{-4,8}};
      for (int j = 0; j < n; j++) add(j, at[j][0], at[j][1], 0, .45, .11 + .004 * (j % 5));
    } else if (scene == 3) { // too far for a singularity, and they stay there
      double[][] at = {{0,35},{-4,34.5},{4.5,36},{-7,36},{7.5,35},{1.5,38}};
      for (int j = 0; j < n; j++) add(j, at[j][0], at[j][1], 0, .45, .07 + .006 * (j % 4));
    } else {
      add(0, 0, 8, 0, .62, .12);
      for (int j = 1; j < n; j++) {
        double angle = j * 2.39996322973, r = 1.5 + j % 5 * .9;
        add(j, cos(angle) * r, 8 + sin(angle) * r, .45 * (j % 3 == 0 ? 1 : 0), .32, .11 + .004 * (j % 5));
      }
    }
    book.mode = true;
    grow(book);
  }

  /** Points in each of the six stats of the mage, for example -Dgrown=100. The power only multiplies everything and is left out. */
  static final int GROWN = Integer.getInteger("grown", 0);
  /** Or one by one: spirit, power, haste, echo, transfer, seal. */
  static final int[] STATS = Arrays.stream(System.getProperty("stats", String.join(",", Collections.nCopies(6, "" + GROWN))).split(",")).mapToInt(Integer::parseInt).toArray();
  static void grow(Grimoire.Book b) {
    b.growth.free = java.math.BigInteger.valueOf(Arrays.stream(STATS).sum());
    for (var s : Growth.Stat.values()) if (STATS[s.ordinal()] > 0) b.growth.invest(s, java.math.BigInteger.valueOf(STATS[s.ordinal()]));
    if (STATS[0] > 0) b.mana = b.capacity();
  }

  /** The marks of the last stat: three different spells on the same enemy burst, as in Impact. */
  final Map<UUID, Integer> marks = new HashMap<>();
  int sealed;
  double seals;
  public boolean damage(ArcaneWorld.Cast c, UUID victim, double amount, int skills) {
    amount *= c.boost;
    if (skills != 0 && stored > 0 && !c.spell.spent && stands(num(victim))) { amount += stored; stored = 0; }
    if (skills != 0) c.spell.spent = true;
    boolean hit = damage(c.owner, victim, amount);
    if (hit && skills != 0) stamp(c, victim, skills);
    return hit;
  }
  public void mark(ArcaneWorld.Cast c, UUID victim, int skill) { stamp(c, victim, 1 << (skill - 1)); }
  private void stamp(ArcaneWorld.Cast c, UUID victim, int bits) {
    if (book.growth.seal == 0) return;
    int fresh = bits & ~c.spell.applied.getOrDefault(victim, 0);
    if (fresh == 0) return;
    c.spell.applied.merge(victim, bits, (a, v) -> a | v);
    while (fresh != 0) {
      int bit = Integer.lowestOneBit(fresh), mask = marks.getOrDefault(victim, 0);
      fresh ^= bit;
      if ((mask & bit) != 0) continue;
      mask |= bit;
      if (Integer.bitCount(mask) < 3) { marks.put(victim, mask); continue; }
      marks.remove(victim);
      sealed++;
      double was = dealt;
      from = c;
      damage(c.owner, victim, book.growth.seal * c.boost);
      from = null;
      seals += dealt - was;
    }
  }
  private ArcaneWorld.Cast from;

  void add(int id, double x, double z, double resist, double r, double v) {
    mobs[id] = new Body(new UUID(0, id), new AABB(x - r, .05, z - r, x + r, 2.15, z + r), resist, true);
    speed[id] = v;
    girth[id] = r;
    far[id] = archers * (scene == 0 ? .3 : id % 3 == 1 ? 1 : 0);
  }

  static int num(UUID id) { return (int) id.getLeastSignificantBits(); }

  boolean stands(int j) { return left == null || left[j] > 0; }

  int standing() {
    int n = 0;
    for (int j = 0; j < mobs.length; j++) if (stands(j)) n++;
    return n;
  }

  /** The enemy in the middle of the others. */
  Body target() {
    double x = 0, z = 0;
    int n = standing();
    for (Body b : mobs) if (stands(num(b.id()))) { x += b.center().x / n; z += b.center().z / n; }
    Body best = mobs[0];
    double near = 1e9;
    for (Body b : mobs) {
      if (n > 0 && !stands(num(b.id()))) continue;
      double d = sq(b.center().x - x) + sq(b.center().z - z);
      if (d < near) { near = d; best = b; }
    }
    return best;
  }

  public Aim aim(UUID id) {
    int who = num(target().id());
    Vec3 to = (late > 0 && past.size() >= late ? past.getFirst()[who] : target().center()).subtract(eye);
    Vec3 look = turn(unit(to, new Vec3(0, 0, 1)), slip);
    if (ticks < astray) look = turn(look, .9);
    // A dash leads away from them, as with the key S held.
    Vec3 back = unit(to.multiply(-1, 0, -1), new Vec3(0, 0, -1));
    return new Aim(eye, look, DASH.equals("ahead") || DASH.equals("wise") && to.length() > WISE ? back.scale(-1) : DASH.equals("side") ? side(back) : back, false);
  }

  public Vec3 sight(UUID id, double reach) {
    return eye.add(aim(id).look().scale(min(reach, ticks < astray ? 99 : eye.distanceTo(target().center()))));
  }

  public Body find(UUID id, Vec3 near) { return stands(num(id)) ? mobs[num(id)] : null; }
  public double life(ArcaneWorld.Cast c, Body b) { return left == null ? Double.POSITIVE_INFINITY : left[num(b.id())] / (c.boost * w.frailty(b.id())); }
  public Vec3 drift(Body b) { return drift[num(b.id())]; }

  public double wall(Vec3 a, Vec3 b) {
    return b.y < 0 && a.y >= 0 ? a.y / (a.y - b.y) * a.distanceTo(b) : Double.POSITIVE_INFINITY;
  }

  public boolean loaded(Vec3 p) { return true; }
  public boolean safe(UUID id, Vec3 p) { return p.y >= 1.619; }
  public Vec3 gatePoint(UUID id, Vec3 p) { return new Vec3(p.x, max(p.y, 1.62), p.z); }
  public boolean open(Vec3 c, double r) { return true; }
  public boolean move(UUID id, Vec3 to, double angle) { eye = to; return true; }

  public boolean damage(UUID id, UUID victim, double amount) {
    amount = strike(num(victim), amount * w.frailty(victim));
    hp[num(victim)] += amount;
    dealt += amount;
    Object who = from != null ? from : w.striking;
    share.merge(who == null ? "none" : who, amount, Double::sum);
    w.wounded(victim, amount);
    return true;
  }

  /** What an enemy really loses. */
  private double strike(int j, double amount) {
    if (left == null) return amount;
    double rest = amount;
    amount = min(amount, max(0, left[j]));
    left[j] -= amount;
    if (left[j] < 1e-6) left[j] = 0;
    if (amount > 0 && left[j] == 0 && rest > amount && book.growth.ratio > 0) pass(j, rest - amount);
    return amount;
  }

  /** What is left over when an enemy falls goes to the nearest one, as in Impact, or waits for the next hit. */
  double stored;
  private void pass(int from, double rest) {
    var seen = new BitSet();
    seen.set(from);
    while (rest > 0) {
      double packet = rest * book.growth.ratio, near = 144;
      int next = -1;
      for (int j = 0; j < mobs.length; j++) {
        double d = mobs[j].center().distanceToSqr(mobs[from].center());
        if (stands(j) && !seen.get(j) && d <= near) { near = d; next = j; }
      }
      if (next < 0) { stored += packet; return; }
      seen.set(next);
      double took = min(packet, left[next]);
      left[next] -= took;
      if (left[next] < 1e-6) left[next] = 0;
      hp[next] += took;
      dealt += took;
      rest = left[next] == 0 ? packet - took : 0;
      from = next;
    }
  }

  /** What came back from singularities and stillnesses. It is a part of what was dealt. */
  double back;

  public boolean burst(ArcaneWorld.Cast c, UUID victim, double lost, int skill) {
    lost = strike(num(victim), lost);
    hp[num(victim)] += lost;
    dealt += lost;
    share.merge(c, lost, Double::sum);
    back += lost;
    return true;
  }

  public Collection<Body> enemies(AABB box) {
    var out = new ArrayList<Body>();
    for (Body b : mobs) if (stands(num(b.id())) && b.box().intersects(box)) out.add(b);
    return out;
  }

  void shift(int j, Vec3 by) {
    Body b = mobs[j];
    mobs[j] = new Body(b.id(), b.box().move(by), b.resistance(), true);
  }

  public double pull(Body mob, Vec3 offset) {
    offset = offset.multiply(1, 0, 1);
    shift(num(mob.id()), offset);
    return offset.length();
  }

  public boolean pushed(Body b) { return false; }
  public boolean transport(Body mob, Vec3 to, double rotation) {
    pull(mob, to.subtract(mobs[num(mob.id())].center()));
    return true;
  }
  public boolean engaged(UUID id) { return true; }

  boolean near(int j, Vec3 p) {
    Vec3 c = mobs[j].center();
    return sq(c.x - p.x) + sq(c.z - p.z) < sq(girth[j] + 2.4);
  }

  public boolean threatened(UUID id, Vec3 a, Vec3 b) {
    for (int j = 0; j < mobs.length; j++)
      if (stands(j) && near(j, a) && !near(j, b) && !w.frozen.containsKey(mobs[j].id())) return true;
    return false;
  }

  /** One tick: they walk up to the mage, then the magic goes on. */
  void tick() {
    for (int j = 0; j < mobs.length; j++) {
      drift[j] = Vec3.ZERO;
      if (!stands(j)) continue;
      if (w.frozen.containsKey(mobs[j].id())) continue;
      if (scene == 3) {
        shift(j, drift[j] = new Vec3((ticks / 35 + j) % 2 == 0 ? speed[j] : -speed[j], 0, 0));
        continue;
      }
      Vec3 to = eye.subtract(mobs[j].center()).multiply(1, 0, 1);
      double left = to.length() - girth[j] - (far[j] > .5 ? 10 : 1.6);
      Vec3 step = left > 0 ? to.normalize().scale(min(left, speed[j])) : Vec3.ZERO;
      // The boss also circles, so that it has to be led or held.
      if (scene == 0) step = step.add(unit(new Vec3(to.z, 0, -to.x), Vec3.ZERO).scale((ticks / 30 % 2 == 0 ? 1 : -1) * .09));
      shift(j, drift[j] = step);
      if (near(j, eye)) threat += 1 - far[j];
      if (to.length() < 16) threat += far[j];
    }
    past.addLast(Arrays.stream(mobs).map(Body::center).toArray(Vec3[]::new));
    if (past.size() > late) past.removeFirst();
    if (ticks % 5 == 0) slip = toRadians(sway) * (hand.nextDouble() + hand.nextDouble() - 1) * 1.2;
    book.tick();
    w.tick();
    ticks++;
    for (int j = 0; j < mobs.length; j++) if (stands(j)) held += grip(j);
  }

  /** How much of its way an enemy loses: all of it in the stillness, what a singularity draws it back in there. */
  double grip(int j) {
    Body b = mobs[j];
    if (w.frozen.containsKey(b.id())) return 1;
    double most = 0;
    for (var f : w.fields) {
      if (f.kind != 2 || !f.active() || b.resistance() >= rules.d("s2.immovableResist")) continue;
      double away = f.p.distanceTo(b.center());
      if (away > Fusion.fieldRadius(w, f)) continue;
      double pull = rules.d("s2.pullSpeed") * pow(1 - b.resistance(), rules.d("s2.resistPower")) * min(1, rules.d("s2.captureRadius") / max(.001, away));
      most = max(most, min(1, pull / speed[j]));
    }
    return most;
  }
}
