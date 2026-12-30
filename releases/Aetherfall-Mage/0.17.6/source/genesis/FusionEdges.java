/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import genesis.Figure;
import genesis.Lineage;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet;

final class FusionEdges {
    private FusionEdges() {
    }

    static void draw(MageNet.Glyph g, int[] chain, double age) {
        if (chain.length < 2 || Astral.mesh.remaining() < 3900) {
            return;
        }
        boolean ice = g.kind() == 30;
        int parent = chain[chain.length - 2];
        int child = chain[chain.length - 1];
        Vec3 from = g.p();
        Vec3 delta = g.dir();
        double length = delta.length();
        double u = age / (ice ? 16.0 : 12.5);
        if (u >= 1.0 || length < 0.08) {
            return;
        }
        Vec3 along = delta.scale(1.0 / length);
        Vec3 side = Astral.unit(along.cross(Astral.UP), Astral.X);
        Vec3 nearest = from.add(along.scale(Math.clamp(Astral.eye.subtract(from).dot(along), 0.0, length)));
        double distance = Astral.eye.distanceTo(nearest);
        if (distance > 65.0) {
            return;
        }
        double d0 = from.distanceTo(Astral.eye);
        double d1 = from.add(delta).distanceTo(Astral.eye);
        if (distance < 1.2) {
            double gap = Math.sqrt(1.44 - distance * distance);
            double on = along.dot(nearest.subtract(from));
            if (d0 < d1) {
                double trim = Math.min(length, on + gap);
                from = from.add(along.scale(trim));
                length -= trim;
            } else {
                length = Math.max(0.0, on - gap);
            }
        }
        if (length < 0.12) {
            return;
        }
        boolean cheap = distance > 32.0 || Astral.complexity > 140;
        boolean gravity = parent == 2 || child == 2;
        int a = Lineage.HUE[parent];
        int b = Lineage.HUE[child];
        int metal = Lineage.RIM[child];
        boolean one = Figure.one(g.whole());
        if (one) {
            Figure.Tone q = Figure.tone(g.whole());
            a = q.hue[3];
            b = q.hue[12];
            metal = q.rim[12];
        }
        int enamel = ice ? 4224666 : Astral.mix(a, b, 0.57);
        int rim = ice ? 12909055 : metal;
        double f = Astral.ease(Math.min(1.0, u * (double)(ice ? 5 : 7)));
        double pulse = ice ? 0.32 : 0.72;
        double strength = pulse * (1.0 - Astral.ease((u - (ice ? 0.66 : 0.2)) / (ice ? 0.34 : 0.8))) * (0.8 + 0.08 * (double)g.stage());
        strength *= Astral.ease((distance - 0.95) / 2.55) * (cheap ? 0.65 : 1.0);
        double half = Math.min((double)g.flags() / 8.0, 3.0);
        double radius = half * (ice ? 0.68 : 0.91);
        double extent = length * (ice ? 0.4 + 0.6 * f : 0.5 + 0.5 * f);
        Vec3 tip = from.add(along.scale(extent));
        Vec3 offset = side.scale(0.045 + 0.024 * (double)g.stage());
        if (strength < 0.006) {
            return;
        }
        Vec3 mid = from.lerp(tip, 0.58);
        Vec3 top = mid.add(Astral.UP.scale(ice ? 0.12 : 0.18 * (1.0 - u)));
        Astral.tri(from, tip, top.add(offset), enamel, 0.54 * strength, 1.4);
        Astral.tri(from, top.subtract(offset), tip, one ? Figure.tone((int)g.whole()).body[6] : Lineage.BODY[parent], 0.62 * strength, 1.25);
        Astral.taper(from, tip, 0.011, 0.033, rim, strength, 2.05);
        if (cheap) {
            return;
        }
        double drift = ice ? Math.min(0.42, u) : u;
        double apex = gravity ? 1.0 - Astral.ease(drift) : Astral.ease(drift * 1.6);
        Vec3 shuttle = from.lerp(tip, 0.06 + apex * 0.87);
        Astral.kite(shuttle, along.scale(Math.min(0.28, length * 0.19)), side.scale(0.088), a, rim, strength * 0.88);
        for (int sign : new int[]{-1, 1}) {
            for (int i = 0; i <= 8; ++i) {
                double t = (double)i * 0.125;
                double envelope = Math.sin(t * Math.PI);
                double w = radius * envelope * (0.11 + 0.46 * f) * (0.6 + 0.4 * Math.cos(Math.PI * 2 * (t - apex)));
                if (child == 1) {
                    w *= 1.6;
                }
                Vec3 q = from.lerp(tip, t).add(side.scale((double)sign * w));
                double twist = gravity ? (double)sign * 0.35 * Math.sin(t * Math.PI + drift * (Math.PI * 2)) : 0.08;
                q = q.add(0.0, envelope * twist, 0.0);
                Astral.link(q, 0.004 + 0.014 * envelope, strength * (0.28 + 0.47 * envelope));
            }
            Astral.weave(sign > 0 ? enamel : rim, 1.5, enamel, 0.095, 0.27);
        }
        if (ice || child == 6 || parent == 6) {
            for (int j = 1; j < 5; ++j) {
                Vec3 q = from.lerp(tip, (double)j * 0.2);
                double h = 0.05 + 0.085 * (double)(j % 2);
                Astral.ray(q.add(side.scale(h)), q.subtract(side.scale(h)), 0.015, j % 2 == 0 ? 15970896 : rim, strength);
            }
        } else {
            if (one) {
                return;
            }
            if (length > 2.0 && (child == 3 || parent == 3)) {
                Lineage.mark(3, tip, along, side, 0.32, strength);
            } else if (length > 2.0 && child == 5) {
                Astral.ring(tip, side, Astral.UP, 0.21, 0.016, rim, strength * 0.7);
            }
        }
    }
}

