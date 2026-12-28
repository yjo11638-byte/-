package lancer;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Clips baked in Blender. The server sweeps the same blade path that the client draws. */
final class Rig {
    static final float FPS = 60f, HILT = .150f, TIP = 2.68f, SCALE = .96f;
    static String[] names;
    static int[] parent;
    static Matrix4f[] rest, inverse;
    static final Map<String, Integer> index = new HashMap<>();
    static final Map<String, Clip> clips = new LinkedHashMap<>();
    static int HAND, SWORD, SCABBARD, N;
    private Rig() {}

    record Clip(String name, int frames, boolean loop, short[] q, float[] p, float[] ext) {
        float length() { return (frames - 1) / FPS; }
    }
    /** Parent-local transforms. Slot N holds the sword relative to the scabbard. */
    static final class Pose {
        final Quaternionf[] q = new Quaternionf[N + 1];
        final Vector3f[] p = new Vector3f[N + 1];
        float seated, slide;
        final Vector3f aura = new Vector3f();
        Pose() { for (int i = 0; i <= N; i++) { q[i] = new Quaternionf(); p[i] = new Vector3f(); } }
        Pose set(Pose o) {
            for (int i = 0; i <= N; i++) { q[i].set(o.q[i]); p[i].set(o.p[i]); }
            seated = o.seated; slide = o.slide; aura.set(o.aura);
            return this;
        }
        /** Moves this pose toward another one. */
        Pose mix(Pose o, float w) {
            if (w <= 0) return this;
            if (w >= 1) return set(o);
            for (int i = 0; i <= N; i++) { q[i].slerp(o.q[i], w); p[i].lerp(o.p[i], w); }
            if (w > .5f) seated = o.seated;
            slide += (o.slide - slide) * w; aura.lerp(o.aura, w);
            return this;
        }
    }

    static byte[] bytes(String path) throws IOException {
        try (var in = Rig.class.getResourceAsStream("/assets/lancer/" + path)) {
            if (in == null) throw new FileNotFoundException(path);
            return in.readAllBytes();
        }
    }
    static synchronized void load() {
        if (names != null) return;
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes("anim.bin")))) {
            if (in.readInt() != 0x534D4131) throw new IOException("anim.bin");
            int n = in.readInt();
            var label = new String[n]; parent = new int[n]; rest = new Matrix4f[n]; inverse = new Matrix4f[n];
            for (int i = 0; i < n; i++) {
                label[i] = in.readUTF(); parent[i] = in.readShort(); index.put(label[i], i);
                float[] m = new float[12];
                for (int j = 0; j < 12; j++) m[j] = in.readFloat();
                rest[i] = new Matrix4f(m[0], m[4], m[8], 0, m[1], m[5], m[9], 0, m[2], m[6], m[10], 0, m[3], m[7], m[11], 1);
                inverse[i] = new Matrix4f(rest[i]).invert();
            }
            N = n; HAND = index.get("Hand.R"); SWORD = index.get("Sword"); SCABBARD = index.get("Scabbard");
            int count = in.readInt();
            for (int c = 0; c < count; c++) {
                String name = in.readUTF(); int frames = in.readInt(); boolean loop = in.readInt() != 0;
                short[] q = new short[frames * (n + 1) * 4]; float[] p = new float[frames * (n + 1) * 3], ext = new float[frames * 5];
                for (int k = 0; k < frames * (n + 1); k++) {
                    for (int j = 0; j < 4; j++) q[k * 4 + j] = in.readShort();
                    for (int j = 0; j < 3; j++) p[k * 3 + j] = in.readFloat();
                }
                for (int k = 0; k < ext.length; k++) ext[k] = in.readFloat();
                clips.put(name, new Clip(name, frames, loop, q, p, ext));
            }
            names = label;
        } catch (IOException e) { throw new IllegalStateException("Red Sun Lancer animation data", e); }
    }

    static Pose sample(Clip c, float time, Pose out) {
        float f = time * FPS, last = c.frames - 1;
        f = c.loop ? f - last * (float) Math.floor(f / last) : Math.clamp(f, 0, last);
        int a = Math.min((int) f, c.frames - 1), b = Math.min(a + 1, c.frames - 1);
        float w = f - a;
        int s = N + 1;
        var t = new Quaternionf();
        for (int i = 0; i < s; i++) {
            int u = (a * s + i) * 4, v = (b * s + i) * 4;
            out.q[i].set(c.q[u], c.q[u + 1], c.q[u + 2], c.q[u + 3]).normalize();
            if (w > 0) out.q[i].nlerp(t.set(c.q[v], c.q[v + 1], c.q[v + 2], c.q[v + 3]).normalize(), w);
            u = (a * s + i) * 3; v = (b * s + i) * 3;
            out.p[i].set(c.p[u] + (c.p[v] - c.p[u]) * w, c.p[u + 1] + (c.p[v + 1] - c.p[u + 1]) * w, c.p[u + 2] + (c.p[v + 2] - c.p[u + 2]) * w);
        }
        int u = a * 5, v = b * 5;
        out.seated = c.ext[u]; out.slide = c.ext[u + 1] + (c.ext[v + 1] - c.ext[u + 1]) * w;
        out.aura.set(c.ext[u + 2] + (c.ext[v + 2] - c.ext[u + 2]) * w, c.ext[u + 3] + (c.ext[v + 3] - c.ext[u + 3]) * w, c.ext[u + 4] + (c.ext[v + 4] - c.ext[u + 4]) * w);
        return out;
    }
    static void seat(Pose p, Matrix4f[] m) {
        int from = p.seated > .5f ? SCABBARD : HAND, slot = p.seated > .5f ? N : SWORD;
        m[SWORD].set(m[from]).translate(p.p[slot]).rotate(p.q[slot]);
    }
    static Matrix4f[] world(Pose p, Matrix4f[] m) {
        for (int i = 0; i < N; i++) {
            if (parent[i] < 0) m[i].identity(); else m[i].set(m[parent[i]]);
            if (i != SWORD) m[i].translate(p.p[i]).rotate(p.q[i]);
        }
        seat(p, m);
        return m;
    }
    static Matrix4f[] matrices() {
        var m = new Matrix4f[N];
        for (int i = 0; i < N; i++) m[i] = new Matrix4f();
        return m;
    }

    /** Torso follows the look direction while the feet stay put. Shared by the hit test and the picture. */
    static final float WAIST = 1.09f;
    static float aim(float pitch) { return (float) Math.toRadians(Math.clamp(pitch, -50f, 50f)); }

    /** Hilt and tip in body space, blocks, facing +Z. */
    static void blade(Clip c, float time, float pitch, float reach, Pose pose, Matrix4f[] m, Vector3f hilt, Vector3f tip) {
        world(sample(c, time, pose), m);
        var tilt = new Matrix4f().translation(0, WAIST, 0).rotateX(aim(pitch)).translate(0, -WAIST, 0);
        tilt.transformPosition(m[SWORD].transformPosition(0, 0, -HILT, hilt)).mul(SCALE);
        tilt.transformPosition(m[SWORD].transformPosition(0, 0, -TIP * reach, tip)).mul(SCALE);
    }
}
