/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import genesis.Vision;
import java.io.IOException;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL33C;

final class Relics {
    private static final Map<String, Shape> shapes = new HashMap<String, Shape>();
    private static final Map<String, Integer> places = new HashMap<String, Integer>();
    private static final ArrayDeque<Piece> spare = new ArrayDeque();
    static final List<Piece> behind = new ArrayList<Piece>();
    static final List<Piece> before = new ArrayList<Piece>();
    private static final int BUDGET = 260;
    private static int program;
    private static int vao;
    private static int vertices;
    private static int indices;

    Relics() {
    }

    static void load() throws IOException {
        int i;
        if (program != 0) {
            return;
        }
        program = Vision.compile("relic.vert", "relic.frag");
        ByteBuffer in = ByteBuffer.wrap(Vision.bytes("relics.bin")).order(ByteOrder.LITTLE_ENDIAN);
        for (i = in.getInt(); i > 0; --i) {
            byte[] name = new byte[32];
            in.get(name);
            shapes.put(new String(name, StandardCharsets.US_ASCII).trim(), new Shape(in.getInt(), in.getInt(), in.getInt(), in.getInt()));
        }
        vao = GL33C.glGenVertexArrays();
        GL33C.glBindVertexArray((int)vao);
        vertices = Relics.fill(in, 34962, 32);
        indices = Relics.fill(in, 34963, 4);
        for (i = 0; i < 4; ++i) {
            GL33C.glEnableVertexAttribArray((int)i);
        }
        GL33C.glVertexAttribPointer((int)0, (int)3, (int)5126, (boolean)false, (int)32, (long)0L);
        GL33C.glVertexAttribPointer((int)1, (int)4, (int)5122, (boolean)true, (int)32, (long)12L);
        GL33C.glVertexAttribPointer((int)2, (int)4, (int)5121, (boolean)true, (int)32, (long)20L);
        GL33C.glVertexAttribPointer((int)3, (int)4, (int)5122, (boolean)true, (int)32, (long)24L);
        System.out.println("[Astral] relics " + shapes.size());
    }

    private static int fill(ByteBuffer in, int target, int stride) {
        int size = in.getInt() * stride;
        int id = GL33C.glGenBuffers();
        ByteBuffer data = BufferUtils.createByteBuffer((int)size);
        data.put(in.slice(in.position(), size)).flip();
        in.position(in.position() + size);
        GL33C.glBindBuffer((int)target, (int)id);
        GL33C.glBufferData((int)target, (ByteBuffer)data, (int)35044);
        Reference.reachabilityFence(data);
        return id;
    }

    static boolean none() {
        return behind.isEmpty() && before.isEmpty();
    }

    static void clear() {
        spare.addAll(behind);
        spare.addAll(before);
        behind.clear();
        before.clear();
    }

    static Piece put(String name, Vec3 p, Vec3 x, Vec3 y, Vec3 z, double size, int hue, double alpha, boolean light) {
        Piece a = spare.isEmpty() ? new Piece() : spare.pop();
        a.shape = shapes.get(name);
        a.light = light;
        a.gold = Astral.gilded;
        a.hue = a.gold ? 16758077 : hue;
        a.alpha = (float)alpha;
        a.open = 1.0f;
        a.white = 0.0f;
        a.apart = 0.0f;
        a.lenient = 1.0f;
        a.slack = 0.0f;
        Vec3 q = p.subtract(Astral.eye);
        a.model.set((float)(x.x * size), (float)(x.y * size), (float)(x.z * size), 0.0f, (float)(y.x * size), (float)(y.y * size), (float)(y.z * size), 0.0f, (float)(z.x * size), (float)(z.y * size), (float)(z.z * size), 0.0f, (float)q.x, (float)q.y, (float)q.z, 1.0f);
        if (a.shape == null || alpha < 0.004 || before.size() + behind.size() >= 260) {
            spare.push(a);
        } else {
            before.add(a);
        }
        return a;
    }

    static void back(Piece a) {
        if (before.remove(a)) {
            behind.add(a);
        }
    }

    private static int at(String name) {
        return places.computeIfAbsent(name, k -> GL33C.glGetUniformLocation((int)program, (CharSequence)k));
    }

    static void draw(List<Piece> list, Matrix4f clip, Matrix4f inverse, Matrix4f view, int width, int height, float t, float gain) {
        if (list.isEmpty()) {
            return;
        }
        int func = GL33C.glGetInteger((int)2932);
        GL33C.glEnable((int)2929);
        GL33C.glDepthMask((boolean)true);
        GL33C.glDepthFunc((int)516);
        GL33C.glClearBufferfv((int)6145, (int)0, (float[])new float[]{0.0f});
        GL33C.glUseProgram((int)program);
        GL33C.glBindVertexArray((int)vao);
        float[] m = new float[16];
        GL33C.glUniform1i((int)Relics.at("depthMap"), (int)2);
        GL33C.glUniform1i((int)Relics.at("ink"), (int)3);
        GL33C.glUniformMatrix4fv((int)Relics.at("vp"), (boolean)false, (float[])clip.get(m));
        GL33C.glUniformMatrix4fv((int)Relics.at("viewRay"), (boolean)false, (float[])inverse.get(m));
        GL33C.glUniformMatrix3fv((int)Relics.at("look"), (boolean)false, (float[])view.get3x3(new Matrix3f()).get(new float[9]));
        GL33C.glUniform2f((int)Relics.at("extent"), (float)width, (float)height);
        GL33C.glUniform1f((int)Relics.at("t"), (float)(t % 1000.0f));
        GL33C.glUniform1f((int)Relics.at("gain"), (float)gain);
        for (Piece a : list) {
            GL33C.glUniformMatrix4fv((int)Relics.at("model"), (boolean)false, (float[])a.model.get(m));
            GL33C.glUniform3f((int)Relics.at("hue"), (float)Relics.light(a.hue >> 16), (float)Relics.light(a.hue >> 8), (float)Relics.light(a.hue));
            GL33C.glUniform1f((int)Relics.at("alpha"), (float)a.alpha);
            GL33C.glUniform1f((int)Relics.at("open"), (float)a.open);
            GL33C.glUniform1f((int)Relics.at("apart"), (float)a.apart);
            GL33C.glUniform1f((int)Relics.at("white"), (float)a.white);
            GL33C.glUniform1f((int)Relics.at("lenient"), (float)a.lenient);
            GL33C.glUniform1f((int)Relics.at("slack"), (float)a.slack);
            GL33C.glUniform1f((int)Relics.at("gilded"), (float)(a.gold ? 1.0f : 0.0f));
            GL33C.glDrawElements((int)4, (int)(a.light ? a.shape.lightCount : a.shape.count), (int)5125, (long)(4L * (long)(a.light ? a.shape.lightFirst : a.shape.first)));
        }
        GL33C.glDisable((int)2929);
        GL33C.glDepthMask((boolean)false);
        GL33C.glDepthFunc((int)func);
    }

    private static float light(int c) {
        return (float)Math.pow((double)(c & 0xFF) / 255.0, 1.9);
    }

    record Shape(int first, int count, int lightFirst, int lightCount) {
    }

    static final class Piece {
        Shape shape;
        boolean light;
        boolean gold;
        final Matrix4f model = new Matrix4f();
        int hue;
        float alpha;
        float open;
        float apart;
        float white;
        float lenient;
        float slack;

        Piece() {
        }

        Piece open(double v) {
            this.open = (float)v;
            return this;
        }

        Piece apart(double v) {
            this.apart = (float)v;
            return this;
        }

        Piece white(double v) {
            this.white = (float)Math.max(0.0, Math.min(1.0, v));
            return this;
        }

        Piece lenient(double share, double blocks) {
            this.lenient = (float)share;
            this.slack = (float)blocks;
            return this;
        }
    }
}

