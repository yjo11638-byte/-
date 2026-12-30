/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Vision;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

final class Vow {
    static final int FRAMES = 451;
    static final int HEAD = 39;
    static final int BONE = 7;
    static final int PIN = 0;
    static final int PIT = 3;
    static final int EYE = 7;
    static final int LOOK = 10;
    static final int GAZE = 13;
    static final int AXIS = 16;
    static final int SPIN = 19;
    static final int FALL = 20;
    static final int CRACK = 21;
    static final int RINGS = 23;
    static int count;
    static int stride;
    static float[] data;
    static final Matrix4f model;
    static final Quaternionf turn;
    static final Quaternionf next;
    static final Vector3f seam;

    Vow() {
    }

    static void load() throws IOException {
        ByteBuffer b = ByteBuffer.wrap(Vision.bytes("vow.bin")).order(ByteOrder.LITTLE_ENDIAN);
        int frames = b.getInt();
        count = b.getInt();
        stride = 39 + count * 7;
        if (count != 48 || frames != 451 || b.getInt() != 39 || b.remaining() != 4 * frames * stride) {
            throw new IOException("Unmatched Aion rig");
        }
        float[] d = new float[frames * stride];
        b.asFloatBuffer().get(d);
        data = d;
    }

    private static float key(float t) {
        return Math.clamp(t * 30.0f, 0.0f, 449.9999f);
    }

    static float sample(float t, int at) {
        float k = Vow.key(t);
        int i = (int)k;
        int a = i * stride + at;
        float[] d = data;
        return d[a] + (d[a + stride] - d[a]) * (k - (float)i);
    }

    static float smooth(float t, int at) {
        float k = Vow.key(t);
        int i = (int)k;
        float u = k - (float)i;
        float[] d = data;
        float p1 = d[i * stride + at];
        float p2 = d[(i + 1) * stride + at];
        float p0 = i > 0 ? d[(i - 1) * stride + at] : p1;
        float p3 = i + 2 < 451 ? d[(i + 2) * stride + at] : p2;
        return p1 + 0.5f * u * (p2 - p0 + u * (2.0f * p0 - 5.0f * p1 + 4.0f * p2 - p3 + u * (3.0f * (p1 - p2) + p3 - p0)));
    }

    static Vector3f point(float t, int at, Vector3f to) {
        return to.set(Vow.smooth(t, at), Vow.smooth(t, at + 1), Vow.smooth(t, at + 2));
    }

    static void gate(float t) {
        Vision.vec("pin", seam.set(Vow.sample(t, 0), Vow.sample(t, 1), Vow.sample(t, 2)));
    }

    static Matrix4f pose(float t, int joint) {
        float k = Vow.key(t);
        int i = (int)k;
        int a = i * stride + 39 + joint * 7;
        int b = a + stride;
        float[] d = data;
        float u = k - (float)i;
        turn.set(d[a], d[a + 1], d[a + 2], d[a + 3]).nlerp((Quaternionfc)next.set(d[b], d[b + 1], d[b + 2], d[b + 3]), u);
        return model.translationRotate(d[a + 4] + (d[b + 4] - d[a + 4]) * u, d[a + 5] + (d[b + 5] - d[a + 5]) * u, d[a + 6] + (d[b + 6] - d[a + 6]) * u, (Quaternionfc)turn);
    }

    static {
        model = new Matrix4f();
        turn = new Quaternionf();
        next = new Quaternionf();
        seam = new Vector3f();
    }
}

