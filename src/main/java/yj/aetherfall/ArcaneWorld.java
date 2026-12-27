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

  record Flash(int kind, Vec3 p, Vec3 dir, int stage) {}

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
  final Map<UUID, Freeze> frozen = new HashMap<>();
  final Map<UUID, Integer> immune = new HashMap<>(), transit = new HashMap<>();
  final Map<UUID, Vec3> previous = new HashMap<>();
  final Map<UUID, Grimoire.Book> users = new HashMap<>();

  record Evasion(Cast cast, UUID actor, Vec3 from, Vec3 to, int expires) {}

  final List<Evasion> evasions = new ArrayList<>();
  final Map<Hit, Double> damage = new LinkedHashMap<>();

  record Hit(Cast cast, UUID target, boolean eligible) {}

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

    Cast(UUID owner, Grimoire.Book b, Grimoire.Plan p) {
      this.owner = owner;
      book = b;
      plan = p;
      cycle = b.cycle;
    }

    void contribute() {
      if (dead) return;
      useful = true;
      if (finished && !credited) {
        credited = true;
        int plus = book.credit(plan.code, reached, true, cycle);
        if (plus > 0) space.report(owner, plan.code + "   ✦ +" + plus);
      }
    }

    void finish() {
      finished = true;
      if (dead) return;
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
    final int id = next(), born = now, kind, step;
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
          && v.distanceToSqr(p) <= sq(d("s6.radius"));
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
      if (opened || c.dead || step + 1 >= c.plan.n) return;
      opened = true;
      c.queue.add(new Event(wait, step + 1, t, pos, target, dir, weight));
    }
  }

  String cast(UUID actor, Grimoire.Book b, String code) {
    if (!Grimoire.valid(code)) return "영창 형식 오류";
    users.put(actor, b);
    if (!b.mode) return "전투 모드 꺼짐";
    if (code.equals("6") && release(actor)) return "";
    var q = r.new Plan(code);
    int active = 0;
    for (var c : casts) if (c.owner.equals(actor) && !c.dead && c.plan.n > 1) active++;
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
        if (shots.stream().noneMatch(s -> !s.gone && f.affects(s.c) && f.holds(s.p))) continue;
        f.end = now + i("s6.projectileLeadTicks");
        f.released = true;
        any = true;
        for (Freeze z : frozen.values()) if (z.f == f) z.until = min(z.until, f.end);
        fx(26, f.p, UP, 0);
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
      if (!a.bound && !blink(c, a, r.v("s4.dist", ord))) return false;
      life = i("s4.imageTicks");
    } else if (k == 5) {
      double reach = d("s5.range");
      for (int j = 1; j <= ord; j++) reach += d("s5.range") * r.v("repeat.extend", j);
      Vec3 target =
          e.trigger == Trigger.HIT || e.trigger == Trigger.STASIS
              ? pos
              : space.sight(c.owner, reach);
      Vec3 ray = unit(target.subtract(a.eye), a.look);
      if (e.trigger != Trigger.DEPLOY) {
        double entry = min(2, space.wall(a.eye, a.eye.add(ray.scale(2))) - .08);
        if (entry < .5) return false;
        pos = a.eye.add(ray.scale(entry));
      }
      pos = space.gatePoint(c.owner, pos);
      if (pos == null || !space.loaded(pos)) return false;
      double len = min(reach, target.distanceTo(a.eye));
      exit = null;
      for (; len > .5; len -= .5) {
        exit = space.gatePoint(c.owner, a.eye.add(ray.scale(len)));
        if (exit != null) break;
      }
      if (exit == null) return false;
      if (exit.distanceTo(pos) < .75 && ord == 0) return false;
      life = i("s5.lifeTicks");
    } else {
      if (e.trigger == Trigger.BASE) pos = space.sight(c.owner, d("s" + k + ".range"));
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
    }
    c.reached = max(c.reached, n + 1);
    c.activations++;
    c.counts[n]++;
    fx(10 + k, pos, a.look, n);
    if (n + 1 < c.plan.n) {
      Event next =
          c.child[n] =
              new Event(
                  i("deploy.delayTicks"), n + 1, Trigger.DEPLOY, exit, exit, a.look, e.weight);
      c.queue.add(next);
    }
    return true;
  }

  // Origin construction is clipped before launch so that a fan cannot spawn through a wall.
  void fireAttack(Cast c, Event e, boolean echo) {
    int n = e.step, k = c.plan.skill[n], ord = c.plan.ordinal[n];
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
    if (echo || c.counts[n] == 0) fx(10 + k, direct ? e.p : target, axis, n);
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
      if (echo) s.opened = true;
      for (Field f : fields) {
        if (f.c == c && f.holds(src))
          s.trigger(Trigger.STASIS, src, target, i("stasis.triggerTicks"));
        if (slash && direct && deploy && f.kind == 2 && f.p.distanceTo(e.p) < .5) s.escape = f;
      }
      c.spawned++;
      shots.add(s);
    }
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
        for (int n = 0; n <= (twoWay ? 1 : 0); n++) {
          Vec3 p = n == 0 ? f.p : f.exit, normal = n == 0 ? f.forward : f.out;
          normal = unit(normal.multiply(1, 0, 1), new Vec3(0, 0, 1));
          double before = a.subtract(p).dot(normal), after = b.subtract(p).dot(normal);
          if (abs(after - before) < .00001 || before * after > 0) continue;
          double t = before / (before - after), dist = a.distanceTo(b) * t;
          if (a.lerp(b, t).distanceToSqr(p) <= sq(d("s5.gateRadius"))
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

  boolean blink(Cast c, Aim a, double length) {
    Vec3 pos = a.eye, dir = unit(a.movement, a.look);
    // Small crosshair dips while looking at an enemy shouldn't drive a grounded blink into the
    // floor.
    if (dir.y < 0 && dir.y > -.35) dir = dir.multiply(1, 0, 1).normalize();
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
    fx(24, a.eye, pos.subtract(a.eye), 0);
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
        double rad = d(f.kind == 2 ? "s2.radius" : f.kind == 6 ? "s6.radius" : "s5.gateRadius");
        for (Body b : space.enemies(around(f.p, rad))) {
          if (f.p.distanceToSqr(b.center()) > rad * rad) continue;
          bodies.put(b.id, b);
          if (f.kind == 6 && !f.released && now < f.releaseAt() && !immune.containsKey(b.id))
            frozen.computeIfAbsent(b.id, u -> new Freeze(f, b));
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
        step = to.normalize().scale(min(to.length(), speed));
      }
      if (b.resistance == 0
          && !transit.containsKey(b.id)
          && (space.pushed(b) || step.lengthSqr() > 1e-7)) {
        for (Field g : fields)
          if (g.kind == 5
              && g.active()
              && b.center().distanceTo(g.p) <= d("s5.gateRadius")
              && space.transport(
                  b, g.exit.add(turn(b.center().subtract(g.p), g.rotation())), g.rotation())) {
            transit.put(b.id, now + 20);
            fx(25, g.exit, g.out, 0);
            break;
          }
      }
      if (f != null && !transit.containsKey(b.id)) {
        double actual = space.pull(b, step);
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
    damage.merge(new Hit(s.c, b.id, b.eligible), amount, Double::sum);
    hit =
        new Vec3(
            clamp(hit.x, b.box.minX, b.box.maxX),
            clamp(hit.y, b.box.minY, b.box.maxY),
            clamp(hit.z, b.box.minZ, b.box.maxZ));
    Vec3 body = b.center().subtract(hit);
    Vec3 point = hit.add(body.normalize().scale(min(d("hit.bodyDepth"), body.length())));
    s.trigger(Trigger.HIT, point, point, 1);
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
    if (s.orbit != null) {
      orbit(s);
      return;
    }
    Field pull = null;
    double dist = d("s2.radius");
    for (Field f : fields)
      if (f.kind == 2
          && f.active()
          && f != s.escape
          && f.affects(s.c)
          && s.p.distanceTo(f.p) < dist) {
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
    evasions.removeIf(e -> e.actor.equals(actor));
    for (Cast c : casts)
      if (c.owner.equals(actor)) {
        c.dead = true;
        c.queue.clear();
      }
    for (Field f : fields)
      if (f.c.owner.equals(actor)) {
        f.c.dead = true;
        f.end = min(f.end, now + (death ? 20 : 0));
      }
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
      if (f.kind == 6 && !f.released && now == f.releaseAt()) fx(26, f.p, UP, 0);
    }
    fields.removeIf(f -> f.end <= now);
    for (Cast c : casts) {
      if (now - c.born >= i("limit.lifeTicks")) {
        c.queue.clear();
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
    control();
    for (Shot s : shots) advance(s);
    shots.removeIf(s -> s.gone);
    for (var h : damage.entrySet()) {
      Hit hit = h.getKey();
      if (space.damage(hit.cast.owner, hit.target, h.getValue()) && hit.eligible)
        hit.cast.contribute();
    }
    damage.clear();
    for (Cast c : casts)
      if (c.queue.isEmpty() && shots.stream().noneMatch(s -> s.c == c)) c.finish();
    casts.removeIf(c -> c.finished);
    now++;
  }
}
