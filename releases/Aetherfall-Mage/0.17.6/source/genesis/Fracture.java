/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Rite;
import genesis.Vision;
import genesis.Vow;
import java.io.IOException;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL33C;

final class Fracture {
    static int vein;
    static int veinVao;
    static int buffer;
    static int strokes;
    static int field;
    static int fieldFb;
    static final Vector3f origin;

    Fracture() {
    }

    static void load() throws IOException {
        vein = Vision.compile("vein.vert", "vein.frag");
        byte[] data = Vision.bytes("fracture.bin");
        ByteBuffer b = BufferUtils.createByteBuffer((int)data.length).put(data).flip();
        strokes = b.getInt();
        if (b.remaining() != strokes * 32) {
            throw new IOException("Unmatched fracture");
        }
        veinVao = GL33C.glGenVertexArrays();
        GL33C.glBindVertexArray((int)veinVao);
        buffer = GL33C.glGenBuffers();
        GL33C.glBindBuffer((int)34962, (int)buffer);
        GL33C.glBufferData((int)34962, (ByteBuffer)b.slice(4, strokes * 32), (int)35044);
        Reference.reachabilityFence(b);
        for (int j = 0; j < 2; ++j) {
            GL33C.glEnableVertexAttribArray((int)j);
            GL33C.glVertexAttribPointer((int)j, (int)4, (int)5126, (boolean)false, (int)32, (long)((long)j * 16L));
            GL33C.glVertexAttribDivisor((int)j, (int)1);
        }
    }

    static void unload() {
        GL33C.glDeleteProgram((int)vein);
        GL33C.glDeleteVertexArrays((int)veinVao);
        GL33C.glDeleteBuffers((int)buffer);
    }

    static void release() {
        if (field != 0) {
            GL33C.glDeleteTextures((int)field);
            GL33C.glDeleteFramebuffers((int)fieldFb);
        }
        fieldFb = 0;
        field = 0;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    static boolean draw(Rite.Cast c, Vector3f pit) {
        float scale;
        float t = c.time;
        if (t <= 8.9f || t >= 10.3f) {
            return false;
        }
        float asp = (float)Vision.w / (float)Vision.h;
        float rim = pit.z > 0.0f ? pit.z : 0.0f;
        float bold = 1.0f;
        if (c.mine()) {
            float off = pit.z > 0.0f ? Rite.ease(0.34, 0.62, Math.max(Math.abs(pit.x - 0.5f), Math.abs(pit.y - 0.5f))) : 1.0f;
            origin.set(off < 1.0f ? pit.x + (0.5f - pit.x) * off : 0.5f, off < 1.0f ? pit.y + (0.5f - pit.y) * off : 0.5f, 0.0f);
            rim *= 1.0f - off;
            scale = Math.max(1.0f, Math.max(Math.max(Fracture.origin.x, 1.0f - Fracture.origin.x) * asp / 1.35f, Math.max(Fracture.origin.y, 1.0f - Fracture.origin.y)));
        } else {
            if (pit.z <= 0.0f || Math.abs(pit.x - 0.5f) > 1.6f || Math.abs(pit.y - 0.5f) > 1.6f) {
                return false;
            }
            origin.set(pit.x, pit.y, 0.0f);
            float whole = Vow.sample(t, 6);
            scale = Math.min(1.0f, 3.4f * pit.z * whole / Math.max(0.01f, Vision.solar(t)));
            bold = Math.min(3.0f, 1.0f + 0.35f / Math.max(0.1f, scale));
        }
        float home = Rite.ease(9.960000190734863, 10.240000190734863, t);
        origin.lerp((Vector3fc)new Vector3f(0.5f, 0.5f, 0.0f), home);
        int[] keep = new int[]{GL33C.glGetInteger((int)32969), GL33C.glGetInteger((int)32968), GL33C.glGetInteger((int)32971), GL33C.glGetInteger((int)32970)};
        int equation = GL33C.glGetInteger((int)32777);
        float[] clear = new float[4];
        GL33C.glGetFloatv((int)3106, (float[])clear);
        if (field == 0) {
            field = GL33C.glGenTextures();
            Vision.bind(3, field);
            GL33C.glTexImage2D((int)3553, (int)0, (int)32856, (int)Vision.w, (int)Vision.h, (int)0, (int)6408, (int)5121, (long)0L);
            for (int k : new int[]{10241, 10240}) {
                GL33C.glTexParameteri((int)3553, (int)k, (int)9729);
            }
            for (int k : new int[]{10242, 10243}) {
                GL33C.glTexParameteri((int)3553, (int)k, (int)33071);
            }
            fieldFb = GL33C.glGenFramebuffers();
            GL33C.glBindFramebuffer((int)36009, (int)fieldFb);
            Vision.attach(36064, field);
        } else {
            Vision.bind(3, 0);
        }
        try {
            GL33C.glBindFramebuffer((int)36009, (int)fieldFb);
            GL33C.glClearColor((float)0.0f, (float)0.0f, (float)0.0f, (float)0.0f);
            GL33C.glClear((int)16384);
            GL33C.glBindVertexArray((int)veinVao);
            GL33C.glEnable((int)3042);
            GL33C.glBlendEquation((int)32776);
            GL33C.glBlendFunc((int)1, (int)1);
            Vision.use(vein, t);
            Vision.f("aspect", asp);
            Vision.f("scale", scale);
            GL33C.glUniform2f((int)Vision.loc("origin"), (float)Fracture.origin.x, (float)Fracture.origin.y);
            Vision.f("front", rim / scale + Vow.smooth(t, 21));
            Vision.f("left", Vow.smooth(t, 22));
            Vision.f("pixel", 1.0f / (float)Vision.h);
            Vision.f("rim", rim);
            Vision.f("bold", bold);
            GL33C.glDrawArraysInstanced((int)5, (int)0, (int)4, (int)strokes);
        }
        finally {
            GL33C.glBlendEquation((int)equation);
            GL33C.glDisable((int)3042);
            GL33C.glBlendFuncSeparate((int)keep[0], (int)keep[1], (int)keep[2], (int)keep[3]);
            GL33C.glClearColor((float)clear[0], (float)clear[1], (float)clear[2], (float)clear[3]);
            GL33C.glBindVertexArray((int)Vision.vao);
            GL33C.glBindFramebuffer((int)36009, (int)Vision.output);
            Vision.bind(3, field);
        }
        return true;
    }

    static {
        origin = new Vector3f();
    }
}

