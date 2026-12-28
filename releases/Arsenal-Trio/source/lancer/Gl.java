package lancer;

import static org.lwjgl.opengl.GL33C.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

/** Raw OpenGL behind the renderer: programs, buffers, targets, and a guard that leaves Minecraft's state as found. */
final class Gl {
    private Gl() {}
    static final int STRIDE = 36, COLOR = 0, DEPTH = 1, NOISE = 2, DETAIL = 3, AUX = 4, BEND = 5, UNITS = 6;
    static final Map<String, Program> programs = new HashMap<>();
    static final Map<String, Mesh> meshes = new HashMap<>();
    static int vao, vbo, ebo, ribbonVao, ribbonVbo, emptyVao, noise, detail;
    static boolean z01, ready;
    private static final float[] M = new float[16];

    record Mesh(int base, int vertices, int first, int count, float radius) {}

    static final class Program {
        final int id; final String name; private final Map<String, Integer> at = new HashMap<>();
        Program(String name, String vert, String frag) throws IOException {
            this.name = name; int v = shader(GL_VERTEX_SHADER, vert), f = shader(GL_FRAGMENT_SHADER, frag);
            id = glCreateProgram(); glAttachShader(id, v); glAttachShader(id, f); glLinkProgram(id); glDeleteShader(v); glDeleteShader(f);
            if (glGetProgrami(id, GL_LINK_STATUS) == 0) throw new IOException(name + " link: " + glGetProgramInfoLog(id));
            glUseProgram(id);
            for (Object[] s : new Object[][]{{"scene", COLOR}, {"src", COLOR}, {"depthMap", DEPTH}, {"noiseVol", NOISE}, {"detail", DETAIL}, {"bloom", AUX}, {"volume", AUX}, {"bend", BEND}}) if (loc((String) s[0]) >= 0) glUniform1i(loc((String) s[0]), (int) s[1]);
            i("remap", z01 ? 0 : 1);
        }
        int loc(String n) { return at.computeIfAbsent(n, k -> glGetUniformLocation(id, k)); }
        Program i(String n, int v) { glUniform1i(loc(n), v); return this; }
        Program f(String n, float v) { glUniform1f(loc(n), v); return this; }
        Program v(String n, float x, float y) { glUniform2f(loc(n), x, y); return this; }
        Program v(String n, float x, float y, float z) { glUniform3f(loc(n), x, y, z); return this; }
        Program v(String n, Vector3f a) { glUniform3f(loc(n), a.x, a.y, a.z); return this; }
        Program m(String n, Matrix4f m) { glUniformMatrix4fv(loc(n), false, m.get(M)); return this; }
        Program fv(String n, float[] a, int size) { int l = loc(n); if (l >= 0) switch (size) { case 1 -> glUniform1fv(l, a); case 3 -> glUniform3fv(l, a); case 4 -> glUniform4fv(l, a); case 16 -> glUniformMatrix4fv(l, false, a); default -> throw new IllegalArgumentException(); } return this; }
    }
    private static String source(String file) throws IOException {
        String s = new String(Rig.bytes("shaders/" + file), StandardCharsets.UTF_8);
        return s.startsWith("#include common.glsl") ? new String(Rig.bytes("shaders/common.glsl"), StandardCharsets.UTF_8) + s.substring(s.indexOf('\n')) : s;
    }
    private static int shader(int type, String file) throws IOException {
        int s = glCreateShader(type); glShaderSource(s, source(file)); glCompileShader(s);
        if (glGetShaderi(s, GL_COMPILE_STATUS) == 0) throw new IOException(file + ": " + glGetShaderInfoLog(s));
        return s;
    }

    static void load() throws IOException {
        long begin = System.nanoTime();
        z01 = GL.getCapabilities().GL_ARB_clip_control && glGetInteger(0x935D) == 0x935F;
        for (String[] p : new String[][]{
            {"blade", "mesh.vert", "blade.frag"}, {"flow", "mesh.vert", "aura_flow.frag"}, {"shock", "mesh.vert", "shockwave.frag"}, {"debris", "mesh.vert", "debris.frag"},
            {"volume", "quad.vert", "aura_volume.frag"}, {"compression", "quad.vert", "compression.frag"}, {"atmosphere", "quad.vert", "atmosphere.frag"}, {"cut", "quad.vert", "world_cut.frag"}, {"rift", "quad.vert", "rift.frag"},
            {"distortion", "quad.vert", "distortion.frag"}, {"bloom", "quad.vert", "bloom.frag"}, {"final", "quad.vert", "final.frag"}, {"blit", "quad.vert", "blit.frag"},
            {"trail", "ribbon.vert", "trail.frag"}, {"drag", "ribbon.vert", "drag.frag"}, {"mote", "mote.vert", "mote.frag"}}) programs.put(p[0], new Program(p[0], p[1], p[2]));
        models(); textures();
        ribbonVao = glGenVertexArrays(); ribbonVbo = glGenBuffers(); glBindVertexArray(ribbonVao); glBindBuffer(GL_ARRAY_BUFFER, ribbonVbo);
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 28, 0); glEnableVertexAttribArray(1); glVertexAttribPointer(1, 4, GL_FLOAT, false, 28, 12);
        emptyVao = glGenVertexArrays(); ready = true;
        System.out.printf("[Lancer] renderer ready: %s, %d meshes, %d programs, z01=%b, %.2fs%n", glGetString(GL_RENDERER), meshes.size(), programs.size(), z01, (System.nanoTime() - begin) * 1e-9);
    }
    private static void models() throws IOException {
        ByteBuffer head = ByteBuffer.wrap(Rig.bytes("models.bin")); byte[] tag = new byte[4]; head.get(tag); int n = head.getInt();
        record Row(String name, Mesh mesh) {}
        List<Row> rows = new ArrayList<>();
        for (int k = 0; k < n; k++) { byte[] s = new byte[head.getShort()]; head.get(s); int base = head.getInt(), vc = head.getInt(), first = head.getInt(), ic = head.getInt(); rows.add(new Row(new String(s, StandardCharsets.US_ASCII), new Mesh(base, vc, first, ic, head.getFloat()))); }
        int nv = head.getInt(), ni = head.getInt(), seg = 144, ev = (seg + 1) * 9, ei = seg * 8 * 6;
        ByteBuffer v = MemoryUtil.memAlloc((nv + ev) * STRIDE), x = MemoryUtil.memAlloc((ni + ei) * 4);
        try {
            v.put(head.array(), head.position(), nv * STRIDE); x.put(head.array(), head.position() + nv * STRIDE, ni * 4);
            for (int a = 0; a <= seg; a++) for (int h = 0; h <= 8; h++) {            // unit cylinder wall for the blast
                double q = a * Math.PI * 2 / seg; v.putFloat((float) Math.sin(q)).putFloat(h / 8f).putFloat((float) Math.cos(q)).putShort((short) (Math.sin(q) * 32767)).putShort((short) 0).putShort((short) (Math.cos(q) * 32767)).putShort((short) 0).putInt(-1).putInt(0).putInt(0).putInt(0);
            }
            for (int a = 0; a < seg; a++) for (int h = 0; h < 8; h++) { int i = a * 9 + h; for (int o : new int[]{i, i + 9, i + 10, i, i + 10, i + 1}) x.putInt(o); }
            meshes.put("band", new Mesh(nv, ev, ni, ei, 1));
            for (Row r : rows) meshes.put(r.name.replace("rig_", ""), r.mesh);
            vao = glGenVertexArrays(); glBindVertexArray(vao); vbo = glGenBuffers(); glBindBuffer(GL_ARRAY_BUFFER, vbo); glBufferData(GL_ARRAY_BUFFER, v.flip(), GL_STATIC_DRAW); ebo = glGenBuffers(); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo); glBufferData(GL_ELEMENT_ARRAY_BUFFER, x.flip(), GL_STATIC_DRAW);
        } finally { MemoryUtil.memFree(v); MemoryUtil.memFree(x); }
        for (int k = 0; k < 6; k++) glEnableVertexAttribArray(k);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, STRIDE, 0); glVertexAttribPointer(1, 3, GL_SHORT, true, STRIDE, 12); glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, STRIDE, 20); glVertexAttribPointer(3, 4, GL_UNSIGNED_BYTE, true, STRIDE, 24);
        glVertexAttribIPointer(4, 4, GL_UNSIGNED_BYTE, STRIDE, 28); glVertexAttribPointer(5, 4, GL_UNSIGNED_BYTE, true, STRIDE, 32);
    }
    private static void textures() throws IOException {
        int[] keys = {GL_UNPACK_ROW_LENGTH, GL_UNPACK_SKIP_PIXELS, GL_UNPACK_SKIP_ROWS, GL_UNPACK_ALIGNMENT, GL_UNPACK_IMAGE_HEIGHT, GL_UNPACK_SKIP_IMAGES}, old = new int[keys.length];
        for (int i = 0; i < keys.length; i++) { old[i] = glGetInteger(keys[i]); glPixelStorei(keys[i], keys[i] == GL_UNPACK_ALIGNMENT ? 4 : 0); }
        int pbo = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING); glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        byte[] raw = Rig.bytes("noise64.bin"); ByteBuffer b = MemoryUtil.memAlloc(raw.length).put(raw).flip();
        noise = glGenTextures(); glActiveTexture(GL_TEXTURE0 + NOISE); glBindTexture(GL_TEXTURE_3D, noise); glTexImage3D(GL_TEXTURE_3D, 0, GL_RGBA8, 64, 64, 64, 0, GL_RGBA, GL_UNSIGNED_BYTE, b); MemoryUtil.memFree(b);
        for (int p : new int[]{GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T, GL_TEXTURE_WRAP_R}) glTexParameteri(GL_TEXTURE_3D, p, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAX_LEVEL, 0);
        var img = ImageIO.read(new ByteArrayInputStream(Rig.bytes("detail.png"))); int w = img.getWidth(), h = img.getHeight(); ByteBuffer t = MemoryUtil.memAlloc(w * h * 4).order(ByteOrder.BIG_ENDIAN);
        for (int c : img.getRGB(0, 0, w, h, null, 0, w)) t.putInt(c << 8 | c >>> 24);
        detail = glGenTextures(); bind(DETAIL, detail); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, t.flip()); MemoryUtil.memFree(t); glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) glTexParameterf(GL_TEXTURE_2D, 0x84FE, 8);
        for (int i = 0; i < keys.length; i++) glPixelStorei(keys[i], old[i]); glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo);
    }
    static void bind(int unit, int id) { glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, id); }

    /** A texture with its own framebuffer. */
    static final class Target {
        final int tex, fbo, w, h;
        Target(int w, int h, int format, boolean linear) {
            this.w = w; this.h = h; tex = glGenTextures(); bind(COLOR, tex); boolean depth = format == GL_DEPTH_COMPONENT32F;
            glTexImage2D(GL_TEXTURE_2D, 0, format, w, h, 0, depth ? GL_DEPTH_COMPONENT : GL_RGBA, GL_FLOAT, 0L); int f = linear ? GL_LINEAR : GL_NEAREST;
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, f); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, f); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
            fbo = glGenFramebuffers(); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, depth ? GL_DEPTH_ATTACHMENT : GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
        }
        Target use() { glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo); glViewport(0, 0, w, h); return this; }
        void free() { glDeleteFramebuffers(fbo); glDeleteTextures(tex); }
    }

    static void emptyInstances(int n) { glBindVertexArray(emptyVao); glDrawArraysInstanced(GL_TRIANGLE_STRIP, 0, 4, n); }
    static void quad() { glBindVertexArray(emptyVao); glDrawArrays(GL_TRIANGLES, 0, 3); }
    static void mesh(String name, int instances) {
        Mesh m = meshes.get(name); glBindVertexArray(vao);
        if (instances <= 1) glDrawElementsBaseVertex(GL_TRIANGLES, m.count, GL_UNSIGNED_INT, m.first * 4L, m.base); else glDrawElementsInstancedBaseVertex(GL_TRIANGLES, m.count, GL_UNSIGNED_INT, m.first * 4L, instances, m.base);
    }

    static final class Saved implements AutoCloseable {
        private static final int[] FLAGS = {GL_BLEND, GL_DEPTH_TEST, GL_SCISSOR_TEST, GL_CULL_FACE, GL_FRAMEBUFFER_SRGB, GL_MULTISAMPLE, GL_STENCIL_TEST, GL_POLYGON_OFFSET_FILL};
        final boolean[] on = new boolean[FLAGS.length]; final int[] tex = new int[UNITS], samp = new int[UNITS], view = new int[4], blend = new int[6]; final int volume, read, draw, array, buffer, prog, unit, func, rb; final boolean write; final boolean[] mask = new boolean[4];
        Saved() {
            read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING); draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING); array = glGetInteger(GL_VERTEX_ARRAY_BINDING); buffer = glGetInteger(GL_ARRAY_BUFFER_BINDING); prog = glGetInteger(GL_CURRENT_PROGRAM); unit = glGetInteger(GL_ACTIVE_TEXTURE); func = glGetInteger(GL_DEPTH_FUNC); rb = glGetInteger(GL_RENDERBUFFER_BINDING); write = glGetBoolean(GL_DEPTH_WRITEMASK); glGetIntegerv(GL_VIEWPORT, view);
            int[] k = {GL_BLEND_SRC_RGB, GL_BLEND_DST_RGB, GL_BLEND_SRC_ALPHA, GL_BLEND_DST_ALPHA, GL_BLEND_EQUATION_RGB, GL_BLEND_EQUATION_ALPHA}; for (int i = 0; i < 6; i++) blend[i] = glGetInteger(k[i]);
            try (var st = org.lwjgl.system.MemoryStack.stackPush()) { var m = st.malloc(4); glGetBooleanv(GL_COLOR_WRITEMASK, m); for (int i = 0; i < 4; i++) mask[i] = m.get(i) != 0; }
            for (int i = 0; i < FLAGS.length; i++) { on[i] = glIsEnabled(FLAGS[i]); glDisable(FLAGS[i]); }
            for (int i = 0; i < UNITS; i++) { glActiveTexture(GL_TEXTURE0 + i); tex[i] = glGetInteger(GL_TEXTURE_BINDING_2D); samp[i] = glGetInteger(GL_SAMPLER_BINDING); glBindSampler(i, 0); }
            glActiveTexture(GL_TEXTURE0 + NOISE); volume = glGetInteger(GL_TEXTURE_BINDING_3D); glBlendEquation(GL_FUNC_ADD); glColorMask(true, true, true, true);
        }
        @Override public void close() {
            for (int i = 0; i < FLAGS.length; i++) if (on[i]) glEnable(FLAGS[i]); else glDisable(FLAGS[i]);
            glActiveTexture(GL_TEXTURE0 + NOISE); glBindTexture(GL_TEXTURE_3D, volume); for (int i = 0; i < UNITS; i++) { bind(i, tex[i]); glBindSampler(i, samp[i]); }
            glActiveTexture(unit); glBindVertexArray(array); glBindBuffer(GL_ARRAY_BUFFER, buffer); glUseProgram(prog); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw); glBindFramebuffer(GL_READ_FRAMEBUFFER, read); glBindRenderbuffer(GL_RENDERBUFFER, rb); glViewport(view[0], view[1], view[2], view[3]);
            glDepthMask(write); glDepthFunc(func); glColorMask(mask[0], mask[1], mask[2], mask[3]); glBlendFuncSeparate(blend[0], blend[1], blend[2], blend[3]); glBlendEquationSeparate(blend[4], blend[5]);
        }
    }
}
