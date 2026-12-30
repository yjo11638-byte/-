/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.Fusion;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Impact;

final class ArcaneWorld {
    static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    final Space space;
    final Grimoire r;
    int now;
    int seq;
    final ArrayList<Cast> casts = new ArrayList();
    final ArrayList<Field> fields = new ArrayList();
    final ArrayList<Shot> shots = new ArrayList();
    final ArrayList<Cast> bodies = new ArrayList();
    Cast striking;
    final Map<UUID, Freeze> frozen = new HashMap<UUID, Freeze>();
    final Map<UUID, Integer> immune = new HashMap<UUID, Integer>();
    final Map<UUID, Integer> transit = new HashMap<UUID, Integer>();
    final Map<UUID, Vec3> previous = new HashMap<UUID, Vec3>();
    final Map<UUID, Grimoire.Book> users = new HashMap<UUID, Grimoire.Book>();
    final List<Evasion> evasions = new ArrayList<Evasion>();
    final Map<Hit, Double> damage = new LinkedHashMap<Hit, Double>();
    final Map<Hit, Double> cuts = new LinkedHashMap<Hit, Double>();
    final Map<Hit, Integer> ingredients = new HashMap<Hit, Integer>();
    final List<Repeat> echoes = new ArrayList<Repeat>();

    Hit hit(Cast c, Body victim, int step) {
        Hit h = new Hit(c, victim.id, victim.eligible);
        this.ingredients.merge(h, 1 << c.plan.skill[step] - 1, (a, b) -> a | b);
        return h;
    }

    void rememberFinal(Cast c, Event e) {
        if (c.repeats.signum() == 0 || e.step + 1 != c.plan.n) {
            return;
        }
        if (c.repeat == null) {
            c.repeat = new Repeat(this, c);
            this.echoes.add(c.repeat);
        }
        c.repeat.volley.add(e);
        c.repeat.due = this.now + 6;
    }

    ArcaneWorld(Grimoire r, Space space) {
        this.space = space;
        this.r = r;
    }

    double d(String key) {
        return this.r.d(key);
    }

    int i(String key) {
        return this.r.i(key);
    }

    int next() {
        return ++this.seq;
    }

    void fx(int kind, Vec3 p, Vec3 dir, int stage) {
        this.space.effect(new Flash(kind, p, dir, stage));
    }

    void birth(Cast c, Event e, Vec3 p, Vec3 dir, Vec3 at, boolean direct) {
        int n = e.step;
        int how = e.trigger.ordinal() | (direct ? 4 : 0);
        this.space.effect(new Flash(10 + c.plan.skill[n], p, dir, c, n, how));
        if (n > 0) {
            this.space.effect(new Flash(28, e.p, at.subtract(e.p), c, n, how));
        }
        if (c.plan.n > 1) {
            c.fusion.link(e, at, dir);
        }
    }

    static Vec3 unit(Vec3 v, Vec3 fallback) {
        return v.lengthSqr() < 1.0E-8 ? fallback : v.normalize();
    }

    static Vec3 side(Vec3 dir) {
        return ArcaneWorld.unit(dir.cross(UP), new Vec3(1.0, 0.0, 0.0));
    }

    static Vec3 turn(Vec3 dir, double radians) {
        return dir.yRot((float)radians);
    }

    static double angle(Vec3 dir) {
        return Math.atan2(dir.x, dir.z);
    }

    static double sq(double x) {
        return x * x;
    }

    static AABB around(Vec3 v, double rad) {
        return new AABB(v, v).inflate(rad);
    }

    static double clip(AABB box, Vec3 from, Vec3 to) {
        if (box.contains(from)) {
            return 0.0;
        }
        Optional p = box.clip(from, to);
        return p.isPresent() ? from.distanceTo((Vec3)p.get()) : Double.POSITIVE_INFINITY;
    }

    String cast(UUID actor, Grimoire.Book b, String code) {
        if (!Grimoire.valid(code)) {
            return "\uc601\ucc3d \ud615\uc2dd \uc624\ub958";
        }
        this.users.put(actor, b);
        if (!b.mode) {
            return "\uc804\ud22c \ubaa8\ub4dc \uaebc\uc9d0";
        }
        if (code.equals("6") && this.release(actor)) {
            return "";
        }
        Grimoire grimoire = this.r;
        Objects.requireNonNull(grimoire);
        Grimoire.Plan q = new Grimoire.Plan(grimoire, code);
        int active = 0;
        for (Cast c : this.casts) {
            if (!c.owner.equals(actor) || c.dead || c.echo || c.plan.n <= 1) continue;
            ++active;
        }
        String err = b.reject(q, active);
        if (!err.isEmpty()) {
            return err;
        }
        Aim a = this.space.aim(actor);
        Cast c = new Cast(this, actor, b, q);
        if (!this.fire(c, new Event(this, 0, 0, Trigger.BASE, a.eye, a.eye, a.look, 1))) {
            return "\ub9c9\ud78c \uacf5\uac04 \u00b7 \uc18c\ubaa8 \uc5c6\uc74c";
        }
        c.ticket = b.pay(q);
        this.casts.add(c);
        if (q.n == 1 && (q.skill[0] == 1 || q.skill[0] == 3)) {
            for (Field f : this.fields) {
                if (f.kind != 4 || !f.active() || f.step + 1 != f.c.plan.n || !f.c.owner.equals(actor)) continue;
                f.end = this.now;
                this.fireAttack(c, new Event(this, 0, 0, Trigger.BASE, f.p, f.p, a.look, 1), true);
                break;
            }
        }
        return "";
    }

    boolean release(UUID owner) {
        boolean any = false;
        for (Field f : this.fields) {
            if (f.kind != 6 || !f.c.owner.equals(owner) || this.now >= f.releaseAt() || f.released || !f.c.fusion.heldBy(f) && this.shots.stream().noneMatch(s -> !s.gone && f.affects(s.c) && f.holds(s.p))) continue;
            f.end = this.now + this.i("s6.projectileLeadTicks");
            f.released = true;
            any = true;
            for (Freeze z : this.frozen.values()) {
                if (z.f != f) continue;
                z.until = Math.min(z.until, f.end);
            }
            this.space.effect(new Flash(26, f.p, UP, f.c, f.step, 0));
        }
        return any;
    }

    boolean fire(Cast c, Event e) {
        Object at;
        int life;
        Object pos;
        int n = e.step;
        int k = c.plan.skill[n];
        int ord = c.plan.ordinal[n];
        if (c.dead || !this.space.loaded(e.p) || c.activations >= this.i("limit.activations")) {
            return false;
        }
        if (k == 1 || k == 3) {
            this.fireAttack(c, e, false);
            return true;
        }
        if (c.counts[n] > 0) {
            Event pending = c.child[n];
            if (pending != null && pending.at > this.now) {
                pending.weight += e.weight;
            }
            return true;
        }
        Aim a = this.space.aim(c.owner);
        Object exit = pos = e.trigger == Trigger.STASIS ? e.target : e.p;
        if (k == 4) {
            pos = exit = a.eye;
            if (c.plan.n > 1) {
                c.fusion.prepareDash(n, a.eye);
            }
            if (!a.bound && !this.blink(c, n, a, this.r.v("s4.dist", ord)) && n == 0) {
                return false;
            }
            life = this.i("s4.imageTicks");
        } else if (k == 5) {
            Vec3 target;
            double reach = this.d("s5.range");
            for (int j = 1; j <= ord; ++j) {
                reach += this.d("s5.range") * this.r.v("repeat.extend", j);
            }
            Object pair = this.mouths(c.owner, a, (Vec3)(e.trigger == Trigger.DEPLOY ? pos : null), target = e.trigger == Trigger.HIT || e.trigger == Trigger.STASIS ? pos : this.space.sight(c.owner, reach), reach, ord > 0);
            if (pair == null && (e.trigger != Trigger.BASE || c.plan.n > 1 && !this.space.enemies(ArcaneWorld.around(target, 0.5)).isEmpty())) {
                pair = this.lead(c.owner, a, (Vec3)(e.trigger == Trigger.DEPLOY ? pos : null), target, reach);
            }
            if (pair == null) {
                return false;
            }
            pos = pair[0];
            exit = pair[1];
            life = this.i("s5.lifeTicks");
        } else {
            pos = e.trigger == Trigger.BASE ? this.space.spellSight(c.owner, this.d("s" + k + ".range"), k) : c.fusion.deployFromEcho(n, (Vec3)pos);
            exit = pos;
            int n2 = life = k == 2 ? this.i("s2.lifeTicks") : this.i("s6.durationTicks");
        }
        if (!this.space.loaded((Vec3)pos) || !this.space.loaded((Vec3)exit)) {
            return false;
        }
        Field same = null;
        Field first = null;
        int count = 0;
        for (Field f : this.fields) {
            if (f.kind != k || f.end <= this.now || !f.c.owner.equals(c.owner)) continue;
            if (first == null) {
                first = f;
            }
            ++count;
            if (k == 4 || f.c != c || f.released || !(f.exit.distanceTo((Vec3)pos) < this.d("merge.distance"))) continue;
            same = f;
        }
        if (same != null) {
            ++same.layers;
            same.step = n;
            same.end = Math.min(same.start + life * 2, same.end + (int)Math.round((double)life * this.r.v("repeat.extend", ord)));
            if (k == 5) {
                same.exit = exit;
                same.out = a.look;
            } else {
                exit = same.p;
            }
            if (k == 6) {
                for (Freeze z : this.frozen.values()) {
                    if (z.f != same) continue;
                    z.extend();
                }
            }
        } else {
            if (count >= (k == 4 ? 1 : this.i("limit.fields"))) {
                first.end = this.now;
            }
            Field f = new Field(this, c, k, n, (Vec3)pos, (Vec3)exit, a.look, life);
            if (k == 4 && n + 1 < c.plan.n) {
                f.end = this.now + this.i("deploy.delayTicks");
            }
            this.fields.add(f);
            same = f;
        }
        c.reached = Math.max(c.reached, n + 1);
        ++c.activations;
        int n3 = n;
        c.counts[n3] = c.counts[n3] + 1;
        Object object = at = k == 4 ? this.space.aim((UUID)c.owner).eye : pos;
        if (k == 5 && exit.distanceToSqr(e.p) < pos.distanceToSqr(e.p)) {
            at = exit;
        }
        c.fusion.remember(n, same, (Vec3)at);
        this.rememberFinal(c, e);
        this.birth(c, e, (Vec3)pos, a.look, (Vec3)at, false);
        c.settle(n, (Vec3)exit, a.look);
        if (n + 1 < c.plan.n) {
            Event next = c.child[n] = new Event(this, this.i("deploy.delayTicks"), n + 1, Trigger.DEPLOY, (Vec3)exit, (Vec3)exit, a.look, e.weight);
            c.queue.add(next);
        }
        return true;
    }

    Vec3[] mouths(UUID owner, Aim a, Vec3 from, Vec3 target, double reach, boolean again) {
        Vec3[] vec3Array;
        Vec3 ray = ArcaneWorld.unit(target.subtract(a.eye), a.look);
        Vec3 in = from;
        Vec3 out = null;
        if (in == null) {
            double entry = Math.min(2.0, this.space.wall(a.eye, a.eye.add(ray.scale(2.0))) - 0.08);
            if (entry < 0.5) {
                return null;
            }
            in = a.eye.add(ray.scale(entry));
        }
        if ((in = this.space.gatePoint(owner, in)) == null || !this.space.loaded(in)) {
            return null;
        }
        for (double len = Math.min(reach, target.distanceTo(a.eye)); len > 0.5 && out == null; len -= 0.5) {
            out = this.space.gatePoint(owner, a.eye.add(ray.scale(len)));
        }
        if (out == null || out.distanceTo(in) < 0.75 && !again) {
            vec3Array = null;
        } else {
            Vec3[] vec3Array2 = new Vec3[2];
            vec3Array2[0] = in;
            vec3Array = vec3Array2;
            vec3Array2[1] = out;
        }
        return vec3Array;
    }

    Vec3[] lead(UUID owner, Aim a, Vec3 from, Vec3 target, double reach) {
        Vec3 goal;
        Vec3 vec3 = goal = from == null ? target : from;
        if (from != null && from.distanceTo(a.eye) >= 0.75 && target.distanceTo(a.eye) < 0.75) {
            Vec3 in = this.space.gatePoint(owner, from);
            Vec3 out = this.space.gatePoint(owner, a.eye);
            if (in != null && out != null && out.distanceTo(in) >= 0.75) {
                return new Vec3[]{in, out};
            }
        }
        Vec3 ray = ArcaneWorld.unit(goal.subtract(a.eye), a.look);
        Vec3 level = ArcaneWorld.unit(ray.multiply(1.0, 0.0, 1.0), ArcaneWorld.unit(a.look.multiply(1.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0)));
        for (Vec3 way : new Vec3[]{ray, level, level.scale(-1.0)}) {
            double far = way == ray ? Math.min(reach, Math.max(1.25, goal.distanceTo(a.eye))) : 1.25;
            double free = Math.min(reach, this.space.wall(a.eye, a.eye.add(way.scale(reach))) - 0.08);
            for (double entry = Math.min(Math.min(2.0, far - 0.75), free); entry >= 0.5; entry -= 0.25) {
                Vec3 in = this.space.gatePoint(owner, a.eye.add(way.scale(entry)));
                if (in == null || !this.space.loaded(in)) continue;
                int j = 0;
                while ((double)j <= reach * 4.0) {
                    Vec3 out;
                    double len = far + (double)((j % 2 == 1 ? 1 : -1) * (j + 1) / 2) * 0.5;
                    if (!(len < entry + 0.5) && (!(len > free) || j <= 0 && way == ray) && (out = this.space.gatePoint(owner, a.eye.add(way.scale(len)))) != null && this.space.loaded(out) && out.distanceTo(in) >= 0.75) {
                        return new Vec3[]{in, out};
                    }
                    ++j;
                }
            }
        }
        return null;
    }

    void fireAttack(Cast c, Event e, boolean echo) {
        int count;
        boolean direct;
        boolean deploy;
        int n = e.step;
        int k = c.plan.skill[n];
        int ord = c.plan.ordinal[n];
        int parent = c.fusion.skill(n - 1);
        boolean slash = k == 1;
        boolean base = e.trigger == Trigger.BASE;
        boolean bl = deploy = e.trigger == Trigger.DEPLOY;
        if (!echo && c.counts[n] >= c.plan.cap[n]) {
            if (slash) {
                this.shots.stream().filter(s -> s.c == c && s.step == n && !s.opened && !s.gone).min(Comparator.comparingInt(s -> s.weight)).ifPresent(s -> s.weight += e.weight);
            }
            return;
        }
        if (c.activations >= this.i("limit.activations")) {
            return;
        }
        ++c.activations;
        c.reached = Math.max(c.reached, n + 1);
        Aim a = this.space.aim(c.owner);
        Vec3 target = base || deploy ? this.space.spellSight(c.owner, this.d("s" + k + ".range"), k) : e.target;
        boolean bl2 = direct = base || deploy && e.p.distanceTo(target) >= this.d("converge.minDistance") || e.trigger == Trigger.STASIS && e.p.distanceTo(target) > this.d("s3.ringRadius") + 1.5;
        if (!direct && deploy) {
            target = e.p;
        }
        Vec3 axis = direct ? ArcaneWorld.unit(target.subtract(e.p), a.look) : (deploy ? a.look : e.dir);
        int n2 = count = slash ? 1 : e.weight * (int)this.r.v("s3.mult", ord);
        if (!echo) {
            count = Math.min(count, c.plan.cap[n] - c.counts[n]);
        }
        if (!echo) {
            this.rememberFinal(c, e);
        }
        if (echo || c.counts[n] == 0) {
            this.birth(c, e, direct ? e.p : target, axis, direct ? e.p : target, direct);
            if (!echo) {
                c.settle(n, direct ? e.p : target, a.look);
            }
        }
        block0: for (int j = 0; j < count; ++j) {
            double reach;
            Vec3 origin;
            double power;
            int n3;
            if (echo) {
                n3 = j;
            } else {
                int n4 = n;
                int n5 = c.counts[n4];
                n3 = n5;
                c.counts[n4] = n5 + 1;
            }
            int idx = n3;
            double d = slash ? this.d("s1.damage") * (c.plan.split[n] ? this.d("s1.branchDamage") : 1.0) : (power = this.d("s3.damage") * this.r.v("s3.genDamage", ord));
            if (echo) {
                power *= this.d("s4.echoPower");
            }
            Vec3 src = origin = direct ? e.p : target;
            Vec3 dest = target;
            int delay = direct ? (base || slash ? 0 : 2) : this.i("hit.bloomTicks");
            double d2 = reach = slash ? this.d("s1.range") : this.d("s3.range");
            if (slash && !direct) {
                Vec3 v = ArcaneWorld.turn(axis, idx == 0 ? 0.0 : (double)(idx % 2 == 1 ? 1 : -1) * Math.PI / 3.0);
                if (parent == 1) {
                    v = ArcaneWorld.turn(Fusion.flat(axis), 1.5707963267948966);
                }
                if (parent == 5) {
                    v = v.scale(-1.0);
                }
                if (parent == 6) {
                    v = ArcaneWorld.turn(Fusion.flat(v), -0.7853981633974483);
                }
                src = target.subtract(v.scale(this.d("s1.crossDistance")));
                reach = this.d("s1.crossDistance") + this.d(c.plan.split[n] ? "s1.branchTail" : "s1.crossTail");
            } else if (!slash) {
                double turn = (double)idx * 2.39996322973 + (double)ord * 0.72;
                if (direct) {
                    src = origin.add(ArcaneWorld.side(axis).scale(((double)(idx % 6) - 2.5) * 0.45)).add(0.0, 0.3 + 0.12 * (double)(idx % 5), 0.0);
                } else {
                    double h = Math.toRadians(18.0 + 44.0 * (((double)idx * 0.618034 + (double)ord * 0.14) % 1.0));
                    src = origin.add(new Vec3(Math.cos(h) * Math.cos(turn), Math.sin(h), Math.cos(h) * Math.sin(turn)).scale(this.d("s3.ringRadius")));
                    reach = this.d("s3.ringRadius") + this.d("s3.ringTail");
                }
                if (parent == 1) {
                    double blade = ((double)(idx % 6) - 2.5) * 0.95;
                    src = origin.add(ArcaneWorld.side(axis).scale(blade)).add(0.0, 1.1 + 0.28 * blade, 0.0);
                } else if (parent == 2 && !direct) {
                    double a0 = (double)idx * Math.PI / 3.0 + (double)ord * 0.35;
                    src = origin.add(ArcaneWorld.turn(Fusion.flat(axis), a0).scale(this.d("s3.ringRadius") * 0.87)).add(0.0, 1.25 + 0.28 * (double)(idx % 3), 0.0);
                } else if (parent == 4 || parent == 5) {
                    double wing = idx % 2 == 0 ? 1.0 : -1.0;
                    src = origin.add(ArcaneWorld.side(axis).scale(wing * (1.4 + 0.4 * (double)(idx % 3)))).add(0.0, 0.56 + 0.42 * (double)(idx % 3), 0.0);
                    if (parent == 5) {
                        src = src.add(Fusion.flat(axis).scale(wing * 1.45));
                    }
                }
                double spread = this.r.v("s3.scatter", ord) * Math.sqrt(((double)((idx * 37 + c.id * 13) % 97) + 0.5) / 97.0);
                Vec3 forward = ArcaneWorld.unit(target.subtract(src), a.look);
                dest = dest.add(ArcaneWorld.side(forward).scale(spread * Math.cos(turn))).add(ArcaneWorld.side(forward).cross(forward).scale(spread * Math.sin(turn)));
            }
            if (origin.distanceToSqr(src) > 0.001) {
                double obstacle = this.space.wall(origin, src);
                if (obstacle < src.distanceTo(origin)) {
                    src = origin.add(ArcaneWorld.unit(src.subtract(origin), a.look).scale(Math.max(0.0, obstacle - 0.12)));
                }
                if (!this.space.loaded(src) || !direct && src.distanceTo(origin) < 0.65) continue;
            }
            if (c.spawned >= this.i("limit.projectiles") || this.shots.size() >= this.i("limit.dimension")) {
                for (Shot s2 : this.shots) {
                    if (s2.c != c || s2.step != n || s2.gone) continue;
                    s2.power += power;
                    s2.weight = s2.weight + (slash ? e.weight : 1);
                    continue block0;
                }
                continue;
            }
            Shot s3 = new Shot(this, c, n, src, dest, target, slash ? e.weight : 1, delay, reach, power);
            if (k == 3 && parent == 1 && (idx % 6 == 2 || idx % 6 == 3)) {
                s3.brand = e.struck;
            }
            if (echo) {
                s3.opened = true;
            }
            for (Field f : this.fields) {
                if ((f.c == c || c.echo && c.fusion.has(f)) && f.holds(src)) {
                    s3.trigger(Trigger.STASIS, src, target, this.i("stasis.triggerTicks"));
                }
                if (f.kind != 2 || !(direct && deploy && f.p.distanceTo(e.p) < 0.5) && (f.c != c && (!c.echo || !c.fusion.has(f)) || slash || !(f.p.distanceToSqr(target) < ArcaneWorld.sq(this.d("s2.radius"))))) continue;
                s3.escape = f;
            }
            ++c.spawned;
            this.shots.add(s3);
        }
        if (n == 0 && !echo) {
            c.ride();
        }
    }

    Crossing gate(Vec3 a, Vec3 b, boolean twoWay, Grimoire.Book book, UUID owner) {
        Crossing best = null;
        for (Field f : this.fields) {
            if (f.kind != 5 || !f.active() || book != null && book.ignore && !owner.equals(f.c.owner)) continue;
            for (int n = 0; n <= (twoWay || f.layers > 1 && owner.equals(f.c.owner) ? 1 : 0); ++n) {
                Vec3 p = n == 0 ? f.p : f.exit;
                Vec3 normal = n == 0 ? f.forward : f.out;
                normal = ArcaneWorld.unit(normal.multiply(1.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0));
                double before = a.subtract(p).dot(normal);
                double after = b.subtract(p).dot(normal);
                if (Math.abs(after - before) < 1.0E-5 || before * after > 0.0) continue;
                double t = before / (before - after);
                double dist = a.distanceTo(b) * t;
                if (!(a.lerp(b, t).distanceToSqr(p) <= ArcaneWorld.sq(Fusion.fieldRadius(this, f))) || best != null && !(dist < best.dist)) continue;
                best = new Crossing(f, n == 1, dist);
            }
        }
        return best;
    }

    void survive(Cast c, UUID id, Vec3 start, Vec3 end) {
        if (c.dead || c.book.evade > 0) {
            return;
        }
        if (!c.owner.equals(id)) {
            if (this.space.engaged(id)) {
                c.contribute();
            }
            return;
        }
        boolean ok = this.space.threatened(id, start, end);
        for (Body b : this.space.enemies(ArcaneWorld.around(start, this.d("contribution.close")))) {
            double near = b.center().distanceTo(start);
            if (!b.eligible || !this.space.engaged(b) || !(near <= this.d("contribution.close")) || !(b.center().distanceTo(end) - near >= this.d("contribution.evade"))) continue;
            ok = true;
            break;
        }
        if (ok) {
            c.book.evade = this.i("contribution.gapTicks");
            c.contribute();
        } else if (start.distanceToSqr(end) > 1.0) {
            this.evasions.add(new Evasion(c, id, start, end, this.now + this.i("contribution.windowTicks")));
        }
    }

    boolean blink(Cast c, int n, Aim a, double length) {
        Vec3 dir = ArcaneWorld.unit(a.movement, a.look);
        Vec3 level = ArcaneWorld.unit(dir.multiply(1.0, 0.0, 1.0), ArcaneWorld.unit(a.look.multiply(1.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0)));
        if (dir.y < 0.0 && dir.y > -0.35) {
            dir = level;
        }
        if (this.dash(c, n, a, length, dir)) {
            return true;
        }
        if (dir.y < 0.0 && this.dash(c, n, a, length, level)) {
            return true;
        }
        if (n == 0) {
            return false;
        }
        Vec3 side = level.cross(UP);
        boolean left = this.room(c.owner, a.eye, side.scale(-1.0), length) > this.room(c.owner, a.eye, side, length);
        return this.dash(c, n, a, length, left ? side.scale(-1.0) : side) || this.dash(c, n, a, length, level.scale(-1.0));
    }

    double room(UUID owner, Vec3 eye, Vec3 dir, double length) {
        double free = Math.min(length, this.space.wall(eye, eye.add(dir.scale(length))));
        double at = 0.0;
        while (at + 0.5 <= free && this.space.safe(owner, eye.add(dir.scale(at + 0.5)))) {
            at += 0.5;
        }
        return at;
    }

    boolean dash(Cast c, int n, Aim a, double length, Vec3 dir) {
        Vec3 pos = a.eye;
        double rot = 0.0;
        Crossing crossed = null;
        for (double left = length; left > 1.0E-4; left -= 0.5) {
            Crossing gate;
            Vec3 step = pos.add(dir.scale(Math.min(left, 0.5)));
            Crossing crossing = gate = crossed == null && this.now >= this.transit.getOrDefault(c.owner, 0) ? this.gate(pos, step, true, c.book, c.owner) : null;
            if (!this.space.safe(c.owner, step) || this.space.wall(pos, step) <= pos.distanceTo(step)) break;
            if (gate != null) {
                if (!this.space.safe(c.owner, gate.map(step))) break;
                step = gate.map(step);
                rot = gate.rotation();
                dir = ArcaneWorld.turn(dir, rot);
                crossed = gate;
            }
            pos = step;
        }
        if (pos.distanceToSqr(a.eye) < 0.001 || !this.space.move(c.owner, pos, rot)) {
            return false;
        }
        this.previous.put(c.owner, pos);
        if (crossed != null) {
            this.transit.put(c.owner, this.now + this.i("s5.playerCooldownTicks"));
            this.survive(crossed.field.c, c.owner, a.eye, pos);
            this.fx(25, pos, dir, 0);
        }
        this.survive(c, c.owner, a.eye, pos);
        this.space.effect(new Flash(24, a.eye, pos.subtract(a.eye), c, n, 0));
        return true;
    }

    void walk(UUID player) {
        Vec3 end = this.space.aim((UUID)player).eye;
        Vec3 start = this.previous.put(player, end);
        if (start == null || end.distanceToSqr(start) > 16.0 || this.now < this.transit.getOrDefault(player, 0)) {
            return;
        }
        Crossing crossing = this.gate(start, end, true, this.users.get(player), player);
        if (crossing == null) {
            return;
        }
        Vec3 out = crossing.map(end);
        if (this.space.safe(player, out) && this.space.move(player, out, crossing.rotation())) {
            this.previous.put(player, out);
            this.transit.put(player, this.now + this.i("s5.playerCooldownTicks"));
            this.survive(crossing.field.c, player, start, out);
            this.fx(25, out, UP, 0);
        }
    }

    void free(UUID id) {
        Freeze z = this.frozen.remove(id);
        if (z != null) {
            this.immune.put(id, this.now + this.i("s6.immunityTicks"));
        }
    }

    void control() {
        for (Freeze z : List.copyOf(this.frozen.values())) {
            if (this.now < z.until && z.f.active() && this.space.loaded(z.body.center())) continue;
            this.free(z.body.id);
        }
        HashMap<UUID, Field> strongest = new HashMap<UUID, Field>();
        HashMap<UUID, Body> bodies = new HashMap<UUID, Body>();
        for (Field f : this.fields) {
            if (!f.active() || f.kind == 4) continue;
            double rad = Fusion.fieldRadius(this, f);
            for (Body b : this.space.enemies(ArcaneWorld.around(f.p, rad))) {
                Field old;
                if (f.p.distanceToSqr(b.center()) > rad * rad) continue;
                bodies.put(b.id, b);
                if (f.kind == 6 && !f.released && this.now < f.releaseAt() && !this.immune.containsKey(b.id)) {
                    this.frozen.computeIfAbsent(b.id, u -> {
                        this.space.mark(f.c, b.id, 6);
                        return new Freeze(this, f, b);
                    });
                }
                if (f.kind != 2 || !(b.resistance < this.d("s2.immovableResist")) || (old = (Field)strongest.get(b.id)) != null && !(old.p.distanceToSqr(b.center()) > f.p.distanceToSqr(b.center()))) continue;
                strongest.put(b.id, f);
            }
        }
        for (Freeze z : this.frozen.values()) {
            if (!z.body.eligible || !this.space.engaged(z.body) || this.now - z.since + 1 < this.i("contribution.freezeTicks")) continue;
            z.f.c.contribute();
        }
        for (Body b : bodies.values()) {
            if (this.frozen.containsKey(b.id)) continue;
            Field f = (Field)strongest.get(b.id);
            Vec3 step = Vec3.ZERO;
            if (f != null) {
                double spin;
                Vec3 to = f.p.subtract(b.center());
                double speed = this.d("s2.pullSpeed") * Math.pow(1.0 - b.resistance, this.d("s2.resistPower")) * Math.min(1.0, this.d("s2.captureRadius") / Math.max(0.001, to.length()));
                int parent = f.c.fusion.skill(f.step - 1);
                double d = f.layers > 1 ? Math.min(0.88, 0.34 * (double)f.layers) : (parent == 5 ? -0.58 : (spin = parent == 3 ? 0.35 : 0.0));
                if (parent == 1) {
                    Vec3 axis = ArcaneWorld.side(f.forward);
                    to = to.subtract(axis.scale(0.64 * axis.dot(to)));
                }
                step = ArcaneWorld.turn(to.normalize(), spin).scale(Math.min(to.length(), speed));
            }
            if (b.resistance == 0.0 && !this.transit.containsKey(b.id) && (this.space.pushed(b) || step.lengthSqr() > 1.0E-7)) {
                for (Field g : this.fields) {
                    if (g.kind != 5 || !g.active() || !(b.center().distanceTo(g.p) <= Fusion.fieldRadius(this, g)) || !this.space.transport(b, g.exit.add(ArcaneWorld.turn(b.center().subtract(g.p), g.rotation())), g.rotation())) continue;
                    this.space.mark(g.c, b.id, 5);
                    this.transit.put(b.id, this.now + 20);
                    this.fx(25, g.exit, g.out, 0);
                    break;
                }
            }
            if (f == null || this.transit.containsKey(b.id)) continue;
            double actual = this.space.pull(b, step);
            if (actual > 0.0) {
                this.space.mark(f.c, b.id, 2);
            }
            if (!b.eligible || !this.space.engaged(b) || !(f.c.pulls.merge(b.id, actual, Double::sum) >= this.d("contribution.pull"))) continue;
            f.c.contribute();
        }
    }

    void contact(Shot s, Body b, Vec3 hit) {
        int prior = s.hits.getOrDefault(b.id, 0);
        if (prior > 0 && (s.orbit == null || prior >= this.i("s1.orbitHits"))) {
            return;
        }
        double amount = s.power;
        if (s.kind == 1) {
            amount *= prior == 0 ? Math.max(this.d("s1.pierceMin"), Math.pow(this.d("s1.pierceDecay"), s.pierced++)) : this.d("s1.orbitRehit");
        }
        s.hits.put(b.id, prior + 1);
        this.damage.merge(this.hit(s.c, b, s.step), amount, Double::sum);
        hit = new Vec3(Math.clamp(hit.x, b.box.minX, b.box.maxX), Math.clamp(hit.y, b.box.minY, b.box.maxY), Math.clamp(hit.z, b.box.minZ, b.box.maxZ));
        Vec3 body = b.center().subtract(hit);
        Vec3 point = hit.add(body.normalize().scale(Math.min(this.d("hit.bodyDepth"), body.length())));
        s.trigger(Trigger.HIT, point, point, 1, b.id);
        if (s.kind == 3) {
            s.gone = true;
        }
    }

    void orbit(Shot s) {
        Field f = s.orbit;
        int t = this.now - s.orbitStart;
        int period = this.i("s2.orbitPeriod");
        if (!f.active() || t >= this.i("s1.orbitHits") * period) {
            s.gone = true;
            return;
        }
        double rad = this.d("s2.orbitReach");
        s.dir = ArcaneWorld.turn(new Vec3(1.0, 0.0, 0.0), Math.PI * 2 * (double)t / (double)period);
        s.p = f.p.add(s.dir.scale(rad * 0.62));
        if (t % period == 0) {
            for (Body b : this.space.enemies(ArcaneWorld.around(f.p, rad))) {
                if (!(b.center().distanceTo(f.p) <= rad) || !(this.space.wall(f.p, b.center()) > f.p.distanceTo(b.center()))) continue;
                this.contact(s, b, b.center());
            }
        }
    }

    void advance(Shot s) {
        if (s.gone || !this.space.loaded(s.p)) {
            s.gone = true;
            return;
        }
        s.locked = false;
        if (s.stopped < this.i("s6.maxObjectFrozenTicks")) {
            for (Field f : this.fields) {
                if (!f.holds(s.p) || !f.affects(s.c)) continue;
                s.locked = true;
                ++s.stopped;
                if (s.orbit != null) {
                    ++s.orbitStart;
                }
                s.delay = 0;
                return;
            }
        }
        if (s.delay > 0) {
            --s.delay;
            return;
        }
        if (s.brand != null) {
            for (Body marked : this.space.enemies(ArcaneWorld.around(s.goal, 5.0))) {
                if (!marked.id.equals(s.brand)) continue;
                Vec3 v = marked.center().subtract(s.p);
                if (!(v.length() <= s.range) || !this.space.loaded(marked.center()) || !(this.space.wall(s.p, marked.center()) > v.length())) break;
                s.dir = ArcaneWorld.unit(v, s.dir);
                break;
            }
            s.brand = null;
        }
        if (s.orbit != null) {
            this.orbit(s);
            return;
        }
        Field pull = null;
        double dist = Double.POSITIVE_INFINITY;
        for (Field f : this.fields) {
            if (f.kind != 2 || !f.active() || f == s.escape || !f.affects(s.c) || !(s.p.distanceTo(f.p) < Math.min(dist, Fusion.fieldRadius(this, f)))) continue;
            dist = s.p.distanceTo(f.p);
            pull = f;
        }
        if (pull != null) {
            if (s.kind == 3) {
                s.dir = ArcaneWorld.unit(s.dir.add(pull.p.subtract(s.p).normalize().scale(this.d("s2.projTurn"))), s.dir);
            } else if (dist <= this.d("s2.captureRadius") && this.space.open(pull.p, this.d("s2.minRoom"))) {
                int occupied = 0;
                for (Shot q : this.shots) {
                    if (q.orbit != pull || q.gone) continue;
                    ++occupied;
                }
                if (occupied < this.i("s2.captureMax")) {
                    s.orbit = pull;
                    s.orbitStart = this.now;
                    this.orbit(s);
                    return;
                }
            }
        }
        double step = Math.min(s.range, this.d(s.kind == 1 ? "s1.speed" : "s3.speed"));
        while (step > 1.0E-6 && !s.gone) {
            Vec3 end = s.p.add(s.dir.scale(step));
            if (!this.space.loaded(end)) {
                s.gone = true;
                break;
            }
            Crossing g = this.now >= s.passAt && s.passes < this.i("s5.maxPass") ? this.gate(s.p, end, false, s.c.book, s.c.owner) : null;
            double wall = this.space.wall(s.p, end);
            double toGate = g == null ? Double.POSITIVE_INFINITY : g.dist;
            double len = Math.min(step, Math.min(wall, toGate));
            Vec3 to = s.p.add(s.dir.scale(len));
            boolean slash = s.kind == 1;
            Vec3 side = ArcaneWorld.side(s.dir);
            Vec3 width = slash ? new Vec3(Math.abs(side.x) * this.d("s1.halfWidth") + 0.08, this.d("s1.halfHeight"), Math.abs(side.z) * this.d("s1.halfWidth") + 0.08) : new Vec3(1.0, 1.0, 1.0).scale(this.d("s3.radius"));
            record Candidate(Body b, double dist) {
            }
            ArrayList<Candidate> contacts = new ArrayList<Candidate>();
            for (Body b : this.space.enemies(new AABB(s.p, to).inflate(width.x, width.y, width.z))) {
                Vec3 visible;
                Vec3 v;
                double t;
                if (s.hits.containsKey(b.id) || !((t = ArcaneWorld.clip(b.box.inflate(width.x, width.y, width.z), s.p, to)) <= step) || !(t < wall) || !(t < toGate) || this.space.wall(v = s.p.add(s.dir.scale(t)), visible = b.box.getCenter()) <= v.distanceTo(visible)) continue;
                contacts.add(new Candidate(b, t));
            }
            contacts.sort(Comparator.comparingDouble(Candidate::dist));
            for (Candidate h : contacts) {
                this.contact(s, h.b, s.p.add(s.dir.scale(h.dist)));
                if (!s.gone) continue;
                break;
            }
            s.range -= len;
            step -= len;
            s.p = to;
            if (s.gone || wall <= len || s.range <= 1.0E-6) {
                s.gone = true;
                break;
            }
            if (g == null || !(toGate <= len)) break;
            s.p = g.map(to);
            s.dir = ArcaneWorld.turn(s.dir, g.rotation());
            ++s.passes;
            s.passAt = this.now + this.i("s5.passCooldownTicks");
            if (this.space.loaded(s.p) && !(this.space.wall(s.p, s.p.add(s.dir.scale(0.12))) <= 0.12)) continue;
            s.gone = true;
        }
    }

    void cancel(UUID actor, boolean death) {
        this.echoes.removeIf(e -> e.parent.owner.equals(actor));
        this.evasions.removeIf(e -> e.actor.equals(actor));
        for (Cast c2 : this.casts) {
            if (!c2.owner.equals(actor)) continue;
            c2.dead = true;
            c2.fusion.clear();
            c2.queue.clear();
        }
        for (Field f2 : this.fields) {
            if (!f2.c.owner.equals(actor)) continue;
            f2.c.dead = true;
            f2.end = Math.min(f2.end, this.now + (death ? 20 : 0));
        }
        this.bodies.removeIf(c -> c.owner.equals(actor));
        if (!death) {
            this.shots.removeIf(s -> s.c.owner.equals(actor));
            this.casts.removeIf(c -> c.owner.equals(actor));
            this.fields.removeIf(f -> f.c.owner.equals(actor));
            for (Freeze z : List.copyOf(this.frozen.values())) {
                if (!z.f.c.owner.equals(actor)) continue;
                this.free(z.body.id);
            }
            this.users.remove(actor);
            this.previous.remove(actor);
            this.transit.remove(actor);
        }
    }

    void tick() {
        this.transit.values().removeIf(t -> t <= this.now);
        this.immune.values().removeIf(t -> t <= this.now);
        for (Field f2 : this.fields) {
            if (!this.space.loaded(f2.p) || !this.space.loaded(f2.exit)) {
                f2.end = this.now;
            }
            if (f2.kind == 5 && f2.start == this.now && !f2.c.dead) {
                f2.out = this.space.aim((UUID)f2.c.owner).look;
            }
            if (f2.kind != 6 || f2.released || this.now != f2.releaseAt()) continue;
            this.space.effect(new Flash(26, f2.p, UP, f2.c, f2.step, 0));
        }
        this.fields.removeIf(f -> f.end <= this.now);
        this.echoes.removeIf(Repeat::tick);
        for (Cast c2 : this.casts) {
            if (this.now - c2.born >= this.i("limit.lifeTicks")) {
                c2.queue.clear();
                c2.fusion.clear();
                this.shots.removeIf(s -> s.c == c2);
                System.err.println("Aetherfall | expired " + c2.plan.code);
            }
            for (Event e2 : List.copyOf(c2.queue)) {
                if (e2.at > this.now) continue;
                c2.queue.remove(e2);
                this.fire(c2, e2);
            }
        }
        this.evasions.removeIf(e -> {
            if (e.expires < this.now || e.cast.dead || e.cast.book.evade > 0) {
                return true;
            }
            if (!this.space.threatened(e.actor, e.from, e.to)) {
                return false;
            }
            e.cast.book.evade = this.i("contribution.gapTicks");
            e.cast.contribute();
            return true;
        });
        for (Cast c2 : this.casts) {
            if (!c2.fusion.waiting()) continue;
            c2.fusion.tick();
        }
        this.control();
        for (Shot s2 : this.shots) {
            this.advance(s2);
        }
        for (Cast c2 : this.bodies) {
            c2.ride();
            c2.follow();
        }
        this.shots.removeIf(s -> s.gone);
        Set<Hit> earned = Set.copyOf(this.damage.keySet());
        this.cuts.forEach((hit, amount) -> this.damage.merge((Hit)hit, (Double)amount, Double::sum));
        this.cuts.clear();
        for (Map.Entry<Hit, Double> h : this.damage.entrySet()) {
            Hit hit2 = h.getKey();
            this.striking = hit2.cast;
            if (!this.space.damage(hit2.cast, hit2.target, h.getValue(), this.ingredients.getOrDefault(hit2, 0)) || !hit2.eligible || !earned.contains(hit2)) continue;
            hit2.cast.contribute();
        }
        this.damage.clear();
        this.ingredients.clear();
        this.striking = null;
        for (Cast c3 : this.casts) {
            if (!c3.queue.isEmpty() || c3.fusion.waiting() || !this.shots.stream().noneMatch(s -> s.c == c3)) continue;
            c3.finish();
        }
        this.casts.removeIf(c -> c.finished);
        ++this.now;
        this.bodies.removeIf(c -> c.rest() <= 0);
    }

    record Hit(Cast cast, UUID target, boolean eligible) {
    }

    record Body(UUID id, AABB box, double resistance, boolean eligible) {
        Vec3 center() {
            return this.box.getCenter();
        }
    }

    final class Cast {
        final UUID owner;
        final Grimoire.Book book;
        final Grimoire.Plan plan;
        final int cycle;
        final int born;
        final int id;
        int ticket;
        int reached;
        int spawned;
        int activations;
        boolean useful;
        boolean finished;
        boolean dead;
        boolean credited;
        final int[] counts;
        final Event[] child;
        final List<Event> queue;
        final Map<UUID, Double> pulls;
        final int[] line;
        final Fusion fusion;
        Vec3 heart;
        Vec3 way;
        Vec3 stood;
        double far;
        double view;
        Shot carrier;
        boolean held;
        boolean borne;
        int lit;
        final double boost;
        final boolean echo;
        final boolean overloaded;
        final Impact.Spell spell;
        final BigInteger repeats;
        Repeat repeat;
        final /* synthetic */ ArcaneWorld this$0;

        Cast(ArcaneWorld this$0, UUID owner, Grimoire.Book b, Grimoire.Plan p) {
            this(this$0, owner, b, p, null);
        }

        Cast(ArcaneWorld this$0, UUID owner, Grimoire.Book b, Grimoire.Plan p, Cast parent) {
            ArcaneWorld arcaneWorld = this$0;
            Objects.requireNonNull(arcaneWorld);
            this.this$0 = arcaneWorld;
            this.born = this.this$0.now;
            this.id = this.this$0.next();
            this.counts = new int[4];
            this.child = new Event[4];
            this.queue = new ArrayList<Event>();
            this.pulls = new HashMap<UUID, Double>();
            this.line = new int[4];
            this.fusion = new Fusion(this.this$0, this);
            this.owner = owner;
            this.book = b;
            this.plan = p;
            this.cycle = b.cycle;
            this.echo = parent != null;
            double d = this.boost = this.echo ? parent.boost : b.boost();
            this.overloaded = this.echo ? parent.overloaded : b.surge > 0;
            this.spell = this.echo ? new Impact.Spell(parent.spell.scale, this.overloaded) : new Impact.Spell(this.boost * b.power * (1.0 - this$0.d("resist.magic")), this.overloaded);
            this.repeats = this.echo ? BigInteger.ZERO : b.growth.echoes();
            for (int j = 0; j < p.n; ++j) {
                this.line[j] = (j > 0 ? 6 * this.line[j - 1] : 0) + p.skill[j];
            }
        }

        Flash mark(Vec3 p) {
            int own = this.plan.n < 3 ? 0 : this.visual();
            return new Flash(20, p, UP, 0, own == 0 ? 0 : this.line[Math.max(0, this.reached - 1)], 0, own | (this.overloaded ? 2048 : 0));
        }

        int visual() {
            return this.whole() | (this.overloaded ? 2048 : 0);
        }

        int whole() {
            return this.line[this.plan.n - 1];
        }

        void settle(int n, Vec3 at, Vec3 look) {
            if (this.plan.n < 3) {
                return;
            }
            Vec3 eye = this.this$0.space.aim((UUID)this.owner).eye;
            boolean dash = this.plan.skill[n] == 4;
            this.borne |= dash;
            this.stood = null;
            this.view = 20.0;
            if (n == 0) {
                this.held = dash;
                this.heart = dash ? eye.add(look.scale(2.4)) : at;
                this.far = Math.min(200.0, this.heart.distanceTo(eye));
                this.way = this.far < 0.05 ? look : this.heart.subtract(eye).scale(1.0 / this.far);
                this.this$0.bodies.add(this);
            } else if (dash && n == this.plan.n - 1) {
                this.stood = this.held ? eye : this.heart;
                this.held = false;
                this.heart = eye;
            } else if (dash && this.held) {
                this.heart = eye.add(look.scale(2.4));
            } else if (!dash) {
                this.heart = at;
                this.held = false;
                if (n == this.plan.n - 1 && this.plan.skill[n - 1] == 4 && this.plan.skill[n] % 2 == 1 && this.plan.skill[n] < 5) {
                    this.stood = this.heart;
                    this.heart = eye;
                }
            }
            if (n > 0 && this.borne && this.stood == null && !this.held) {
                this.stood = this.heart;
                this.view = 44.0;
            }
            if (n > 0) {
                this.carrier = null;
            }
            this.lit = this.this$0.now;
            this.follow();
        }

        void follow() {
            if (this.stood == null) {
                return;
            }
            Aim a = this.this$0.space.aim(this.owner);
            Vec3 on = ArcaneWorld.unit(a.look.multiply(1.0, 0.0, 1.0), a.look);
            if (!Cast.before(this.heart, a.eye, on, 2.0, this.view)) {
                Vec3 vec3 = this.heart = Cast.before(this.stood, a.eye, on, 4.0, this.view) ? this.stood : a.eye.add(on.scale(Math.max(1.5, Math.min(6.5, this.this$0.space.wall(a.eye, a.eye.add(on.scale(7.0))) - 0.5))));
            }
            if (this.this$0.now >= this.lit + 9) {
                this.stood = null;
            }
        }

        private static boolean before(Vec3 p, Vec3 eye, Vec3 on, double least, double most) {
            double ahead = p.subtract(eye).dot(on);
            double all = p.distanceTo(eye);
            return ahead >= least && ahead > 0.64 * all && all < most;
        }

        void ride() {
            if (this.plan.n < 3 || this.reached > 1) {
                return;
            }
            if (this.carrier != null) {
                this.heart = this.carrier.p;
            }
            if (this.carrier != null && !this.carrier.gone) {
                return;
            }
            this.carrier = null;
            int j = 0;
            int middle = this.plan.cap[0] / 2;
            for (Shot s : this.this$0.shots) {
                if (s.c != this || s.step != 0 || s.gone) continue;
                if (this.carrier == null || j == middle) {
                    this.carrier = s;
                }
                ++j;
            }
        }

        int rest() {
            int left = this.finished ? this.lit + 24 - this.this$0.now : 12;
            for (Field f : this.this$0.fields) {
                if (f.c != this || f.kind == 4) continue;
                left = Math.max(left, f.end - this.this$0.now);
            }
            return this.dead ? 0 : left;
        }

        void contribute() {
            if (this.dead || this.echo) {
                return;
            }
            this.useful = true;
            if (this.finished && !this.credited) {
                this.credited = true;
                int plus = this.book.credit(this.plan.code, this.reached, true, this.cycle);
                if (plus > 0) {
                    this.this$0.space.report(this.owner, this.plan.code + "   \u2726 +" + plus);
                }
            }
        }

        void finish() {
            this.finished = true;
            if (this.dead || this.echo) {
                return;
            }
            double refund = this.book.refund(this.plan, this.reached, this.ticket);
            if (this.useful) {
                this.contribute();
            }
            if (refund > 0.01) {
                this.this$0.space.report(this.owner, String.format(Locale.ROOT, "%s   %d/%d   +%.1f MP", this.plan.code, this.reached, this.plan.n, refund));
            }
        }
    }

    final class Event {
        final int at;
        final int step;
        int weight;
        final Trigger trigger;
        final Vec3 p;
        final Vec3 target;
        final Vec3 dir;
        UUID struck;

        Event(ArcaneWorld this$0, int delay, int step, Trigger type, Vec3 p, Vec3 target, Vec3 dir, int w) {
            Objects.requireNonNull(this$0);
            this.at = this$0.now + delay;
            this.step = step;
            this.trigger = type;
            this.p = p;
            this.target = target;
            this.dir = dir;
            this.weight = w;
        }
    }

    final class Repeat {
        final Cast parent;
        final Fusion seed;
        final List<Event> volley;
        BigInteger left;
        int due;
        final /* synthetic */ ArcaneWorld this$0;

        Repeat(ArcaneWorld this$0, Cast c) {
            ArcaneWorld arcaneWorld = this$0;
            Objects.requireNonNull(arcaneWorld);
            this.this$0 = arcaneWorld;
            this.volley = new ArrayList<Event>();
            this.parent = c;
            this.seed = new Fusion(this$0, c);
            this.seed.inheritFrom(c.fusion);
            this.left = c.repeats;
        }

        boolean tick() {
            Cast p = this.parent;
            if (p.dead || !this.this$0.users.containsKey(p.owner)) {
                return true;
            }
            if (this.this$0.now < this.due || !p.queue.isEmpty() || this.this$0.space.busy(p.owner)) {
                return false;
            }
            if (!p.finished && this.this$0.shots.stream().anyMatch(s -> s.c == p && !s.gone && !s.opened && s.step + 1 < p.plan.n)) {
                return false;
            }
            int n = p.plan.n - 1;
            int skill = p.plan.skill[n];
            if (!(skill != 1 && skill != 3 || this.this$0.shots.size() + Math.min(p.plan.cap[n], this.this$0.i("limit.projectiles")) <= this.this$0.i("limit.dimension") || this.this$0.shots.isEmpty())) {
                return false;
            }
            Cast twin = new Cast(this.this$0, p.owner, p.book, p.plan, p);
            twin.fusion.inheritFrom(this.seed);
            twin.heart = p.heart;
            twin.way = p.way;
            twin.far = p.far;
            twin.held = p.held;
            twin.borne = p.borne;
            for (Event e : this.volley) {
                this.this$0.fire(twin, e);
            }
            if (twin.reached == p.plan.n) {
                if (p.plan.n >= 3) {
                    this.this$0.bodies.add(twin);
                }
                this.this$0.casts.add(twin);
            }
            this.due = this.this$0.now + 6;
            this.left = this.left.subtract(BigInteger.ONE);
            return this.left.signum() <= 0;
        }
    }

    static interface Space {
        public Aim aim(UUID var1);

        public Vec3 sight(UUID var1, double var2);

        default public Vec3 spellSight(UUID id, double distance, int skill) {
            return this.sight(id, distance);
        }

        public boolean loaded(Vec3 var1);

        public double wall(Vec3 var1, Vec3 var2);

        public boolean safe(UUID var1, Vec3 var2);

        default public boolean engaged(Body body) {
            return body.eligible;
        }

        default public Vec3 gatePoint(UUID id, Vec3 eye) {
            return this.safe(id, eye) ? eye : null;
        }

        public boolean open(Vec3 var1, double var2);

        public boolean move(UUID var1, Vec3 var2, double var3);

        public boolean damage(UUID var1, UUID var2, double var3);

        default public boolean damage(Cast c, UUID victim, double amount, int skills) {
            return this.damage(c.owner, victim, amount * c.boost);
        }

        default public void mark(Cast c, UUID victim, int skill) {
        }

        default public boolean busy(UUID owner) {
            return false;
        }

        public Collection<Body> enemies(AABB var1);

        public double pull(Body var1, Vec3 var2);

        public boolean pushed(Body var1);

        public boolean transport(Body var1, Vec3 var2, double var3);

        public boolean engaged(UUID var1);

        default public boolean threatened(UUID player, Vec3 a, Vec3 b) {
            return false;
        }

        default public void report(UUID id, String text) {
        }

        default public void effect(Flash f) {
        }
    }

    record Flash(int kind, Vec3 p, Vec3 dir, int stage, int line, int how, int whole) {
        Flash(int kind, Vec3 p, Vec3 dir, int stage) {
            this(kind, p, dir, stage, 0, 0, 0);
        }

        Flash(int kind, Vec3 p, Vec3 dir, Cast c, int n, int how) {
            this(kind, p, dir, n, c.line[n], how, c.visual());
        }
    }

    static enum Trigger {
        BASE,
        HIT,
        DEPLOY,
        STASIS;

    }

    record Aim(Vec3 eye, Vec3 look, Vec3 movement, boolean bound) {
    }

    final class Field {
        final int id;
        final int born;
        final int kind;
        int step;
        int layers;
        int infusion;
        final Cast c;
        final Vec3 p;
        final Vec3 forward;
        Vec3 exit;
        Vec3 out;
        int start;
        int end;
        boolean released;
        final /* synthetic */ ArcaneWorld this$0;

        int gateFlags() {
            int s = Math.abs(this.infusion);
            return (this.infusion < 0 ? 1 : 0) | (s & 1) << 2 | (s & 6) << 3;
        }

        Field(ArcaneWorld this$0, Cast c, int kind, int n, Vec3 pos, Vec3 endPos, Vec3 dir, int life) {
            ArcaneWorld arcaneWorld = this$0;
            Objects.requireNonNull(arcaneWorld);
            this.this$0 = arcaneWorld;
            this.id = this.this$0.next();
            this.born = this.this$0.now;
            this.layers = 1;
            this.c = c;
            this.kind = kind;
            this.step = n;
            this.p = pos;
            this.forward = dir;
            this.exit = endPos;
            this.out = dir;
            this.start = this$0.now + (kind == 5 ? this$0.i("deploy.delayTicks") : 0);
            this.end = this.start + life;
        }

        double rotation() {
            return ArcaneWorld.angle(this.out) - ArcaneWorld.angle(this.forward);
        }

        boolean affects(Cast other) {
            return this.c.owner.equals(other.owner) || !other.book.ignore;
        }

        boolean active() {
            return this.this$0.now >= this.start && this.this$0.now < this.end;
        }

        boolean holds(Vec3 v) {
            return this.kind == 6 && this.active() && !this.released && this.this$0.now < this.end - this.this$0.i("s6.projectileLeadTicks") && v.distanceToSqr(this.p) <= ArcaneWorld.sq(Fusion.fieldRadius(this.this$0, this));
        }

        int releaseAt() {
            return this.end - this.this$0.i("s6.projectileLeadTicks");
        }
    }

    final class Freeze {
        final Field f;
        final Body body;
        final int since;
        int until;
        final /* synthetic */ ArcaneWorld this$0;

        Freeze(ArcaneWorld this$0, Field f, Body b) {
            ArcaneWorld arcaneWorld = this$0;
            Objects.requireNonNull(arcaneWorld);
            this.this$0 = arcaneWorld;
            this.since = this.this$0.now;
            this.f = f;
            this.body = b;
            this.extend();
        }

        void extend() {
            this.until = Math.min(this.f.end, this.since + Math.max(this.this$0.i("s6.minBossTicks"), (int)Math.round((double)(this.f.end - this.since) * (1.0 - this.body.resistance))));
        }
    }

    final class Shot {
        final int id;
        final int kind;
        final int step;
        final int gen;
        final int born;
        final Cast c;
        Vec3 p;
        Vec3 dir;
        Vec3 goal;
        final Map<UUID, Integer> hits;
        int weight;
        int delay;
        int passes;
        int passAt;
        int stopped;
        int orbitStart;
        int pierced;
        boolean opened;
        boolean locked;
        boolean gone;
        double range;
        double power;
        Field orbit;
        Field escape;
        UUID brand;
        final /* synthetic */ ArcaneWorld this$0;

        Shot(ArcaneWorld this$0, Cast c, int n, Vec3 p, Vec3 target, Vec3 goal, int weight, int delay, double range, double power) {
            ArcaneWorld arcaneWorld = this$0;
            Objects.requireNonNull(arcaneWorld);
            this.this$0 = arcaneWorld;
            this.id = this.this$0.next();
            this.born = this.this$0.now;
            this.hits = new HashMap<UUID, Integer>();
            this.c = c;
            this.step = n;
            this.kind = c.plan.skill[n];
            this.gen = c.plan.ordinal[n];
            this.p = p;
            this.dir = ArcaneWorld.unit(target.subtract(p), this$0.space.aim((UUID)c.owner).look);
            this.goal = goal;
            this.weight = weight;
            this.delay = delay;
            this.range = range;
            this.power = power;
        }

        void trigger(Trigger t, Vec3 pos, Vec3 target, int wait) {
            this.trigger(t, pos, target, wait, null);
        }

        void trigger(Trigger t, Vec3 pos, Vec3 target, int wait, UUID struck) {
            if (this.opened || this.c.dead || this.step + 1 >= this.c.plan.n) {
                return;
            }
            this.opened = true;
            Event child = new Event(this.this$0, wait, this.step + 1, t, pos, target, this.dir, this.weight);
            child.struck = struck;
            this.c.queue.add(child);
        }
    }

    record Crossing(Field field, boolean reverse, double dist) {
        Vec3 from() {
            return this.reverse ? this.field.exit : this.field.p;
        }

        Vec3 to() {
            return this.reverse ? this.field.p : this.field.exit;
        }

        double rotation() {
            return (double)(this.reverse ? -1 : 1) * this.field.rotation();
        }

        Vec3 map(Vec3 p) {
            return this.to().add(ArcaneWorld.turn(p.subtract(this.from()), this.rotation()));
        }
    }

    record Evasion(Cast cast, UUID actor, Vec3 from, Vec3 to, int expires) {
    }
}

