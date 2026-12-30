package genesis;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

/**
 * Ornaments that were modelled in Blender (Atelier/relics.py): kept on the card, lit per pixel and drawn with a depth of
 * their own into the layer of the spells.
 */
final class Relics {
  record Shape(int first, int count, int lightFirst, int lightCount) {}

  /** One relic in the picture. open: 0 all of it in one point, 1 whole. apart: how far its pieces have flown. */
  static final class Piece {
    Shape shape;
    boolean light, gold;
    final Matrix4f model = new Matrix4f();
    int hue;
    float alpha, open, apart, white, lenient, slack, lit;

    Piece open(double v) { open = (float) v; return this; }
    Piece apart(double v) { apart = (float) v; return this; }
    Piece white(double v) { white = (float) max(0, min(1, v)); return this; }
    /** Large stones in plain sunlight look like lemon. In an overload they get a deeper gold. */
    Piece deep() { if (gold) hue = 0xff9630; return this; }
    /** How many of the twelve hours of a clock are lit. */
    Piece lit(double v) { lit = (float) v; return this; }
    /**
     * The scene covers it only if it stands nearer than this share of its distance, or nearer by so many blocks. An
     * ornament before a body is not cut by an arm or by the ground, but a wall still hides it.
     */
    Piece lenient(double share, double blocks) { lenient = (float) share; slack = (float) blocks; return this; }
  }

  private static final Map<String, Shape> shapes = new HashMap<>();
  private static final Map<String, Integer> places = new HashMap<>();
  private static final ArrayDeque<Piece> spare = new ArrayDeque<>();
  static final List<Piece> behind = new ArrayList<>(), before = new ArrayList<>();
  private static final int BUDGET = 260; // relics in one picture
  private static int program, vao, vertices, indices;

  static void load() throws IOException {
    if (program != 0) return;
    program = Vision.compile("relic.vert", "relic.frag");
    var in = ByteBuffer.wrap(Vision.bytes("relics.bin")).order(ByteOrder.LITTLE_ENDIAN);
    for (int i = in.getInt(); i > 0; i--) {
      byte[] name = new byte[32];
      in.get(name);
      shapes.put(new String(name, StandardCharsets.US_ASCII).trim(), new Shape(in.getInt(), in.getInt(), in.getInt(), in.getInt()));
    }
    vao = glGenVertexArrays();
    glBindVertexArray(vao);
    vertices = fill(in, GL_ARRAY_BUFFER, 32);
    indices = fill(in, GL_ELEMENT_ARRAY_BUFFER, 4);
    for (int i = 0; i < 4; i++) glEnableVertexAttribArray(i);
    glVertexAttribPointer(0, 3, GL_FLOAT, false, 32, 0L);
    glVertexAttribPointer(1, 4, GL_SHORT, true, 32, 12L);
    glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 32, 20L);
    glVertexAttribPointer(3, 4, GL_SHORT, true, 32, 24L);
    System.out.println("[Astral] relics " + shapes.size());
  }

  private static int fill(ByteBuffer in, int target, int stride) {
    int size = in.getInt() * stride, id = glGenBuffers();
    var data = BufferUtils.createByteBuffer(size);
    data.put(in.slice(in.position(), size)).flip();
    in.position(in.position() + size);
    glBindBuffer(target, id);
    glBufferData(target, data, GL_STATIC_DRAW);
    java.lang.ref.Reference.reachabilityFence(data); // the driver reads the address, not the object
    return id;
  }

  static boolean none() { return behind.isEmpty() && before.isEmpty(); }

  static void clear() {
    spare.addAll(behind);
    spare.addAll(before);
    behind.clear();
    before.clear();
  }

  /** Puts a relic at p. x is its right, y its upper side and z the side that it shows. */
  static Piece put(String name, Vec3 p, Vec3 x, Vec3 y, Vec3 z, double size, int hue, double alpha, boolean light) {
    var a = spare.isEmpty() ? new Piece() : spare.pop();
    a.shape = shapes.get(name);
    a.light = light;
    a.gold = Astral.gilded;
    a.hue = a.gold ? Mantle.SUN : hue;
    a.alpha = (float) alpha;
    a.open = 1;
    a.apart = a.white = a.lit = 0;
    a.lenient = 1;
    a.slack = 0;
    Vec3 q = p.subtract(Astral.eye);
    a.model.set(
        (float) (x.x * size), (float) (x.y * size), (float) (x.z * size), 0,
        (float) (y.x * size), (float) (y.y * size), (float) (y.z * size), 0,
        (float) (z.x * size), (float) (z.y * size), (float) (z.z * size), 0,
        (float) q.x, (float) q.y, (float) q.z, 1);
    if (a.shape == null || alpha < .004 || before.size() + behind.size() >= BUDGET) spare.push(a);
    else before.add(a);
    return a;
  }

  /** The last one belongs behind the spells instead of before them. */
  static void back(Piece a) { if (before.remove(a)) behind.add(a); }

  private static int at(String name) { return places.computeIfAbsent(name, k -> glGetUniformLocation(program, k)); }

  /** Draws into the bound layer, which needs a depth of its own. Units 2 and 3 hold the depth of the scene and the noise. */
  static void draw(List<Piece> list, Matrix4f clip, Matrix4f inverse, Matrix4f view, int width, int height, float t, float gain) {
    if (list.isEmpty()) return;
    int func = glGetInteger(GL_DEPTH_FUNC);
    glEnable(GL_DEPTH_TEST);
    glDepthMask(true);
    glDepthFunc(GL_GREATER); // the game counts depth backwards
    glClearBufferfv(GL_DEPTH, 0, new float[] {0});
    glUseProgram(program);
    glBindVertexArray(vao);
    float[] m = new float[16];
    glUniform1i(at("depthMap"), 2);
    glUniform1i(at("ink"), 3);
    glUniformMatrix4fv(at("vp"), false, clip.get(m));
    glUniformMatrix4fv(at("viewRay"), false, inverse.get(m));
    glUniformMatrix3fv(at("look"), false, view.get3x3(new Matrix3f()).get(new float[9]));
    glUniform2f(at("extent"), width, height);
    glUniform1f(at("t"), t % 1000);
    glUniform1f(at("gain"), gain);
    for (var a : list) {
      glUniformMatrix4fv(at("model"), false, a.model.get(m));
      glUniform3f(at("hue"), light(a.hue >> 16), light(a.hue >> 8), light(a.hue));
      glUniform1f(at("alpha"), a.alpha);
      glUniform1f(at("open"), a.open);
      glUniform1f(at("apart"), a.apart);
      glUniform1f(at("white"), a.white);
      glUniform1f(at("lit"), a.lit);
      glUniform1f(at("lenient"), a.lenient);
      glUniform1f(at("slack"), a.slack);
      glUniform1f(at("gilded"), a.gold ? 1 : 0);
      glDrawElements(GL_TRIANGLES, a.light ? a.shape.lightCount : a.shape.count, GL_UNSIGNED_INT, 4L * (a.light ? a.shape.lightFirst : a.shape.first));
    }
    glDisable(GL_DEPTH_TEST);
    glDepthMask(false);
    glDepthFunc(func);
  }

  /** A deeper colour than the lines have: the stones are lit from inside. */
  private static float light(int c) { return (float) pow((c & 255) / 255., 1.9); }
}
