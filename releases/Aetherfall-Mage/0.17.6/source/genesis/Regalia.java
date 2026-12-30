/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import net.minecraft.world.phys.Vec3;

final class Regalia {
    static final int ONYX = 527132;
    static final int BLUE = 1983617;
    static final int BRASS = 9657129;
    static final int PALE = 16768148;

    private Regalia() {
    }

    static Vec3 bez(Vec3 a, Vec3 b, Vec3 c, double u) {
        return a.lerp(b, u).lerp(b.lerp(c, u), u);
    }

    static void vane(Vec3 base, Vec3 control, Vec3 tip, Vec3 lift, double width, double a, int shadow, int enamel, int edge, int n, double time) {
        if (a <= 0.012 || Astral.mesh.remaining() < n * 210) {
            return;
        }
        Vec3 prev = base;
        Vec3 left = base;
        Vec3 right = base;
        double previous = 0.0;
        for (int j = 1; j <= n; ++j) {
            double u = (double)j / (double)n;
            double thick = width * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(u, 0.81))), 0.81);
            Vec3 spine = Regalia.bez(base, control, tip, u);
            Vec3 tangent = Astral.unit(control.subtract(base).lerp(tip.subtract(control), u), Astral.UP);
            Vec3 across = Astral.unit(lift.subtract(tangent.scale(lift.dot(tangent))), Astral.right(spine));
            Vec3 face = Astral.unit(across.cross(tangent), Astral.UP);
            if (face.dot(Astral.eye.subtract(spine)) < 0.0) {
                face = face.scale(-1.0);
            }
            Vec3 l = spine.add(across.scale(thick));
            Vec3 r = spine.subtract(across.scale(thick * 0.62));
            Vec3 mid = spine.add(face.scale(thick * 0.43));
            double sheen = Math.pow(Math.max(0.0, Math.cos(5.3 * u - time)), 7.0);
            int lit = Astral.mix(enamel, edge, 0.11 + 0.55 * sheen);
            Astral.facet(prev, left, l, enamel, shadow, shadow, a, 0.86);
            Astral.facet(prev, l, mid, enamel, shadow, lit, a, 0.94);
            Astral.facet(prev, mid, r, shadow, shadow, enamel, a, 0.83);
            Astral.facet(prev, r, right, shadow, enamel, shadow, a, 0.93);
            Astral.taper(left, l, previous * 0.061, thick * 0.061, edge, a * 0.95, 1.62);
            Astral.taper(prev, mid, previous * 0.039, thick * 0.039, 16768148, a * 0.89, 1.42);
            if (n > 5) {
                Astral.taper(right, r, previous * 0.032, thick * 0.032, edge, a * 0.74, 1.2);
            }
            prev = mid;
            left = l;
            right = r;
            previous = thick;
        }
    }

    static void shear(Vec3 p, Vec3 d, Vec3 x, Vec3 y, double span, double a, double age) {
        if (Astral.distanceLOD(p) || a < 0.01) {
            return;
        }
        double phase = Astral.ease(age / 5.0);
        for (int j = 0; j < 15; ++j) {
            double s = Astral.hash(51 + j * 3) * 1.86 - 0.93;
            double m = 1.0 - s * s;
            int side = (j & 1) == 0 ? 1 : -1;
            double drift = (age * 0.095 + Astral.hash(75 + j)) % 1.0;
            double h = (0.052 + 0.111 * Astral.hash(11 + j)) * span * m;
            Vec3 root = p.add(x.scale(s * span)).add(y.scale((0.23 * m - 0.08) * span)).subtract(d.scale(0.807 * s * s * span));
            Vec3 end = root.add(y.scale(span * ((double)side * (0.054 + 0.35 * drift) * m - 0.06 * m))).subtract(d.scale((0.12 + 0.8 * drift) * span * m)).add(x.scale(span * 0.094 * drift));
            Vec3 axis = x.scale(0.66).add(y.scale((double)side * drift * 0.73)).subtract(d.scale(0.47));
            double b = a * Math.sin(Math.PI * drift) * 0.89;
            Astral.gem(end, axis.scale(h), y.scale(h * 0.29), 791082, j % 4 == 0 ? 16768148 : 6941439, b);
            Astral.taper(end, end.add(axis.scale(h * 2.45)), 0.006 * span, 0.0, 0xCDFCFF, b * 0.67, 1.8);
        }
        for (int k = 0; k < 2; ++k) {
            for (int j = 0; j <= 31; ++j) {
                double q = (double)j / 31.0;
                double u = 2.0 * q - 1.0;
                double m = 1.0 - u * u;
                double z = 0.2 * m - 0.075 + m * (k == 0 ? 0.165 : -0.318) + m * 0.032 * Math.cos(4.0 * u + phase * 2.5);
                Astral.link(p.add(x.scale(span * u)).add(y.scale(span * z)).subtract(d.scale(span * (0.755 * u * u + 0.25 * (double)k))), 0.0058 * span * m, a * m * (0.37 + 0.22 * Math.sin(8.0 * q - phase * Math.PI)));
            }
            Astral.weave(k == 0 ? 16768148 : 6941439, 1.86, 6941439, 0.033 * span, 0.33);
        }
        double q = phase * 1.74 - 0.87;
        Astral.star(p.add(x.scale(span * q)).add(y.scale(span * (0.15 - 0.23 * q * q))).subtract(d.scale(span * 0.8 * q * q)), 0.154 * span * Math.sin(Math.PI * phase), 0xCDFCFF, a);
    }

    static void debris(Vec3 p, Vec3 n, Vec3 x, Vec3 y, double r, double a, double age, double fold) {
        if (Astral.distanceLOD(p) || a < 0.01) {
            return;
        }
        for (int j = 0; j < 13; ++j) {
            double u = (Astral.hash(28 + j) + age * (0.012 + 0.011 * Astral.hash(83 + j))) % 1.0;
            double h = (0.87 - 0.61 * Math.pow(u, 0.63)) * fold * r;
            double w = r * (0.014 + 0.022 * Astral.hash(36 + j)) * Math.sin(Math.PI * u) * fold;
            if (w < 0.005) continue;
            double angle = (double)j * 2.39996 + u * 2.0 + Math.pow(u, 3.0) * 6.0;
            Vec3 radius = Astral.polar(x, y, angle, 1.0);
            Vec3 tangent = Astral.polar(x, y, angle + 1.5707963267948966, 1.0);
            Vec3 c = p.add(radius.scale(h)).add(n.scale((Astral.hash(20 + j) - 0.5) * h * 0.69));
            Vec3 v = Astral.polar(n, tangent, u * 9.0 + (double)j, w * 1.95);
            Vec3 k = Astral.polar(n, tangent, u * 9.0 + (double)j + 1.5707963267948966, w * 0.94);
            Vec3 b = c.add(radius.scale(w * 0.75));
            Vec3 d = c.subtract(radius.scale(w * 0.63));
            Vec3 s = c.add(v);
            Vec3 f = c.subtract(v.scale(0.6));
            Vec3 l = c.add(k);
            Vec3 g = c.subtract(k);
            Astral.facet(b, s, l, 527132, 4666459, 527132, a, 0.78);
            Astral.facet(b, l, f, 791082, 6309492, 791082, a, 0.95);
            Astral.facet(b, f, g, 527132, 791082, 0x644964, a, 0.89);
            Astral.facet(b, g, s, 527132, 5388921, 791082, a, 0.93);
            Astral.facet(d, l, s, 13084415, 791082, 9657129, a, 1.02);
            Astral.facet(d, g, f, 16768148, 4207714, 527132, a, 1.04);
            Astral.taper(l, d, w * 0.049, w * 0.11, 16768148, a, 1.63);
            Astral.taper(d, s, w * 0.097, 0.001, 13084415, a, 1.6);
        }
    }

    static void hilt(Vec3 heel, Vec3 tip, Vec3 x, Vec3 dir, Vec3 n, double l, double alpha, int gen, double age) {
        if (Astral.blades > 62 || Astral.complexity > 135 || Astral.mesh.remaining() < 5500) {
            return;
        }
        Vec3 h = heel.add(n.scale(l * 0.058));
        double s = Astral.ease((age + 0.74) / 3.9);
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 out = x.scale((double)sign);
            Vec3 b = h.add(out.scale(0.083 * l));
            Vec3 k = h.add(out.scale(0.34 * l * s)).subtract(dir.scale(l * 0.14));
            Vec3 e = h.add(out.scale(0.34 * l * s)).add(dir.scale(0.44 * l * s));
            Regalia.vane(b, k, e, dir, 0.051 * l, alpha, 527132, 9657129, 16768148, 5, age * 0.11);
            if (gen == 0 && Astral.blades < 24) {
                Regalia.vane(b, h.add(out.scale(0.33 * l)).add(dir.scale(0.049 * l)), h.add(out.scale(0.15 * l)).add(dir.scale(0.603 * l)), out, 0.042 * l, alpha, 791082, 1983617, 0xFFFFD6, 5, age * 0.14);
            }
            Astral.taper(h.add(out.scale(0.039 * l)), tip.lerp(h, 0.31).add(out.scale(0.026 * l)), l * 0.011, 0.0, 527132, alpha, 1.0);
        }
        Astral.gem(h, dir.scale(0.148 * l), x.scale(0.087 * l), 791082, gen == 0 ? 15970896 : 6941439, alpha);
    }

    static void diadem(Vec3 center, Vec3 x, Vec3 y, double r, double a, double u, int stage) {
        if (a < 0.05 || Astral.distanceLOD(center) || Astral.complexity > 130 || Astral.mesh.remaining() < 27000) {
            return;
        }
        Vec3 normal = Astral.unit(Astral.eye.subtract(center), Astral.Z);
        double z = 1.22 * u;
        Vec3 dome = center.subtract(normal.scale(0.11 * r));
        for (int side = -1; side <= 1; side += 2) {
            for (int j = 0; j < 7; ++j) {
                double t = (double)j / 6.0;
                double start = 1.5707963267948966 + (double)side * (0.044 + t * 1.26);
                double grow = Astral.ease(u * 2.34 - t * 1.41);
                Vec3 dir = Astral.polar(x, y, start, 1.0);
                Vec3 out = Astral.polar(x, y, start + (double)side * Math.PI * 0.5, 1.0);
                Vec3 base = dome.add(dir.scale(r * 0.91));
                Vec3 mid = base.add(dir.scale(r * 0.15)).add(out.scale(0.136 * r * grow));
                Vec3 tip = base.add(dir.scale(r * (0.39 - 0.12 * t) * grow)).add(out.scale(r * (0.13 + t * 0.18) * grow)).subtract(normal.scale(0.17 * r * t));
                Regalia.vane(base, mid, tip, out, 0.072 * r * grow, a * grow, 527132, 8999969, 16768148, 6, z * 3.0 - t * 4.0);
            }
            Astral.arc(dome, x, y, r * 0.883, 1.5707963267948966, (double)side * z, 0.014 * r, 3481618, a * 0.92, 36);
            Astral.arc(dome, x, y, r * 0.869, 1.5707963267948966, (double)side * z, 0.0035 * r, 16768148, a, 36);
        }
    }

    static void wings(Vec3 heart, Vec3 f, Vec3 x, double a, double u, boolean echo, double age) {
        if (Astral.distanceLOD(heart) || a < 0.026 || Astral.mesh.remaining() < 70000) {
            return;
        }
        double scale = echo ? 0.53 : 1.0;
        double beat = echo ? 0.44 + 0.27 * Math.sin(age * 0.078) : Astral.ease(u * 1.68);
        for (int k = -1; k <= 1; k += 2) {
            double v;
            int j;
            Vec3 out = x.scale((double)k);
            Vec3 shoulder = heart.add(out.scale(0.18)).add(0.0, 0.12, 0.0).subtract(f.scale(0.15));
            for (j = 6; j >= 0; --j) {
                v = (double)j / 6.0;
                double curl = Math.sin(Math.PI * v);
                double delay = Astral.ease((u - 0.118 * v) * 1.55);
                double open = echo ? 0.9 + 0.1 * beat : 0.37 + 0.72 * delay;
                Vec3 root = shoulder.add(out.scale(0.23 * v)).add(0.0, -0.26 * v, 0.0);
                double span = (1.64 + 0.44 * curl - 0.21 * v) * scale * open;
                double height = (1.58 - 2.03 * v + 0.07 * Math.sin(2.7 * v + age * 0.09) + beat * 0.19) * scale;
                Vec3 tip = root.add(out.scale(span)).add(0.0, height, 0.0).subtract(f.scale(0.39 + 0.31 * curl + (echo ? 0.43 : (1.0 - beat) * 1.3) + v * 0.68));
                Vec3 control = root.add(out.scale(span * (0.52 + 0.23 * v))).add(0.0, height * 0.17 - 0.28 * scale, 0.0).subtract(f.scale(0.12 + 0.4 * v));
                Regalia.vane(root, control, tip, Astral.UP, scale * (0.192 - 0.075 * v), a * (1.0 - 0.31 * v), 791082, j == 0 ? 7693123 : Astral.mix(2517907, 1323882, v), j == 0 ? 16768148 : 0xCDFCFF, 9, age * 0.25 + v * 4.0);
                for (int i = 0; i <= 13; ++i) {
                    double q = (double)i / 13.0;
                    Vec3 knot = Regalia.bez(root, control, tip, q);
                    Astral.link(knot.add(0.0, 0.054 * scale * Math.sin(Math.PI * q), 0.0), scale * 0.013 * (1.0 - q * 0.72), a * (1.0 - 0.3 * v));
                }
                Astral.weave(j % 4 == 0 ? 15970896 : 6941439, 1.66, 6941439, scale * 0.065, 0.27);
                if (j >= 5) continue;
                Vec3 pin = tip.add(out.scale(0.12 + 0.23 * beat)).add(0.0, (0.17 - 0.23 * v) * scale, 0.0);
                Astral.gem(pin, Astral.unit(tip.subtract(control), Astral.UP).scale(0.13 * scale), Astral.UP.scale(0.038 * scale), 1983617, j % 2 == 0 ? 0xFFFFD6 : 6941439, a * 0.85);
            }
            for (j = 0; j < 5; ++j) {
                v = (double)j * 0.25;
                Vec3 base = shoulder.add(0.0, -0.23 * v, 0.0);
                Vec3 tip = base.add(out.scale((0.79 + 0.32 * Math.sin(Math.PI * v)) * scale)).add(0.0, (0.81 - 0.98 * v) * scale, 0.0).subtract(f.scale(0.33 * v));
                Vec3 mid = base.lerp(tip, 0.58).add(0.0, -0.21 * scale, 0.0);
                Regalia.vane(base, mid, tip, Astral.UP, 0.109 * scale, a, 527132, 1983617, j % 2 == 0 ? 16768148 : 6941439, 6, age * 0.16 + v);
            }
            double angle = 0.58 + 0.83 * beat;
            Vec3 pivot = heart.subtract(f.scale(0.285));
            Astral.arc(pivot, out, Astral.UP, scale * 0.833, 0.43, angle, 0.008 * scale, 15970896, 0.7 * a, 26);
            Astral.arc(pivot, out, Astral.UP, scale * 0.91, 1.1, angle * 0.33, 0.005 * scale, 0xCDFCFF, 0.6 * a, 16);
        }
    }

    static void lintel(Vec3 p, Vec3 f, Vec3 x, double r, double a, double open, int tint, double age) {
        if (Astral.distanceLOD(p) || a < 0.02 || Astral.mesh.remaining() < 58000) {
            return;
        }
        for (int side = -1; side <= 1; side += 2) {
            Vec3 out = x.scale((double)side * r);
            Vec3 top = Astral.UP.scale(r);
            for (int j = 0; j < 4; ++j) {
                double s = (double)j / 3.0;
                Vec3 base = p.add(out.scale(0.84 + 0.18 * s)).subtract(top.scale(0.69 + 0.22 * s));
                Vec3 bend = p.add(out.scale(1.62 + 0.43 * s)).add(top.scale(0.36 + 0.26 * s)).add(f.scale(0.128 * r));
                Vec3 peak = p.add(out.scale(0.05 + 0.47 * s)).add(top.scale((1.65 - 0.43 * s) * open));
                Regalia.vane(base, bend, peak, p.subtract(bend), (0.101 - 0.013 * s) * r, a * 0.97, 527132, j % 2 == 0 ? 4469348 : 9657129, j == 0 ? 16768148 : tint, 14, age * 0.056 + s * 3.1);
                Vec3 root = base.add(out.scale(0.03));
                Vec3 toe = p.add(out.scale(0.26 + 0.19 * s)).subtract(top.scale(1.33 - 0.12 * s));
                Regalia.vane(root, base.subtract(top.scale(0.41)), toe, Astral.UP, r * 0.069, a * 0.91, 527132, 9657129, tint, 7, age * 0.09 + s);
            }
            Vec3 stone = p.add(out.scale(1.36)).add(0.0, 0.09 * r, 0.0);
            Astral.gem(stone, top.scale(0.29), out.scale(0.107), 527132, 15970896, a);
            Astral.gem(stone, top.scale(0.18), out.scale(0.065), 791082, tint, a);
            for (int j = 0; j <= 48; ++j) {
                double u = (double)j / 48.0;
                double h = (1.25 + 0.118 * Math.cos(u * Math.PI * 3.0)) * r;
                Vec3 t = p.add(Astral.polar(x.scale((double)side), Astral.UP, -0.93 + u * 2.37, h)).add(f.scale(r * 0.193 * Math.sin(Math.PI * u * 3.0)));
                Astral.link(t, r * 0.006, a * open);
            }
            Astral.weave(tint, 1.43, tint, 0.022 * r, 0.28);
        }
        Vec3 head = p.add(0.0, 1.43 * r * open, 0.0);
        Astral.gem(head, Astral.UP.scale(0.38 * r), x.scale(0.091 * r), 527132, 15970896, a);
        Astral.gem(head, Astral.UP.scale(0.25 * r), x.scale(0.066 * r), 1983617, tint, a);
        Astral.star(head, r * 0.179, tint, a * 0.85);
    }

    static void escapement(Vec3 p, Vec3 x, Vec3 y, double r, double a, double stop) {
        if (Astral.distanceLOD(p) || a < 0.02 || Astral.mesh.remaining() < 46000) {
            return;
        }
        Vec3 n = Astral.unit(p.subtract(Astral.eye), Astral.Z);
        for (int j = 0; j < 12; ++j) {
            double theta = Math.PI * 2 * (double)j / 12.0 - 0.88 * stop;
            Vec3 radial = Astral.polar(x, y, theta, r);
            Vec3 tangent = Astral.polar(x, y, theta + 1.5707963267948966, r);
            Vec3 root = p.add(radial.scale(0.977));
            for (int side = -1; side <= 1; side += 2) {
                Vec3 edge = root.add(tangent.scale(0.239 * (double)side)).subtract(radial.scale(0.013));
                Vec3 key = root.add(radial.scale(j % 3 == 0 ? 0.214 : 0.108)).add(n.scale(0.052 * r));
                Vec3 control = root.add(tangent.scale(0.072 * (double)side)).add(radial.scale(0.012));
                Regalia.vane(edge, control, key, radial, 0.026 * r, a * 0.87, 527132, 9657129, j % 3 == 0 ? 16768148 : 6941439, 6, stop * 3.0 + theta);
            }
        }
    }
}

