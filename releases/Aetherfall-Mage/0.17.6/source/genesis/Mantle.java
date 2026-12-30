/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import genesis.Relics;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet;

final class Mantle {
    private static final double TAU = Math.PI * 2;
    static final int INK = 1052182;
    static final int BRASS = 9916449;
    static final int SUN = 16758077;
    static final int EDGE = 0xFFEFBF;
    private static final int[] METAL = new int[256];
    static int seals;
    static int bursts;
    private static final String[] NAME;
    private static final double[] SMALL;
    private static final double[][] SEAT;
    private static final int[] STONE;

    Mantle() {
    }

    static int gild(int rgb) {
        int v = (rgb >> 16 & 0xFF) * 77 + (rgb >> 8 & 0xFF) * 141 + (rgb & 0xFF) * 38 >> 8;
        return Astral.mix(METAL[v], rgb, 0.075);
    }

    static void draw(Astral.Trace s, Vec3 p, double elapsed, double off) {
        MageNet.Glyph g = s.g;
        double a = 1.0 - Astral.ease(off / 4.0);
        switch (g.kind()) {
            case 32: {
                Mantle.seal(g, p, elapsed, a);
                break;
            }
            case 33: {
                Mantle.burst(g, p, elapsed);
                break;
            }
            case 34: {
                Mantle.hand(p, g.dir(), elapsed - 1.6 * (double)g.flags());
                break;
            }
            default: {
                Mantle.rest(s, p, elapsed, a);
            }
        }
    }

    private static void rest(Astral.Trace s, Vec3 p, double elapsed, double a) {
        double d = Astral.eye.distanceTo(p);
        if (d < 1.8) {
            return;
        }
        Vec3 way = Astral.unit(s.prevDir.lerp(s.g.dir(), Astral.clamp1(elapsed)).multiply(1.0, 0.0, 1.0), Astral.Z);
        Vec3 z = way.dot(Astral.eye.subtract(p)) < 0.0 ? way.scale(-1.0) : way;
        Vec3 x = Astral.UP.cross(z);
        double age = (double)(Astral.now - s.born) * 2.0E-8;
        double end = Astral.clamp1(((double)(14 - s.g.left()) + elapsed) / 14.0);
        Relics.back(Relics.put("mantle", p.add(0.0, 0.03 * Math.sin((double)Astral.t * 1.3), 0.0), x, Astral.UP, z, 0.8 * (1.0 + 0.012 * Math.sin((double)Astral.t * 1.8)), 16758077, a * Astral.ease((d - 1.8) / 1.2), d > 16.0).open(Astral.ease(age / 11.0)).white(1.0 - Astral.ease(age / 9.0)).apart(end * end));
    }

    private static void hand(Vec3 p, Vec3 way, double t) {
        double v;
        if (t < 0.0 || t >= 14.0) {
            return;
        }
        double far = way.length();
        double f = Astral.ease((t - 1.5) / 6.0);
        double size = 0.6 + 0.018 * far;
        Vec3 mid = p.add(way.scale(0.5)).add(0.0, 0.1 * far + 0.35, 0.0);
        Vec3 end = p.add(way);
        if (t < 4.0) {
            Vec3[] v2 = Mantle.toward(p);
            Relics.put("shards", p, v2[0], v2[1], v2[2], 0.9, 16758077, 1.0, true).apart(0.85 * (1.0 - Astral.ease(t / 3.2))).open(Astral.ease(t / 1.5)).white(0.35).lenient(0.8, 1.0);
        }
        if (t > 0.8 && t < 8.0) {
            int i;
            for (i = 0; i <= 14; ++i) {
                Astral.link(Mantle.path(p, mid, end, f - 0.42 * (1.0 - (double)i / 14.0)), 0.075 * (double)i / 14.0, 0.55 * (double)i / 14.0);
            }
            Astral.weave(16758077, 1.2, 16758077, 0.1, 0.3);
            for (i = 5; i >= 0; --i) {
                double u = f - (double)i * 0.06;
                if (u < 0.0) continue;
                Vec3 q = Mantle.path(p, mid, end, u);
                Vec3 x = Astral.unit(Mantle.path(p, mid, end, u + 0.02).subtract(Mantle.path(p, mid, end, u - 0.02)), Astral.Z);
                Vec3 z = Astral.unit(Astral.eye.subtract(q).subtract(x.scale(Astral.eye.subtract(q).dot(x))), Astral.UP);
                Vec3 y = z.cross(x);
                double roll = t * 0.9 - (double)i * 0.5;
                Relics.put("soul", q, x, y.scale(Math.cos(roll)).add(z.scale(Math.sin(roll))), z.scale(Math.cos(roll)).subtract(y.scale(Math.sin(roll))), size * (1.0 - 0.13 * (double)i) * Astral.ease((t - 0.8) / 1.2), 16758077, 1.0 - (double)i * 0.15, i > 0).white((double)i * 0.1).lenient(0.85, 1.0);
            }
        }
        if ((v = t - 7.0) > 0.0) {
            Vec3[] w = Mantle.toward(end);
            if (v < 2.5) {
                Astral.star(Mantle.front(end, 0.6), 0.9 * (1.0 - v / 2.5), 0xFFEFBF, 1.0 - v / 2.5);
            }
            Relics.put("shards", Mantle.front(end, 0.6), w[0], w[1], w[2], 0.95, 16758077, 1.0, true).open(1.0).apart(0.12 + 0.9 * Math.pow(Astral.clamp1(v / 7.0), 0.6)).white(1.0 - v / 3.0).lenient(0.6, 1.0);
        }
    }

    private static Vec3 path(Vec3 a, Vec3 b, Vec3 c, double u) {
        u = Astral.clamp1(u);
        return a.scale((1.0 - u) * (1.0 - u)).add(b.scale(2.0 * u * (1.0 - u))).add(c.scale(u * u));
    }

    private static int hue(int k) {
        return STONE[k];
    }

    private static double reach(Vec3 girth) {
        return Math.min(2.6, Math.max(0.72, 0.36 * girth.y + 0.28 * girth.x + 0.12));
    }

    private static Vec3 front(Vec3 p, double wide) {
        Vec3 to = Astral.eye.subtract(p);
        double d = Math.max(0.01, to.length());
        return p.add(to.scale(Math.min(0.45 * d, 0.62 * wide + 0.22) / d));
    }

    private static Vec3[] toward(Vec3 p) {
        Vec3 z = Astral.unit(Astral.eye.subtract(p), Astral.Z);
        Vec3 x = Astral.unit(Astral.UP.cross(z), Astral.X);
        return new Vec3[]{x, z.cross(x), z};
    }

    private static Vec3[] turned(Vec3[] v, double yaw, double roll) {
        Vec3 x = v[0].scale(Math.cos(yaw)).subtract(v[2].scale(Math.sin(yaw)));
        Vec3 z = v[0].scale(Math.sin(yaw)).add(v[2].scale(Math.cos(yaw)));
        return new Vec3[]{x.scale(Math.cos(roll)).add(v[1].scale(Math.sin(roll))), v[1].scale(Math.cos(roll)).subtract(x.scale(Math.sin(roll))), z};
    }

    private static void seal(MageNet.Glyph g, Vec3 p, double elapsed, double a) {
        boolean light;
        int mask = g.line();
        int first = g.flags() & 7;
        double d = p.distanceTo(Astral.eye);
        if (Integer.bitCount(mask) == 0 || first == 0 || d > 52.0 || ++seals > 24) {
            return;
        }
        double r = Mantle.reach(g.dir());
        double age = (double)g.age() + Math.min(elapsed, 5.0);
        double m = (0.24 + 0.06 * r) * Math.min(2.2, Math.max(1.0, d / 11.0));
        double at = 1.5707963267948966 + 0.05 * Math.sin((double)Astral.t * 1.7 + (double)g.id());
        Vec3 q = Mantle.front(p, g.dir().x);
        Vec3[] v = Mantle.toward(q);
        a *= Astral.ease((d - 1.6) / 2.0);
        boolean two = Integer.bitCount(mask) == 2;
        boolean bl = light = d > 8.0 || seals > 4;
        if (two) {
            double u;
            int other = Integer.numberOfTrailingZeros(mask & ~(1 << first - 1)) + 1;
            int n = Math.max(4, (int)Math.round(r * (Math.PI * 2) / 3.0 / (m * 0.8)));
            double in = Astral.ease(age / 3.5);
            double pitch = r * (Math.PI * 2) / 3.0 / (double)n;
            for (int i = 1; i < n && !((u = (double)i / (double)n) > in * 1.05); ++i) {
                Vec3 out = Astral.polar(v[0], v[1], at + u * (Math.PI * 2) / 3.0, 1.0);
                Vec3 x = out.cross(v[2]);
                Vec3 y = i % 2 == 0 ? out : v[2];
                Relics.put("link", q.add(out.scale(r)).subtract(v[2].scale(m * 0.1)), x, y, x.cross(y), pitch / 1.18, Astral.mix(Mantle.hue(first), Mantle.hue(other), u), a, light).white(1.0 - Astral.ease(age / 6.0 - u * 0.4)).lenient(0.86, 1.1);
            }
            Mantle.medal(other, q.add(Astral.polar(v[0], v[1], at + 2.0943951023931953, r)), v, m, a, age, 0.0, light, g.id());
        }
        Mantle.medal(first, q.add(Astral.polar(v[0], v[1], at, r)), v, m, a, two ? 20.0 : age, 0.0, light, g.id() + 3);
    }

    private static void medal(int k, Vec3 p, Vec3[] v, double m, double a, double age, double spin, boolean light, int id) {
        double in = Astral.clamp1(age / 3.2);
        double size = m * (1.0 + 1.7 * (1.0 - in) * (1.0 - in));
        double white = 1.0 - Astral.ease(age / 6.0);
        Vec3[] w = Mantle.turned(v, 0.4 * Math.sin((double)Astral.t * 1.5 + (double)id * 0.7) + (1.0 - in) * 2.6 + spin, 0.0);
        Relics.put("coin", p, w[0], w[1], w[2], size, Mantle.hue(k), a * in, light).white(white).lenient(0.86, 1.1);
        Relics.put(NAME[k], p.add(w[2].scale(0.06 * size)), w[0], w[1], w[2], size * SMALL[k], Mantle.hue(k), a * in, light).white(white).lenient(0.86, 1.1);
    }

    private static void burst(MageNet.Glyph g, Vec3 p, double t) {
        double d = p.distanceTo(Astral.eye);
        double r = Mantle.reach(g.dir());
        double size = 0.8 * r + 0.75;
        if (t >= 23.0 || d > 80.0) {
            return;
        }
        boolean full = ++bursts <= 5;
        int mask = g.line();
        int first = g.flags() & 7;
        int last = g.flags() >> 3;
        int middle = Integer.numberOfTrailingZeros(mask & ~(1 << first - 1) & ~(1 << last - 1)) + 1;
        int[] own = new int[]{first, middle, last};
        double near = Astral.ease((d - 1.4) / 2.6);
        double low = g.dir().y * 0.5;
        Vec3 q = Mantle.front(p, g.dir().x).add(0.0, Math.max(0.0, 1.25 * size - low) * 0.5 * Astral.ease(t / 4.0), 0.0);
        Vec3[] v = Mantle.toward(q);
        if (t < 3.4) {
            double u = Math.pow(t / 3.4, 2.2);
            for (int j = 0; j < 3; ++j) {
                Mantle.medal(own[j], q.add(Astral.polar(v[0], v[1], 1.5707963267948966 + (double)j * (Math.PI * 2) / 3.0 + u * 2.2, r * (1.0 - u))), v, (0.24 + 0.06 * r) * (1.0 - 0.55 * u), near, 20.0, u * 7.0, !full, j);
            }
            Relics.put("shards", q, v[0], v[1], v[2], size, 0xFFEFBF, near, true).open(Astral.ease(t / 1.6)).apart(0.75 * (1.0 - u)).white(0.3 + 0.7 * u).lenient(0.5, 1.6 * size);
            return;
        }
        double b = t - 3.4;
        double x = Astral.clamp1(b / 3.4) - 1.0;
        double grow = 1.0 + 2.4 * x * x * x + 1.4 * x * x;
        double white = 0.75 * (1.0 - Astral.ease(b / 3.8));
        double apart = Math.pow(Astral.clamp1((b - 10.0) / 9.0), 1.5);
        Relics.put("shards", q, v[0], v[1], v[2], size * 1.25, Mantle.hue(last), near, true).apart(0.1 + 0.88 * Math.pow(Astral.clamp1(b / 11.0), 0.55)).white(white).lenient(0.5, 1.6 * size);
        if (!full) {
            return;
        }
        double yaw = -1.05 * (1.0 - Astral.ease(b / 4.5)) + 0.03 * b;
        boolean swords = (mask & 4) != 0;
        for (int k : own) {
            double[] seat = SEAT[k];
            Vec3[] w = Mantle.turned(v, yaw, seat[2] * (1.0 - Astral.ease(b / 5.5)) + seat[3] * b + (k == 1 ? 0.95 : (k == 7 && swords ? 0.39269908169872414 : 0.0)));
            double s = size * seat[0] * Math.max(0.02, grow);
            Vec3 at = q.add(w[2].scale(seat[1] * size));
            if (k == 1) {
                for (int e : new int[]{-1, 1}) {
                    Relics.put(NAME[k], at.subtract(w[0].scale(1.062 * s * (double)e)).add(w[1].scale(1.635 * s * (double)e)), w[0].scale((double)e), w[1].scale((double)e), w[2], s, Mantle.hue(k), near, d > 26.0).open(Astral.ease(b / 2.2)).white(white).apart(apart).lenient(0.5, 1.6 * size);
                }
                continue;
            }
            Relics.put(NAME[k], at, w[0], w[1], w[2], s, Mantle.hue(k), near, d > 26.0).open(Astral.ease(b / 2.2)).white(white).apart(apart).lenient(0.5, 1.6 * size);
        }
    }

    static {
        for (int v = 0; v < METAL.length; ++v) {
            Mantle.METAL[v] = v < 80 ? Astral.mix(1052182, 4727577, (double)v / 80.0) : (v < 163 ? Astral.mix(4727577, 16758077, (double)(v - 80) / 83.0) : Astral.mix(16758077, 0xFFEFBF, (double)(v - 163) / 92.0));
        }
        NAME = new String[]{"", "rift", "hole", "arms", "wings", "gate", "dial", "dawn"};
        SMALL = new double[]{0.0, 0.5, 0.55, 0.42, 0.44, 0.5, 0.62, 0.38};
        SEAT = new double[][]{new double[0], {0.9, 0.1, -2.6, -0.085}, {0.92, 0.02, 1.2, 0.03}, {1.05, -0.16, 1.4, 0.028}, {1.6, -0.24, 0.0, 0.0}, {1.06, 0.0, -1.1, -0.016}, {1.0, 0.03, 1.0, 0.0}, {1.02, -0.36, 0.8, 0.01}};
        STONE = new int[]{0xFFFFFF, 6539519, 0x8F55FF, 16754222, 2855935, 16736964, 3532472, 16769958};
    }
}

