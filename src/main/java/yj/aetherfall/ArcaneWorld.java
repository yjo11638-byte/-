package yj.aetherfall;

import static java.lang.Math.*;

import java.util.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One ordered simulation per dimension. The environment is the sole authority for geometry, input,
 * entity movement and damage. No entity is created for a spell.
 */
final class ArcaneWorld {
  static final Vec3 UP = new Vec3(0, 1, 0);

  record Aim(Vec3 eye, Vec3 look, Vec3 movement, boolean bound) {}

  record Body(UUID id, AABB box, double resistance, boolean eligible) {
    Vec3 center() {
      return box.getCenter();
    }
  }

  /**
   * "line" numbers the part of the chant that has been spoken so far, "whole" all of it. "how" tells
   * how a step began.
   */
  record Flash(int kind, Vec3 p, Vec3 dir, int stage, int line, int how, int whole) {
    Flash(int kind, Vec3 p, Vec3 dir, int stage) {
      this(kind, p, dir, stage, 0, 0, 0);
    }

    Flash(int kind, Vec3 p, Vec3 dir, Cast c, int n, int how) {
      this(kind, p, dir, n, c.line[n], how, c.visual());
    }
  }

  interface Space {
    Aim aim(UUID id);

    Vec3 sight(UUID id, double distance);

    boolean loaded(Vec3 p);

    double wall(Vec3 a, Vec3 b); // distance from a, infinity for clear

    boolean safe(UUID id, Vec3 eye);

    default boolean engaged(Body body) {
      return body.eligible;
    }

    default Vec3 gatePoint(UUID id, Vec3 eye) {
      return safe(id, eye) ? eye : null;
    }

    boolean open(Vec3 center, double radius);

    boolean move(UUID id, Vec3 eye, double rotation);

    boolean damage(UUID owner, UUID victim, double amount);

    default boolean damage(Cast c, UUID victim, double amount, int skills) {
      return damage(c.owner, victim, amount * c.boost);
    }

    default void mark(Cast c, UUID victim, int skill) {}
    default boolean busy(UUID owner) { return false; }

    Collection<Body> enemies(AABB area);

    double pull(Body body, Vec3 offset);

    boolean pushed(Body body);

    boolean transport(Body body, Vec3 to, double rotation);

    boolean engaged(UUID player);

    default boolean threatened(UUID player, Vec3 a, Vec3 b) {
      return false;
    }

    default void report(UUID id, String text) {}

    default void effect(Flash f) {}
  }

  final Space space;
  final Grimoire r;
  int now, seq;
  final ArrayList<Cast> casts = new ArrayList<>();
  final ArrayList<Field> fields = new ArrayList<>();
  final ArrayList<Shot> shots = new ArrayList<>();
  /** Chants of three and four steps. Each is seen as one body from its first word to its last. */
  final ArrayList<Cast> bodies = new ArrayList<>();
  /** The chant whose damage is being dealt. */
  Cast striking;
  final Map<UUID, Freeze> frozen = new HashMap<>();
  final Map<UUID, Integer> immune = new HashMap<>(), transit = new HashMap<>();
  final Map<UUID, Vec3> previous = new HashMap<>();
  final Map<UUID, Grimoire.Book> users = new HashMap<>();

  record Evasion(Cast cast, UUID actor, Vec3 from, Vec3 to, int expires) {}

  final List<Evasion> evasions = new ArrayList<>();
  final Map<Hit, Double> damage = new LinkedHashMap<>(), cuts = new LinkedHashMap<>();

  record Hit(Cast cast, UUID target, boolean eligible) {}

  final Map<Hit,Integer> ingredients = new HashMap<>();
  Hit hit(Cast c, Body victim, int step) {
    Hit h = new Hit(c, victim.id, victim.eligible);
    ingredients.merge(h, 1 << (c.plan.skill[step] - 1), (a,b) -> a | b);
    return h;
  }

  // One repeat ticket per paid chant. A branched final volley keeps all its firing events.
  // A big integer count costs one queue entry even at very high investment.
  final List<Repeat> echoes = new ArrayList<>();
  final class Repeat {
    final Cast parent;
    final Fusion seed;
    final List<Event> volley = new ArrayList<>();
    java.math.BigInteger left;
    int due;

    Repeat(Cast c) {
      parent = c;
      seed = new Fusion(ArcaneWorld.this, c);
      seed.inheritFrom(c.fusion);
      left = c.repeats;
    }

    boolean tick() {
      Cast p = parent;
      if (p.dead || !users.containsKey(p.owner)) return true;
      if (now < due || !p.queue.isEmpty() || space.busy(p.owner)) return false;
      // Wait until no earlier projectile can still feed another branch into the volley.
      if (!p.finished && shots.stream().anyMatch(s -> s.c==p && !s.gone && !s.opened && s.step+1<p.plan.n))
        return false;
      int n = p.plan.n - 1;
      int skill = p.plan.skill[n];
      if ((skill == 1 || skill == 3) && shots.size() + min(p.plan.cap[n],i("limit.projectiles")) > i("limit.dimension") && !shots.isEmpty()) return false;
      Cast twin = new Cast(p.owner,p.book,p.plan,p);
      twin.fusion.inheritFrom(seed);
      twin.heart = p.heart;
      twin.way = p.way;
      twin.far = p.far;
      twin.held = p.held;
      twin.borne = p.borne;
      for (Event e : volley) fire(twin,e);
      if (twin.reached == p.plan.n) {
        if (p.plan.n >= 3) bodies.add(twin);
        casts.add(twin);
      }
      due = now + 6;
      left = left.subtract(java.math.BigInteger.ONE);
      return left.signum() <= 0;
    }
  }

  void rememberFinal(Cast c, Event e) {
    if (c.repeats.signum() == 0 || e.step + 1 != c.plan.n) return;
    if (c.repeat == null) echoes.add(c.repeat = new Repeat(c));
    c.repeat.volley.add(e);
    c.repeat.due = now + 6;
  }

  ArcaneWorld(Grimoire r, Space space) {
    this.space = space;
    this.r = r;
  }

  double d(String key) {
    return r.d(key);
  }

  int i(String key) {
    return r.i(key);
  }

  int next() {
    return ++seq;
  }

  void fx(int kind, Vec3 p, Vec3 dir, int stage) {
    space.effect(new Flash(kind, p, dir, stage));
  }

  /** The birth of a step, and for a later one the passage from the place of the step before it. */
  void birth(Cast c, Event e, Vec3 p, Vec3 dir, Vec3 at, boolean direct) {
    int n = e.step, how = e.trigger.ordinal() | (direct ? 4 : 0);
    space.effect(new Flash(10 + c.plan.skill[n], p, dir, c, n, how));
    if (n > 0) space.effect(new Flash(28, e.p, at.subtract(e.p), c, n, how));
    if (c.plan.n > 1) c.fusion.link(e, at, dir);
  }

  static Vec3 unit(Vec3 v, Vec3 fallback) {
    return v.lengthSqr() < 1e-8 ? fallback : v.normalize();
  }

  static Vec3 side(Vec3 dir) {
    return unit(dir.cross(UP), new Vec3(1, 0, 0));
  }

  static Vec3 turn(Vec3 dir, double radians) {
    return dir.yRot((float) radians);
  }

  static double angle(Vec3 dir) {
    return atan2(dir.x, dir.z);
  }

  static double sq(double x) {
    return x * x;
  }

  static AABB around(Vec3 v, double rad) {
    return new AABB(v, v).inflate(rad);
  }

  static double clip(AABB box, Vec3 from, Vec3 to) {
    if (box.contains(from)) return 0;
    var p = box.clip(from, to);
    return p.isPresent() ? from.distanceTo(p.get()) : Double.POSITIVE_INFINITY;
  }

  enum Trigger {
    BASE,
    HIT,
    DEPLOY,
    STASIS
  }

  final class Event {
    final int at, step;
    int weight;
    final Trigger trigger;
    final Vec3 p, target, dir;
    UUID struck;

    Event(int delay, int step, Trigger type, Vec3 p, Vec3 target, Vec3 dir, int w) {
      this.at = now + delay;
      this.step = step;
      trigger = type;
      this.p = p;
      this.target = target;
      this.dir = dir;
      weight = w;
    }
  }

  final class Cast {
    final UUID owner;
    final Grimoire.Book book;
    final Grimoire.Plan plan;
    final int cycle, born = now, id = next();
    int ticket, reached, spawned, activations;
    boolean useful, finished, dead, credited;
    final int[] counts = new int[4];
    final Event[] child = new Event[4];
    final List<Event> queue = new ArrayList<>();
    final Map<UUID, Double> pulls = new HashMap<>();
    /** Grimoire.index of the first step, the first two steps, and so on. */
    final int[] line = new int[4];
    final Fusion fusion = new Fusion(ArcaneWorld.this, this);
    /** Only for the eye: where the body of the chant stands, how it was thrown, what carries it. */
    Vec3 heart, way, stood;
    double far, view;
    Shot carrier;
    boolean held, borne;
    int lit;
    /** What the state after the ultimate adds to a chant that was paid for in it. */
    final double boost;
    final boolean echo, overloaded;
    final Impact.Spell spell;
    final java.math.BigInteger repeats;
    Repeat repeat;

    Cast(UUID owner, Grimoire.Book b, Grimoire.Plan p) {
      this(owner,b,p,null);
    }

    Cast(UUID owner, Grimoire.Book b, Grimoire.Plan p, Cast parent) {
      this.owner = owner;
      book = b;
      plan = p;
      cycle = b.cycle;
      echo = parent != null;
      boost = echo ? parent.boost : b.boost();
      overloaded = echo ? parent.overloaded : b.surge > 0;
      spell = echo ? new Impact.Spell(parent.spell.scale, overloaded)
                   : new Impact.Spell(boost * b.power * (1 - d("resist.magic")), overloaded);
      repeats = echo ? java.math.BigInteger.ZERO : b.growth.echoes();
      for (int j = 0; j < p.n; j++) line[j] = (j > 0 ? 6 * line[j - 1] : 0) + p.skill[j];
    }

    /** What is seen where it strikes. A long chant leaves its own colours there. */
    Flash mark(Vec3 p) {
      int own = plan.n < 3 ? 0 : visual();
      return new Flash(20, p, UP, 0, own == 0 ? 0 : line[max(0, reached - 1)], 0, own | (overloaded ? 2048 : 0));
    }

    int visual() { return whole() | (overloaded ? 2048 : 0); }

    int whole() {
      return line[plan.n - 1];
    }

    /** The body goes where a step takes place. A dash leaves it where it is, as long as it stays in view. */
    void settle(int n, Vec3 at, Vec3 look) {
      if (plan.n < 3) return;
      Vec3 eye = space.aim(owner).eye;
      boolean dash = plan.skill[n] == 4;
      borne |= dash;
      stood = null;
      view = 20;
      if (n == 0) {
        held = dash;
        heart = dash ? eye.add(look.scale(2.4)) : at;
        far = min(200, heart.distanceTo(eye));
        way = far < .05 ? look : heart.subtract(eye).scale(1 / far);
        bodies.add(this);
      } else if (dash && n == plan.n - 1) {
        stood = held ? eye : heart;
        held = false;
        heart = eye;
      } else if (dash && held) { // nothing has been placed yet, so it stays in the hand
        heart = eye.add(look.scale(2.4));
      } else if (!dash) {
        heart = at;
        held = false;
        if (n == plan.n - 1 && plan.skill[n - 1] == 4 && plan.skill[n] % 2 == 1 && plan.skill[n] < 5) { // struck from the place that was left
          stood = heart;
          heart = eye;
        }
      }
      // After a dash the place of a step can lie behind the caster, or right where the caster stands now.
      if (n > 0 && borne && stood == null && !held) {
        stood = heart;
        view = 44;
      }
      if (n > 0) carrier = null;
      lit = now;
      follow();
    }

    /** A chant is to be seen, even if the caster has just dashed past its body: it comes before the caster's eyes, also when these turn around. */
    void follow() {
      if (stood == null) return;
      Aim a = space.aim(owner);
      Vec3 on = unit(a.look.multiply(1, 0, 1), a.look);
      if (!before(heart, a.eye, on, 2, view))
        heart =
            before(stood, a.eye, on, 4, view)
                ? stood
                : a.eye.add(on.scale(max(1.5, min(6.5, space.wall(a.eye, a.eye.add(on.scale(7))) - .5))));
      if (now >= lit + 9) stood = null;
    }

    private static boolean before(Vec3 p, Vec3 eye, Vec3 on, double least, double most) {
      double ahead = p.subtract(eye).dot(on), all = p.distanceTo(eye);
      return ahead >= least && ahead > .64 * all && all < most;
    }

    /** A first cut or volley carries the body to whatever it strikes. */
    void ride() {
      if (plan.n < 3 || reached > 1) return;
      if (carrier != null) heart = carrier.p;
      if (carrier != null && !carrier.gone) return;
      carrier = null;
      int j = 0, middle = plan.cap[0] / 2;
      for (Shot s : shots)
        if (s.c == this && s.step == 0 && !s.gone) {
          if (carrier == null || j == middle) carrier = s;
          j++;
        }
    }

    /** How long the body will still be seen. */
    int rest() {
      int left = finished ? lit + 24 - now : 12;
      for (Field f : fields) if (f.c == this && f.kind != 4) left = max(left, f.end - now);
      return dead ? 0 : left;
    }

    void contribute() {
      if (dead || echo) return;
      useful = true;
      if (finished && !credited) {
        credited = true;
        int plus = book.credit(plan.code, reached, true, cycle);
        if (plus > 0) space.report(owner, plan.code + "   ✦ +" + plus);
      }
    }

    void finish() {
      finished = true;
      if (dead || echo) return;
      double refund = book.refund(plan, reached, ticket);
      if (useful) contribute();
      if (refund > .01)
        space.report(
            owner,
            String.format(
                Locale.ROOT, "%s   %d/%d   +%.1f MP", plan.code, reached, plan.n, refund));
    }
  }

  final class Field {
    final int id = next(), born = now, kind;
    int step, layers = 1;
    int infusion;
    // Bits 1 and 3 retain the original warm-up and exit flags. The rest fit the inherited
    // skill and whether the gate launched it, in the existing six-bit payload.
    int gateFlags() {
      int s=abs(infusion);
      return (infusion<0?1:0) | ((s&1)<<2) | ((s&6)<<3);
    }
    final Cast c;
    final Vec3 p, forward;
    Vec3 exit, out;
    int start, end;
    boolean released;

    Field(Cast c, int kind, int n, Vec3 pos, Vec3 endPos, Vec3 dir, int life) {
      this.c = c;
      this.kind = kind;
      step = n;
      p = pos;
      forward = dir;
      exit = endPos;
      out = dir;
      start = now + (kind == 5 ? i("deploy.delayTicks") : 0);
      end = start + life;
    }

    double rotation() {
      return angle(out) - angle(forward);
    }

    boolean affects(Cast other) {
      return c.owner.equals(other.owner) || !other.book.ignore;
    }

    boolean active() {
      return now >= start && now < end;
    }

    boolean holds(Vec3 v) {
      return kind == 6
          && active()
          && !released
          && now < end - i("s6.projectileLeadTicks")
          && v.distanceToSqr(p) <= sq(Fusion.fieldRadius(ArcaneWorld.this,this));
    }

    int releaseAt() {
      return end - i("s6.projectileLeadTicks");
    }
  }

  final class Freeze {
    final Field f;
    final Body body;
    final int since = now;
    int until;

    Freeze(Field f, Body b) {
      this.f = f;
      body = b;
      extend();
    }

    void extend() {
      until =
          min(
              f.end,
              since
                  + max(
                      i("s6.minBossTicks"), (int) round((f.end - since) * (1 - body.resistance))));
    }
  }

  final class Shot {
    final int id = next(), kind, step, gen, born = now;
    final Cast c;
    Vec3 p, dir, goal;
    final Map<UUID, Integer> hits = new HashMap<>();
    int weight, delay, passes, passAt, stopped, orbitStart, pierced;
    boolean opened, locked, gone;
    double range, power;
    Field orbit, escape;
    UUID brand;

    Shot(
        Cast c,
        int n,
        Vec3 p,
        Vec3 target,
        Vec3 goal,
        int weight,
        int delay,
        double range,
        double power) {
      this.c = c;
      step = n;
      kind = c.plan.skill[n];
      gen = c.plan.ordinal[n];
      this.p = p;
      dir = unit(target.subtract(p), space.aim(c.owner).look);
      this.goal = goal;
      this.weight = weight;
      this.delay = delay;
      this.range = range;
      this.power = power;
    }

    void trigger(Trigger t, Vec3 pos, Vec3 target, int wait) {
      trigger(t,pos,target,wait,null);
    }

    void trigger(Trigger t, Vec3 pos, Vec3 target, int wait, UUID struck) {
      if (opened || c.dead || step + 1 >= c.plan.n) return;
      opened = true;
      Event child=new Event(wait, step + 1, t, pos, target, dir, weight);
      child.struck=struck;
      c.queue.add(child);
    }
  }

  String cast(UUID actor, Grimoire.Book b, String code) {
    if (!Grimoire.valid(code)) return "영창 형식 오류";
    users.put(actor, b);
    if (!b.mode) return "전투 모드 꺼짐";
    if (code.equals("6") && release(actor)) return "";
    var q = r.new Plan(code);
    int active = 0;
    for (var c : casts) if (c.owner.equals(actor) && !c.dead && !c.echo && c.plan.n > 1) active++;
    String err = b.reject(q, active);
    if (!err.isEmpty()) return err;
    Aim a = space.aim(actor);
    Cast c = new Cast(actor, b, q);
    if (!fire(c, new Event(0, 0, Trigger.BASE, a.eye, a.eye, a.look, 1))) return "막힌 공간 · 소모 없음";
    c.ticket = b.pay(q);
    casts.add(c);
    if (q.n == 1 && (q.skill[0] == 1 || q.skill[0] == 3)) {
      for (var f : fields)
        if (f.kind == 4 && f.active() && f.step + 1 == f.c.plan.n && f.c.owner.equals(actor)) {
          f.end = now;
          fireAttack(c, new Event(0, 0, Trigger.BASE, f.p, f.p, a.look, 1), true);
          break;
        }
    }
    return "";
  }

  boolean release(UUID owner) {
    boolean any = false;
    for (Field f : fields)
      if (f.kind == 6 && f.c.owner.equals(owner) && now < f.releaseAt() && !f.released) {
        if (!f.c.fusion.heldBy(f)
            && shots.stream().noneMatch(s -> !s.gone && f.affects(s.c) && f.holds(s.p))) continue;
        f.end = now + i("s6.projectileLeadTicks");
        f.released = true;
        any = true;
        for (Freeze z : frozen.values()) if (z.f == f) z.until = min(z.until, f.end);
        space.effect(new Flash(26, f.p, UP, f.c, f.step, 0));
      }
    return any;
  }

  boolean fire(Cast c, Event e) {
    int n = e.step, k = c.plan.skill[n], ord = c.plan.ordinal[n];
    if (c.dead || !space.loaded(e.p) || c.activations >= i("limit.activations")) return false;
    if (k == 1 || k == 3) {
      fireAttack(c, e, false);
      return true;
    }
    if (c.counts[n] > 0) {
      Event pending = c.child[n];
      if (pending != null && pending.at > now) pending.weight += e.weight;
      return true;
    }
    Aim a = space.aim(c.owner);
    Vec3 pos = e.trigger == Trigger.STASIS ? e.target : e.p, exit = pos;
    int life;
    if (k == 4) {
      pos = exit = a.eye;
      if (c.plan.n>1) c.fusion.prepareDash(n, a.eye);
      // With no room at all a later step stays where the caster stands, as it does for a bound one.
      if (!a.bound && !blink(c, n, a, r.v("s4.dist", ord)) && n == 0) return false;
      life = i("s4.imageTicks");
    } else if (k == 5) {
      double reach = d("s5.range");
      for (int j = 1; j <= ord; j++) reach += d("s5.range") * r.v("repeat.extend", j);
      Vec3 target =
          e.trigger == Trigger.HIT || e.trigger == Trigger.STASIS
              ? pos
              : space.sight(c.owner, reach);
      Vec3[] pair =
          mouths(c.owner, a, e.trigger == Trigger.DEPLOY ? pos : null, target, reach, ord > 0);
      // A lone gate that would lead nowhere is refused free of charge. A chant goes on.
      if (pair == null
          && (e.trigger != Trigger.BASE
              || c.plan.n > 1 && !space.enemies(around(target, .5)).isEmpty()))
        pair = lead(c.owner, a, e.trigger == Trigger.DEPLOY ? pos : null, target, reach);
      if (pair == null) return false;
      pos = pair[0];
      exit = pair[1];
      life = i("s5.lifeTicks");
    } else {
      if (e.trigger == Trigger.BASE) pos = space.sight(c.owner, d("s" + k + ".range"));
      else pos = c.fusion.deployFromEcho(n,pos);
      exit = pos;
      life = k == 2 ? i("s2.lifeTicks") : i("s6.durationTicks");
    }
    if (!space.loaded(pos) || !space.loaded(exit)) return false;
    Field same = null, first = null;
    int count = 0;
    for (Field f : fields)
      if (f.kind == k && f.end > now && f.c.owner.equals(c.owner)) {
        if (first == null) first = f;
        count++;
        if (k != 4 && f.c == c && !f.released && f.exit.distanceTo(pos) < d("merge.distance"))
          same = f;
      }
    if (same != null) {
      same.layers++;
      same.step = n;
      same.end =
          min(same.start + life * 2, same.end + (int) round(life * r.v("repeat.extend", ord)));
      if (k == 5) {
        same.exit = exit;
        same.out = a.look;
      } else exit = same.p;
      if (k == 6) for (var z : frozen.values()) if (z.f == same) z.extend();
    } else {
      if (count >= (k == 4 ? 1 : i("limit.fields"))) first.end = now;
      Field f = new Field(c, k, n, pos, exit, a.look, life);
      if (k == 4 && n + 1 < c.plan.n) f.end = now + i("deploy.delayTicks");
      fields.add(f);
      same = f;
    }
    c.reached = max(c.reached, n + 1);
    c.activations++;
    c.counts[n]++;
    // The passage ends where the new thing stands: at the caster's new place, at the nearer mouth.
    Vec3 at = k == 4 ? space.aim(c.owner).eye : pos;
    if (k == 5 && exit.distanceToSqr(e.p) < pos.distanceToSqr(e.p)) at = exit;
    c.fusion.remember(n,same,at);
    rememberFinal(c,e);
    birth(c, e, pos, a.look, at, false);
    c.settle(n, exit, a.look);
    if (n + 1 < c.plan.n) {
      Event next =
          c.child[n] =
              new Event(
                  i("deploy.delayTicks"), n + 1, Trigger.DEPLOY, exit, exit, a.look, e.weight);
      c.queue.add(next);
    }
    return true;
  }

  /** Entrance (at "from", or in front of the caster) and exit at the target, or null. */
  Vec3[] mouths(UUID owner, Aim a, Vec3 from, Vec3 target, double reach, boolean again) {
    Vec3 ray = unit(target.subtract(a.eye), a.look), in = from, out = null;
    if (in == null) {
      double entry = min(2, space.wall(a.eye, a.eye.add(ray.scale(2))) - .08);
      if (entry < .5) return null;
      in = a.eye.add(ray.scale(entry));
    }
    in = space.gatePoint(owner, in);
    if (in == null || !space.loaded(in)) return null;
    for (double len = min(reach, target.distanceTo(a.eye)); len > .5 && out == null; len -= .5)
      out = space.gatePoint(owner, a.eye.add(ray.scale(len)));
    return out == null || out.distanceTo(in) < .75 && !again ? null : new Vec3[] {in, out};
  }

  /**
   * A later step of a chant whose two mouths would share one place: the field before it stands
   * where the caster aims, or the victim is within arm's reach. The gate then leads from the caster
   * to that place, so the chant goes on from there instead of ending.
   */
  Vec3[] lead(UUID owner, Aim a, Vec3 from, Vec3 target, double reach) {
    Vec3 goal = from == null ? target : from;
    if (from != null && from.distanceTo(a.eye) >= .75 && target.distanceTo(a.eye) < .75) {
      Vec3 in = space.gatePoint(owner, from), out = space.gatePoint(owner, a.eye);
      if (in != null && out != null && out.distanceTo(in) >= .75) return new Vec3[] {in, out};
    }
    Vec3 ray = unit(goal.subtract(a.eye), a.look);
    Vec3 level = unit(ray.multiply(1, 0, 1), unit(a.look.multiply(1, 0, 1), new Vec3(0, 0, 1)));
    // Straight to the place; else, at arm's length, a little ahead; with a wall there, behind.
    for (Vec3 way : new Vec3[] {ray, level, level.scale(-1)}) {
      double far = way == ray ? min(reach, max(1.25, goal.distanceTo(a.eye))) : 1.25;
      double free = min(reach, space.wall(a.eye, a.eye.add(way.scale(reach))) - .08);
      for (double entry = min(min(2, far - .75), free); entry >= .5; entry -= .25) {
        Vec3 in = space.gatePoint(owner, a.eye.add(way.scale(entry)));
        if (in == null || !space.loaded(in)) continue;
        // The place itself first, then the nearest free ones on both sides of it.
        for (int j = 0; j <= reach * 4; j++) {
          double len = far + (j % 2 == 1 ? 1 : -1) * (j + 1) / 2 * .5;
          if (len < entry + .5 || len > free && (j > 0 || way != ray)) continue;
          Vec3 out = space.gatePoint(owner, a.eye.add(way.scale(len)));
          if (out != null && space.loaded(out) && out.distanceTo(in) >= .75)
            return new Vec3[] {in, out};
        }
      }
    }
    return null;
  }

  // Origin construction is clipped before launch so that a fan cannot spawn through a wall.
  void fireAttack(Cast c, Event e, boolean echo) {
    int n = e.step, k = c.plan.skill[n], ord = c.plan.ordinal[n];
    int parent = c.fusion.skill(n-1);
    boolean slash = k == 1, base = e.trigger == Trigger.BASE, deploy = e.trigger == Trigger.DEPLOY;
    if (!echo && c.counts[n] >= c.plan.cap[n]) {
      if (slash)
        shots.stream()
            .filter(s -> s.c == c && s.step == n && !s.opened && !s.gone)
            .min(Comparator.comparingInt(s -> s.weight))
            .ifPresent(s -> s.weight += e.weight);
      return;
    }
    if (c.activations >= i("limit.activations")) return;
    c.activations++;
    c.reached = max(c.reached, n + 1);
    Aim a = space.aim(c.owner);
    Vec3 target = base || deploy ? space.sight(c.owner, 40) : e.target;
    boolean direct =
        base
            || deploy && e.p.distanceTo(target) >= d("converge.minDistance")
            || e.trigger == Trigger.STASIS && e.p.distanceTo(target) > d("s3.ringRadius") + 1.5;
    if (!direct && deploy) target = e.p;
    Vec3 axis = direct ? unit(target.subtract(e.p), a.look) : deploy ? a.look : e.dir;
    int count = slash ? 1 : e.weight * (int) r.v("s3.mult", ord);
    if (!echo) count = min(count, c.plan.cap[n] - c.counts[n]);
    if (!echo) rememberFinal(c,e);
    if (echo || c.counts[n] == 0) {
      birth(c, e, direct ? e.p : target, axis, direct ? e.p : target, direct);
      if (!echo) c.settle(n, direct ? e.p : target, a.look);
    }
    for (int j = 0; j < count; j++) {
      int idx = echo ? j : c.counts[n]++;
      double power =
          slash
              ? d("s1.damage") * (c.plan.split[n] ? d("s1.branchDamage") : 1)
              : d("s3.damage") * r.v("s3.genDamage", ord);
      if (echo) power *= d("s4.echoPower");
      Vec3 origin = direct ? e.p : target, src = origin, dest = target;
      int delay = direct ? (base || slash ? 0 : 2) : i("hit.bloomTicks");
      double reach = slash ? d("s1.range") : d("s3.range");
      if (slash && !direct) {
        Vec3 v = turn(axis, idx == 0 ? 0 : (idx % 2 == 1 ? 1 : -1) * PI / 3);
        // A second blade crosses the actual incoming cut. A gate cleaves back into its exit.
        if (parent == 1) v = turn(Fusion.flat(axis), PI/2);
        if (parent == 5) v = v.scale(-1);
        if (parent == 6) v = turn(Fusion.flat(v), -PI/4);
        src = target.subtract(v.scale(d("s1.crossDistance")));
        reach = d("s1.crossDistance") + d(c.plan.split[n] ? "s1.branchTail" : "s1.crossTail");
      } else if (!slash) {
        double turn = idx * 2.39996322973 + ord * .72;
        if (direct) {
          src =
              origin.add(side(axis).scale((idx % 6 - 2.5) * .45)).add(0, .30 + .12 * (idx % 5), 0);
        } else {
          double h = toRadians(18 + 44 * ((idx * .618034 + ord * .14) % 1));
          src =
              origin.add(
                  new Vec3(cos(h) * cos(turn), sin(h), cos(h) * sin(turn))
                      .scale(d("s3.ringRadius")));
          reach = d("s3.ringRadius") + d("s3.ringTail");
        }
        // The sword formation is made from the parent. The number of blades, costs
        // and per-hit power are unchanged, and every launch point is clipped below.
        if(parent==1) {
          double blade = (idx%6 - 2.5)*.95;
          src=origin.add(side(axis).scale(blade)).add(0,1.1+.28*blade,0);
        } else if(parent==2 && !direct) {
          double a0=idx*PI/3.+ord*.35;
          src=origin.add(turn(Fusion.flat(axis),a0).scale(d("s3.ringRadius")*.87))
              .add(0,1.25+.28*(idx%3),0);
        } else if(parent==4 || parent==5) {
          double wing=idx%2==0 ? 1:-1;
          src=origin.add(side(axis).scale(wing*(1.4+.4*(idx%3))))
              .add(0,.56+.42*(idx%3),0);
          if (parent==5) src=src.add(Fusion.flat(axis).scale(wing*1.45));
        }
        double spread = r.v("s3.scatter", ord) * sqrt(((idx * 37 + c.id * 13) % 97 + .5) / 97);
        Vec3 forward = unit(target.subtract(src), a.look);
        dest =
            dest.add(side(forward).scale(spread * cos(turn)))
                .add(side(forward).cross(forward).scale(spread * sin(turn)));
      }
      if (origin.distanceToSqr(src) > .001) {
        double obstacle = space.wall(origin, src);
        if (obstacle < src.distanceTo(origin))
          src = origin.add(unit(src.subtract(origin), a.look).scale(max(0, obstacle - .12)));
        if (!space.loaded(src) || !direct && src.distanceTo(origin) < .65) continue;
      }
      if (c.spawned >= i("limit.projectiles") || shots.size() >= i("limit.dimension")) {
        for (Shot s : shots)
          if (s.c == c && s.step == n && !s.gone) {
            s.power += power;
            s.weight += slash ? e.weight : 1;
            break;
          }
        continue;
      }
      Shot s = new Shot(c, n, src, dest, target, slash ? e.weight : 1, delay, reach, power);
      // A cut brands the struck body. While the knives unfold a moving victim may have
      // been drawn into the well. Only the inner pair can correct their aim once at launch.
      if (k==3 && parent==1 && (idx%6==2 || idx%6==3)) s.brand=e.struck;
      if (echo) s.opened = true;
      for (Field f : fields) {
        if ((f.c == c || c.echo && c.fusion.has(f)) && f.holds(src))
          s.trigger(Trigger.STASIS, src, target, i("stasis.triggerTicks"));
        // What a singularity sends out must not fall back into it.
        if (f.kind == 2 && (direct && deploy && f.p.distanceTo(e.p) < .5
            || (f.c==c || c.echo && c.fusion.has(f)) && !slash && f.p.distanceToSqr(target)<sq(d("s2.radius")))) s.escape = f;
      }
      c.spawned++;
      shots.add(s);
    }
    if (n == 0 && !echo) c.ride();
  }

  record Crossing(Field field, boolean reverse, double dist) {
    Vec3 from() {
      return reverse ? field.exit : field.p;
    }

    Vec3 to() {
      return reverse ? field.p : field.exit;
    }

    double rotation() {
      return (reverse ? -1 : 1) * field.rotation();
    }

    Vec3 map(Vec3 p) {
      return to().add(turn(p.subtract(from()), rotation()));
    }
  }

  Crossing gate(Vec3 a, Vec3 b, boolean twoWay, Grimoire.Book book, UUID owner) {
    Crossing best = null;
    for (Field f : fields)
      if (f.kind == 5 && f.active() && (book == null || !book.ignore || owner.equals(f.c.owner))) {
        for (int n = 0; n <= (twoWay || f.layers>1 && owner.equals(f.c.owner) ? 1 : 0); n++) {
          Vec3 p = n == 0 ? f.p : f.exit, normal = n == 0 ? f.forward : f.out;
          normal = unit(normal.multiply(1, 0, 1), new Vec3(0, 0, 1));
          double before = a.subtract(p).dot(normal), after = b.subtract(p).dot(normal);
          if (abs(after - before) < .00001 || before * after > 0) continue;
          double t = before / (before - after), dist = a.distanceTo(b) * t;
          if (a.lerp(b, t).distanceToSqr(p) <= sq(Fusion.fieldRadius(this,f))
              && (best == null || dist < best.dist)) best = new Crossing(f, n == 1, dist);
        }
      }
    return best;
  }

  void survive(Cast c, UUID id, Vec3 start, Vec3 end) {
    if (c.dead || c.book.evade > 0) return;
    if (!c.owner.equals(id)) {
      if (space.engaged(id)) c.contribute();
      return;
    }
    boolean ok = space.threatened(id, start, end);
    for (Body b : space.enemies(around(start, d("contribution.close")))) {
      double near = b.center().distanceTo(start);
      if (b.eligible
          && space.engaged(b)
          && near <= d("contribution.close")
          && b.center().distanceTo(end) - near >= d("contribution.evade")) {
        ok = true;
        break;
      }
    }
    if (ok) {
      c.book.evade = i("contribution.gapTicks");
      c.contribute();
    } else if (start.distanceToSqr(end) > 1)
      evasions.add(new Evasion(c, id, start, end, now + i("contribution.windowTicks")));
  }

  /**
   * The way the caster moves or looks. Where that leads into the ground, as it does right in front of
   * an enemy, the dash runs along it. A later step of a chant that finds the way blocked slips past on
   * the side with more room, or back, so that the chant goes on.
   */
  boolean blink(Cast c, int n, Aim a, double length) {
    Vec3 dir = unit(a.movement, a.look);
    Vec3 level = unit(dir.multiply(1, 0, 1), unit(a.look.multiply(1, 0, 1), new Vec3(0, 0, 1)));
    // Small crosshair dips while looking at an enemy shouldn't drive a grounded blink into the
    // floor.
    if (dir.y < 0 && dir.y > -.35) dir = level;
    if (dash(c, n, a, length, dir)) return true;
    if (dir.y < 0 && dash(c, n, a, length, level)) return true;
    if (n == 0) return false;
    Vec3 side = level.cross(UP);
    boolean left = room(c.owner, a.eye, side.scale(-1), length) > room(c.owner, a.eye, side, length);
    return dash(c, n, a, length, left ? side.scale(-1) : side)
        || dash(c, n, a, length, level.scale(-1));
  }

  /** How far a caster could go this way. */
  double room(UUID owner, Vec3 eye, Vec3 dir, double length) {
    double free = min(length, space.wall(eye, eye.add(dir.scale(length)))), at = 0;
    while (at + .5 <= free && space.safe(owner, eye.add(dir.scale(at + .5)))) at += .5;
    return at;
  }

  boolean dash(Cast c, int n, Aim a, double length, Vec3 dir) {
    Vec3 pos = a.eye;
    double rot = 0;
    Crossing crossed = null;
    for (double left = length; left > .0001; left -= .5) {
      Vec3 step = pos.add(dir.scale(min(left, .5)));
      Crossing gate =
          crossed == null && now >= transit.getOrDefault(c.owner, 0)
              ? gate(pos, step, true, c.book, c.owner)
              : null;
      if (!space.safe(c.owner, step) || space.wall(pos, step) <= pos.distanceTo(step)) break;
      if (gate != null) {
        if (!space.safe(c.owner, gate.map(step))) break;
        step = gate.map(step);
        rot = gate.rotation();
        dir = turn(dir, rot);
        crossed = gate;
      }
      pos = step;
    }
    if (pos.distanceToSqr(a.eye) < .001 || !space.move(c.owner, pos, rot)) return false;
    previous.put(c.owner, pos);
    if (crossed != null) {
      transit.put(c.owner, now + i("s5.playerCooldownTicks"));
      survive(crossed.field.c, c.owner, a.eye, pos);
      fx(25, pos, dir, 0);
    }
    survive(c, c.owner, a.eye, pos);
    space.effect(new Flash(24, a.eye, pos.subtract(a.eye), c, n, 0));
    return true;
  }

  void walk(UUID player) {
    Vec3 end = space.aim(player).eye, start = previous.put(player, end);
    if (start == null || end.distanceToSqr(start) > 16 || now < transit.getOrDefault(player, 0))
      return;
    Crossing crossing = gate(start, end, true, users.get(player), player);
    if (crossing == null) return;
    Vec3 out = crossing.map(end);
    if (space.safe(player, out) && space.move(player, out, crossing.rotation())) {
      previous.put(player, out);
      transit.put(player, now + i("s5.playerCooldownTicks"));
      survive(crossing.field.c, player, start, out);
      fx(25, out, UP, 0);
    }
  }

  void free(UUID id) {
    Freeze z = frozen.remove(id);
    if (z != null) immune.put(id, now + i("s6.immunityTicks"));
  }

  void control() {
    for (var z : List.copyOf(frozen.values())) {
      if (now >= z.until || !z.f.active() || !space.loaded(z.body.center())) free(z.body.id);
    }
    Map<UUID, Field> strongest = new HashMap<>();
    Map<UUID, Body> bodies = new HashMap<>();
    for (Field f : fields)
      if (f.active() && f.kind != 4) {
        double rad = Fusion.fieldRadius(this,f);
        for (Body b : space.enemies(around(f.p, rad))) {
          if (f.p.distanceToSqr(b.center()) > rad * rad) continue;
          bodies.put(b.id, b);
          if (f.kind == 6 && !f.released && now < f.releaseAt() && !immune.containsKey(b.id))
            frozen.computeIfAbsent(b.id, u -> {
              space.mark(f.c, b.id, 6);
              return new Freeze(f, b);
            });
          if (f.kind == 2 && b.resistance < d("s2.immovableResist")) {
            Field old = strongest.get(b.id);
            if (old == null || old.p.distanceToSqr(b.center()) > f.p.distanceToSqr(b.center()))
              strongest.put(b.id, f);
          }
        }
      }
    for (Freeze z : frozen.values())
      if (z.body.eligible
          && space.engaged(z.body)
          && now - z.since + 1 >= i("contribution.freezeTicks")) z.f.c.contribute();
    for (Body b : bodies.values()) {
      if (frozen.containsKey(b.id)) continue;
      Field f = strongest.get(b.id);
      Vec3 step = Vec3.ZERO;
      if (f != null) {
        Vec3 to = f.p.subtract(b.center());
        double speed =
            d("s2.pullSpeed")
                * pow(1 - b.resistance, d("s2.resistPower"))
                * min(1, d("s2.captureRadius") / max(.001, to.length()));
        // Repeated wells wind enemies inward. A gate-fed well rotates the other way.
        int parent = f.c.fusion.skill(f.step-1);
        double spin = f.layers>1 ? min(.88,.34*f.layers) : parent==5 ? -.58 : parent==3 ? .35 : 0;
        if(parent==1) {
          Vec3 axis=side(f.forward);
          to=to.subtract(axis.scale(.64*axis.dot(to)));
        }
        step = turn(to.normalize(),spin).scale(min(to.length(), speed));
      }
      if (b.resistance == 0
          && !transit.containsKey(b.id)
          && (space.pushed(b) || step.lengthSqr() > 1e-7)) {
        for (Field g : fields)
          if (g.kind == 5
              && g.active()
              && b.center().distanceTo(g.p) <= Fusion.fieldRadius(this,g)
              && space.transport(
                  b, g.exit.add(turn(b.center().subtract(g.p), g.rotation())), g.rotation())) {
            space.mark(g.c, b.id, 5);
            transit.put(b.id, now + 20);
            fx(25, g.exit, g.out, 0);
            break;
          }
      }
      if (f != null && !transit.containsKey(b.id)) {
        double actual = space.pull(b, step);
        if (actual > 0) space.mark(f.c, b.id, 2);
        if (b.eligible
            && space.engaged(b)
            && f.c.pulls.merge(b.id, actual, Double::sum) >= d("contribution.pull"))
          f.c.contribute();
      }
    }
  }

  void contact(Shot s, Body b, Vec3 hit) {
    int prior = s.hits.getOrDefault(b.id, 0);
    if (prior > 0 && (s.orbit == null || prior >= i("s1.orbitHits"))) return;
    double amount = s.power;
    if (s.kind == 1)
      amount *=
          prior == 0
              ? max(d("s1.pierceMin"), pow(d("s1.pierceDecay"), s.pierced++))
              : d("s1.orbitRehit");
    s.hits.put(b.id, prior + 1);
    damage.merge(hit(s.c, b, s.step), amount, Double::sum);
    hit =
        new Vec3(
            clamp(hit.x, b.box.minX, b.box.maxX),
            clamp(hit.y, b.box.minY, b.box.maxY),
            clamp(hit.z, b.box.minZ, b.box.maxZ));
    Vec3 body = b.center().subtract(hit);
    Vec3 point = hit.add(body.normalize().scale(min(d("hit.bodyDepth"), body.length())));
    s.trigger(Trigger.HIT, point, point, 1, b.id);
    if (s.kind == 3) s.gone = true;
  }

  void orbit(Shot s) {
    Field f = s.orbit;
    int t = now - s.orbitStart, period = i("s2.orbitPeriod");
    if (!f.active() || t >= i("s1.orbitHits") * period) {
      s.gone = true;
      return;
    }
    double rad = d("s2.orbitReach");
    s.dir = turn(new Vec3(1, 0, 0), 2 * PI * t / period);
    s.p = f.p.add(s.dir.scale(rad * .62));
    if (t % period == 0) {
      for (Body b : space.enemies(around(f.p, rad)))
        if (b.center().distanceTo(f.p) <= rad
            && space.wall(f.p, b.center()) > f.p.distanceTo(b.center())) contact(s, b, b.center());
    }
  }

  void advance(Shot s) {
    if (s.gone || !space.loaded(s.p)) {
      s.gone = true;
      return;
    }
    s.locked = false;
    if (s.stopped < i("s6.maxObjectFrozenTicks"))
      for (Field f : fields)
        if (f.holds(s.p) && f.affects(s.c)) {
          s.locked = true;
          s.stopped++;
          if (s.orbit != null) s.orbitStart++;
          s.delay = 0;
          return;
        }
    if (s.delay > 0) {
      s.delay--;
      return;
    }
    if (s.brand!=null) {
      for (Body marked:space.enemies(around(s.goal,5))) {
        if (!marked.id.equals(s.brand)) continue;
        Vec3 v=marked.center().subtract(s.p);
        if (v.length()<=s.range && space.loaded(marked.center())
            && space.wall(s.p,marked.center())>v.length()) s.dir=unit(v,s.dir);
        break;
      }
      s.brand=null;
    }
    if (s.orbit != null) {
      orbit(s);
      return;
    }
    Field pull = null;
    double dist = Double.POSITIVE_INFINITY;
    for (Field f : fields)
      if (f.kind == 2
          && f.active()
          && f != s.escape
          && f.affects(s.c)
          && s.p.distanceTo(f.p) < min(dist,Fusion.fieldRadius(this,f))) {
        dist = s.p.distanceTo(f.p);
        pull = f;
      }
    if (pull != null) {
      if (s.kind == 3)
        s.dir = unit(s.dir.add(pull.p.subtract(s.p).normalize().scale(d("s2.projTurn"))), s.dir);
      else if (dist <= d("s2.captureRadius") && space.open(pull.p, d("s2.minRoom"))) {
        int occupied = 0;
        for (Shot q : shots) if (q.orbit == pull && !q.gone) occupied++;
        if (occupied < i("s2.captureMax")) {
          s.orbit = pull;
          s.orbitStart = now;
          orbit(s);
          return;
        }
      }
    }
    double step = min(s.range, d(s.kind == 1 ? "s1.speed" : "s3.speed"));
    while (step > 1e-6 && !s.gone) {
      Vec3 end = s.p.add(s.dir.scale(step));
      if (!space.loaded(end)) {
        s.gone = true;
        break;
      }
      Crossing g =
          now >= s.passAt && s.passes < i("s5.maxPass")
              ? gate(s.p, end, false, s.c.book, s.c.owner)
              : null;
      double wall = space.wall(s.p, end), toGate = g == null ? Double.POSITIVE_INFINITY : g.dist;
      double len = min(step, min(wall, toGate));
      Vec3 to = s.p.add(s.dir.scale(len));
      boolean slash = s.kind == 1;
      Vec3 side = side(s.dir);
      Vec3 width =
          slash
              ? new Vec3(
                  abs(side.x) * d("s1.halfWidth") + .08, .4, abs(side.z) * d("s1.halfWidth") + .08)
              : new Vec3(1, 1, 1).scale(d("s3.radius"));
      record Candidate(Body b, double dist) {}
      List<Candidate> contacts = new ArrayList<>();
      for (Body b : space.enemies(new AABB(s.p, to).inflate(width.x, width.y, width.z))) {
        if (s.hits.containsKey(b.id)) continue;
        double t = clip(b.box.inflate(width.x, width.y, width.z), s.p, to);
        if (t <= step && t < wall && t < toGate) {
          Vec3 v = s.p.add(s.dir.scale(t));
          if (slash && space.wall(v, b.center()) <= v.distanceTo(b.center())) continue;
          contacts.add(new Candidate(b, t));
        }
      }
      contacts.sort(Comparator.comparingDouble(Candidate::dist));
      for (var h : contacts) {
        contact(s, h.b, s.p.add(s.dir.scale(h.dist)));
        if (s.gone) break;
      }
      s.range -= len;
      step -= len;
      s.p = to;
      if (s.gone || wall <= len || s.range <= 1e-6) {
        s.gone = true;
        break;
      }
      if (g != null && toGate <= len) {
        s.p = g.map(to);
        s.dir = turn(s.dir, g.rotation());
        s.passes++;
        s.passAt = now + i("s5.passCooldownTicks");
        if (!space.loaded(s.p) || space.wall(s.p, s.p.add(s.dir.scale(.12))) <= .12) s.gone = true;
      } else break;
    }
  }

  void cancel(UUID actor, boolean death) {
    echoes.removeIf(e -> e.parent.owner.equals(actor));
    evasions.removeIf(e -> e.actor.equals(actor));
    for (Cast c : casts)
      if (c.owner.equals(actor)) {
        c.dead = true;
        c.fusion.clear();
        c.queue.clear();
      }
    for (Field f : fields)
      if (f.c.owner.equals(actor)) {
        f.c.dead = true;
        f.end = min(f.end, now + (death ? 20 : 0));
      }
    bodies.removeIf(c -> c.owner.equals(actor));
    if (!death) {
      shots.removeIf(s -> s.c.owner.equals(actor));
      casts.removeIf(c -> c.owner.equals(actor));
      fields.removeIf(f -> f.c.owner.equals(actor));
      for (var z : List.copyOf(frozen.values())) if (z.f.c.owner.equals(actor)) free(z.body.id);
      users.remove(actor);
      previous.remove(actor);
      transit.remove(actor);
    }
  }

  void tick() {
    transit.values().removeIf(t -> t <= now);
    immune.values().removeIf(t -> t <= now);
    for (Field f : fields) {
      if (!space.loaded(f.p) || !space.loaded(f.exit)) f.end = now;
      if (f.kind == 5 && f.start == now && !f.c.dead) f.out = space.aim(f.c.owner).look;
      if (f.kind == 6 && !f.released && now == f.releaseAt())
        space.effect(new Flash(26, f.p, UP, f.c, f.step, 0));
    }
    fields.removeIf(f -> f.end <= now);
    echoes.removeIf(Repeat::tick);
    for (Cast c : casts) {
      if (now - c.born >= i("limit.lifeTicks")) {
        c.queue.clear();
        c.fusion.clear();
        shots.removeIf(s -> s.c == c);
        System.err.println("Aetherfall | expired " + c.plan.code);
      }
      for (Event e : List.copyOf(c.queue))
        if (e.at <= now) {
          c.queue.remove(e);
          fire(c, e);
        }
    }
    evasions.removeIf(
        e -> {
          if (e.expires < now || e.cast.dead || e.cast.book.evade > 0) return true;
          if (!space.threatened(e.actor, e.from, e.to)) return false;
          e.cast.book.evade = i("contribution.gapTicks");
          e.cast.contribute();
          return true;
        });
    for (Cast c : casts) if (c.fusion.waiting()) c.fusion.tick();
    control();
    for (Shot s : shots) advance(s);
    for (Cast c : bodies) {
      c.ride();
      c.follow();
    }
    shots.removeIf(s -> s.gone);
    Set<Hit> earned = Set.copyOf(damage.keySet());
    cuts.forEach((hit, amount) -> damage.merge(hit, amount, Double::sum));
    cuts.clear();
    for (var h : damage.entrySet()) {
      Hit hit = h.getKey();
      striking = hit.cast;
      if (space.damage(hit.cast, hit.target, h.getValue(), ingredients.getOrDefault(hit, 0))
          && hit.eligible
          && earned.contains(hit)) hit.cast.contribute();
    }
    damage.clear();
    ingredients.clear();
    striking = null;
    for (Cast c : casts)
      if (c.queue.isEmpty() && !c.fusion.waiting() && shots.stream().noneMatch(s -> s.c == c)) c.finish();
    casts.removeIf(c -> c.finished);
    now++;
    bodies.removeIf(c -> c.rest() <= 0);
  }
}
