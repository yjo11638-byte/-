/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.ArcaneWorld;
import yj.aetherfall.Grimoire;

final class Fusion {
    static final int LIVE = 29;
    static final int HELD = 30;
    static final String[][] NAMES = new String[][]{new String[0], {"", "\uc2ed\uc790\ub2e8\uce35", "\uc5f4\uadf9\uc758 \uc2ec\uc7a5", "\uac80\ub0a0 \ud68c\ub791", "\uc12c\uad11\uc808\ub2e8", "\uc591\uba74\uc808\uac1c", "\uc815\uc9c0\uc120"}, {"", "\uc0ac\uac74\uc758 \uc9c0\ud3c9", "\uc30d\uc131\ubd95\uad34", "\ub098\uc120\uac80\uc6b0", "\uc911\ub825 \uacac\uc778", "\uc2ec\uc5f0\uc758 \uc218\ubb38", "\uc815\uc9c0\uada4\ub3c4"}, {"", "\uc0bc\uc911\ud30c\ub2e8", "\uac80\uc758 \uc18c\uc6a9\ub3cc\uc774", "\ud669\uae08 \uc131\uc88c", "\uac80\uc775\ub3cc\uc9c4", "\uc655\uad00\uc758 \ubb38", "\ubd09\uc778\uac80\uc9c4"}, {"", "\uc794\uc601\ud611\uaca9", "\ucd94\uaca9\uc131", "\uad50\ucc28\uc0ac\uaca9", "\uc720\uc131\uada4\uc801", "\uc794\uc601\ud68c\ub791", "\uc2dc\uac04\uc758 \ubc1c\uc790\uad6d"}, {"", "\uac70\uc6b8\ucc38", "\uc5ed\ub958\ud558\ub294 \ubb38", "\uc30d\ubb38\uac80\uc9c4", "\ubb38\ud131\ub3cc\ud30c", "\uc811\ud78c \ud68c\ub791", "\uc30d\ubb38\uc2dc\uacc4"}, {"", "\uc9c0\uc5f0\ucc38", "\uc2dc\uacc4\ucd94", "\uc815\uc9c0\uac80\uc6b0", "\uc21c\uac04\uc758 \ud2c8", "\uc2dc\uac04\ucc28 \uad00\ubb38", "\uc601\uac81\uc758 \uc885"}};
    static final String[] HERITAGE = new String[]{"", "\uc808\ub2e8\uba74", "\uc778\ub825", "\ubd84\uc5f4\uac80", "\uc794\uc601", "\uc591\ubb38", "\uc2dc\ucc28"};
    private final ArcaneWorld world;
    private final ArcaneWorld.Cast cast;
    private final Vec3[] focus = new Vec3[4];
    private final Vec3[] takeoff = new Vec3[4];
    private final Vec3[] landing = new Vec3[4];
    private final ArcaneWorld.Field[] source = new ArcaneWorld.Field[4];
    private Vec3 tangent;
    private Vec3 anchor;
    private double reach = 1.0;
    private final List<Strike> pending = new ArrayList<Strike>(3);

    static String title(String code) {
        int n = code.length();
        if (n < 2) {
            return Grimoire.NAME[code.charAt(0) - 48];
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n - 2; ++i) {
            b.append(HERITAGE[code.charAt(i) - 48]).append(" \u00b7 ");
        }
        return b.append(NAMES[code.charAt(n - 2) - 48][code.charAt(n - 1) - 48]).toString();
    }

    Fusion(ArcaneWorld world, ArcaneWorld.Cast c) {
        this.world = world;
        this.cast = c;
    }

    int skill(int n) {
        return n < 0 ? 0 : this.cast.plan.skill[n];
    }

    void inheritFrom(Fusion other) {
        System.arraycopy(other.focus, 0, this.focus, 0, 4);
        System.arraycopy(other.takeoff, 0, this.takeoff, 0, 4);
        System.arraycopy(other.landing, 0, this.landing, 0, 4);
        System.arraycopy(other.source, 0, this.source, 0, 4);
        this.tangent = other.tangent;
        this.anchor = other.anchor;
        this.reach = other.reach;
    }

    boolean has(ArcaneWorld.Field f) {
        for (ArcaneWorld.Field s : this.source) {
            if (s != f) continue;
            return true;
        }
        return false;
    }

    void prepareDash(int n, Vec3 eye) {
        this.takeoff[n] = eye;
        Vec3 q = this.world.space.sight(this.cast.owner, Math.min(16.0, this.world.d("s6.range")));
        if (this.world.space.loaded(q) && this.world.space.wall(eye, q) > eye.distanceTo(q) && !this.world.space.enemies(ArcaneWorld.around(q, 0.55)).isEmpty()) {
            this.focus[n] = q;
        }
    }

    Vec3 deployFromEcho(int n, Vec3 old) {
        if (this.skill(n - 1) != 4) {
            return old;
        }
        Vec3 q = this.focus[n - 1];
        return q != null && this.world.space.loaded(q) && this.world.space.wall(old, q) > old.distanceTo(q) ? q : old;
    }

    void remember(int n, ArcaneWorld.Field f, Vec3 at) {
        this.source[n] = f;
        if (this.skill(n) == 4) {
            this.landing[n] = at;
        }
    }

    static double fieldRadius(ArcaneWorld w, ArcaneWorld.Field f) {
        double base = switch (f.kind) {
            case 2 -> w.d("s2.radius");
            case 5 -> w.d("s5.gateRadius");
            case 6 -> w.d("s6.radius");
            default -> 1.0;
        };
        return base * (1.0 + (double)Math.min(3, f.layers - 1) * (f.kind == 5 ? 0.2 : 0.1));
    }

    private void inherit(int k, Vec3 forward, Vec3 site, int n) {
        Vec3 axis = Fusion.flat(forward);
        if (this.tangent == null) {
            this.tangent = axis;
        }
        Vec3 incoming = this.tangent;
        Vec3 travel = this.anchor == null ? axis : ArcaneWorld.unit(site.subtract(this.anchor).multiply(1.0, 0.0, 1.0), axis);
        this.tangent = switch (k) {
            case 1 -> ArcaneWorld.turn(incoming, 1.5707963267948966);
            case 2 -> ArcaneWorld.turn(incoming, -0.9738937226128359);
            case 3 -> ArcaneWorld.turn(incoming, 1.0471975511965976);
            case 4 -> ArcaneWorld.unit(this.landing[n].subtract(this.takeoff[n]).multiply(1.0, 0.0, 1.0).normalize().add(incoming.scale(0.45)), axis);
            case 5 -> ArcaneWorld.unit(travel.scale(2.0 * travel.dot(incoming)).subtract(incoming), axis);
            default -> ArcaneWorld.turn(incoming, -1.5707963267948966);
        };
        double factor = switch (k) {
            case 1 -> 1.22;
            case 2 -> 0.76;
            case 3 -> 1.08;
            case 4 -> 0.78 + 0.055 * Math.min(9.0, this.takeoff[n].distanceTo(this.landing[n]));
            case 5 -> 1.17;
            default -> 0.92;
        };
        this.reach = 0.48 * this.reach + 0.52 * factor;
        this.anchor = site;
    }

    static Vec3 flat(Vec3 a) {
        return ArcaneWorld.unit(a.multiply(1.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0));
    }

    void link(ArcaneWorld.Event e, Vec3 at, Vec3 axis) {
        ArcaneWorld.Field clock;
        Vec3 center;
        ArcaneWorld.Field gate;
        int n = e.step;
        int a = this.skill(n - 1);
        int b = this.skill(n);
        if (n == 0) {
            this.inherit(b, axis, at, n);
            return;
        }
        Vec3 p = e.p;
        ArcaneWorld.Field field = b == 5 ? this.source[n] : (gate = a == 5 ? this.source[n - 1] : null);
        if (gate != null) {
            gate.infusion = b == 5 ? a : -b;
        }
        Vec3 vec3 = center = b == 4 ? p : at;
        if (b == 5) {
            center = gate.exit;
        }
        if (a == 4 && b != 4 && b != 5) {
            center = this.deployFromEcho(n, at);
        }
        if (a == 5 && b != 5 && b != 4) {
            center = gate.exit;
        }
        ArcaneWorld.Field field2 = b == 6 ? this.source[n] : (clock = a == 6 ? this.source[n - 1] : null);
        if (clock == null && e.trigger == ArcaneWorld.Trigger.STASIS) {
            for (int j = n - 2; j >= 0; --j) {
                if (this.skill(j) != 6 || this.source[j] == null || !this.source[j].holds(e.p)) continue;
                clock = this.source[j];
                break;
            }
        }
        Strike strike = new Strike(this, n, center, clock);
        double r = this.world.d("link.radius") * this.reach * 0.74;
        Vec3 t = this.tangent;
        if (a == 4) {
            strike.path(this.takeoff[n - 1], this.landing[n - 1], 0.36);
            strike.bridge(this.landing[n - 1], center, 0.34);
        }
        if (b == 4) {
            strike.path(this.takeoff[n], this.landing[n], 0.42);
            strike.bridge(p, this.landing[n], 0.36);
        }
        if (gate != null) {
            strike.figure(gate.p, ArcaneWorld.turn(t, Math.PI), r * 0.76, b == 5 ? a : b, true);
            strike.figure(gate.exit, t, r, b == 5 ? a : b, false);
        } else {
            if (a != 4 && b != 4) {
                strike.bridge(p, at, 0.49);
            }
            if (a == 3 && b != 3) {
                for (int i = 0; i < 3; ++i) {
                    Vec3 ray = ArcaneWorld.turn(t, (double)(i * 2) * Math.PI / 3.0);
                    Vec3 tip = center.add(ray.scale(r * 1.16));
                    strike.path(center, tip, 0.34);
                }
            } else if (a == 1) {
                strike.diameter(center, t, r * 1.42, 0.43);
            } else if (a == 2) {
                strike.spiral(center, t, r * 0.97, -1);
            } else if (a == 6) {
                strike.diameter(center, t, r * 0.88, 0.44);
            }
            strike.figure(b == 4 ? at : center, ArcaneWorld.turn(t, a == b ? 1.5707963267948966 : 0.8796459430051422), r, b, false);
        }
        if (n > 1 && this.anchor != null && gate == null && b != 4 && a != 4) {
            strike.bridge(center, this.anchor, 0.38);
        }
        this.inherit(b, axis, b == 4 ? at : center, n);
        if (strike.segments.isEmpty() || this.world.r.v("link.damage", n) <= 0.0) {
            return;
        }
        if (clock != null && clock.active() && !clock.released && this.world.now < clock.releaseAt()) {
            this.pending.add(strike);
            strike.show(30);
        } else {
            strike.resolve();
        }
    }

    boolean heldBy(ArcaneWorld.Field f) {
        for (Strike s : this.pending) {
            if (s.clock != f) continue;
            return true;
        }
        return false;
    }

    boolean waiting() {
        return !this.pending.isEmpty();
    }

    void clear() {
        this.pending.clear();
    }

    void tick() {
        this.pending.removeIf(s -> {
            ArcaneWorld.Field f = s.clock;
            if (this.cast.dead || !this.world.space.loaded(f.p) || !f.active()) {
                return true;
            }
            if (!f.released && this.world.now < f.releaseAt()) {
                return false;
            }
            s.resolve();
            return true;
        });
    }

    private final class Strike {
        final int n;
        final Vec3 origin;
        final ArcaneWorld.Field clock;
        final List<Segment> segments;
        final /* synthetic */ Fusion this$0;

        Strike(Fusion fusion, int stage, Vec3 at, ArcaneWorld.Field clock) {
            Fusion fusion2 = fusion;
            Objects.requireNonNull(fusion2);
            this.this$0 = fusion2;
            this.segments = new ArrayList<Segment>(10);
            this.n = stage;
            this.origin = at;
            this.clock = clock;
        }

        void bridge(Vec3 a, Vec3 b, double width) {
            if (a.distanceToSqr(b) > 0.25) {
                this.path(a, b, width);
            }
        }

        void diameter(Vec3 p, Vec3 v, double len, double width) {
            this.path(p, p.add(v.scale(len)), width);
            this.path(p, p.subtract(v.scale(len)), width);
        }

        void spiral(Vec3 p, Vec3 axis, double r, int sign) {
            for (int arm = -1; arm <= 1; arm += 2) {
                Vec3 to;
                Vec3 q = p;
                for (int i = 1; i <= 3 && this.clear(p, to = p.add(ArcaneWorld.turn(axis, (double)(sign * i) * 0.64).scale(r * (double)arm * (double)i / 3.0))) && this.path(q, to, 0.42); ++i) {
                    q = to;
                }
            }
        }

        void figure(Vec3 p, Vec3 v, double r, int type, boolean reflected) {
            switch (type) {
                case 1: {
                    this.diameter(p, v, r * 1.66, 0.39);
                    break;
                }
                case 2: {
                    this.spiral(p, v, r * 1.18, reflected ? -1 : 1);
                    break;
                }
                case 3: {
                    for (int i = -1; i <= 1; ++i) {
                        this.path(p, p.add(ArcaneWorld.turn(v, (double)i * 0.88).scale(r * 1.45)), 0.37);
                    }
                    break;
                }
                case 4: {
                    for (int i = -1; i <= 1; i += 2) {
                        this.path(p, p.add(ArcaneWorld.turn(v, (double)i * 0.73).scale(r * 1.23)), 0.45);
                    }
                    break;
                }
                case 5: {
                    this.diameter(p, v, r * 1.26, 0.53);
                    this.diameter(p, ArcaneWorld.turn(v, 1.5707963267948966), r * 0.78, 0.38);
                    break;
                }
                case 6: {
                    this.path(p, p.add(v.scale(r * 1.48)), 0.54);
                    this.path(p, p.add(ArcaneWorld.turn(v, 2.1362830044410597).scale(r * 0.88)), 0.57);
                    this.path(p, p.subtract(v.scale(r * 0.65)), 0.47);
                }
            }
        }

        boolean clear(Vec3 a, Vec3 b) {
            return this.this$0.world.space.loaded(a) && this.this$0.world.space.loaded(b) && this.this$0.world.space.wall(a, b) > a.distanceTo(b);
        }

        boolean path(Vec3 a, Vec3 b, double width) {
            Vec3 end;
            if (!this.this$0.world.space.loaded(a)) {
                return false;
            }
            Vec3 d = b.subtract(a);
            double len = d.length();
            double limit = Math.min(62.0, this.this$0.world.space.wall(a, b) - 0.04);
            if (limit < 0.0) {
                return false;
            }
            Vec3 vec3 = end = len > limit ? a.add(d.scale(limit / len)) : b;
            if (!this.this$0.world.space.loaded(end)) {
                return false;
            }
            this.segments.add(new Segment(a, end, this.this$0.world.d("link.radius") * width * 0.71));
            return len <= limit;
        }

        void show(int kind) {
            for (Segment s : this.segments) {
                this.this$0.world.space.effect(new ArcaneWorld.Flash(kind, s.start, s.end.subtract(s.start), this.this$0.cast, this.n, Math.clamp(Math.round(s.width * 8.0), 1, 63)));
            }
        }

        void resolve() {
            if (this.this$0.cast.dead || !this.this$0.world.space.loaded(this.origin)) {
                return;
            }
            if (this.clock != null) {
                List<Segment> old = List.copyOf(this.segments);
                this.segments.clear();
                for (Segment s : old) {
                    this.path(s.start, s.end, s.width / (this.this$0.world.d("link.radius") * 0.71));
                }
            }
            if (this.segments.isEmpty()) {
                return;
            }
            this.show(29);
            HashSet<UUID> seen = new HashSet<UUID>();
            int a = this.this$0.skill(this.n - 1);
            int b = this.this$0.skill(this.n);
            for (Segment s : this.segments) {
                for (ArcaneWorld.Body body : this.this$0.world.space.enemies(new AABB(s.start, s.end).inflate(s.width))) {
                    if (seen.contains(body.id())) continue;
                    Vec3 heart = body.center();
                    Vec3 near = s.nearest(heart);
                    if (body.box().distanceToSqr(near) > s.width * s.width || !this.clear(near, heart)) continue;
                    seen.add(body.id());
                    this.this$0.world.cuts.merge(this.this$0.world.hit(this.this$0.cast, body, this.n), this.this$0.world.r.v("link.damage", this.n), Double::sum);
                    if (this.this$0.world.frozen.containsKey(body.id()) || body.resistance() >= this.this$0.world.d("s2.immovableResist") || a != 2 && b != 2 && a != 5 && b != 5) continue;
                    Vec3 towards = near.subtract(heart).multiply(1.0, 0.0, 1.0);
                    if (a == 2 && b == 2) {
                        towards = ArcaneWorld.turn(towards, -0.9);
                    } else if (a == 5 && b == 2) {
                        towards = ArcaneWorld.turn(towards, 0.85);
                    } else if (b == 5) {
                        towards = ArcaneWorld.turn(towards, -0.5);
                    }
                    double strength = Math.min(towards.length(), this.this$0.world.d("s2.pullSpeed") * (a == 2 || b == 2 ? 2.6 : 1.6));
                    Vec3 dv = towards.normalize().scale(strength * Math.pow(1.0 - body.resistance(), this.this$0.world.d("s2.resistPower")));
                    if (!(dv.lengthSqr() > 1.0E-4) || !this.clear(heart, heart.add(dv))) continue;
                    this.this$0.world.space.pull(body, dv);
                }
            }
        }
    }

    record Segment(Vec3 start, Vec3 end, double width) {
        Vec3 nearest(Vec3 p) {
            Vec3 delta = this.end.subtract(this.start);
            double t = p.subtract(this.start).dot(delta) / Math.max(1.0E-8, delta.lengthSqr());
            return this.start.add(delta.scale(Math.clamp(t, 0.0, 1.0)));
        }
    }
}

