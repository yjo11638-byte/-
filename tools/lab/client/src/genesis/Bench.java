package genesis;

import static org.lwjgl.opengl.GL33C.*;

import java.nio.file.*;

/** Lab only. Swaps the spell shaders of a running game for the ones on disk. */
public final class Bench {
  public static float sceneTime(){
    var c=Rite.focus();
    return c==null?-1:c.time;
  }
  static int part(int type, Path file) throws Exception {
    int s = glCreateShader(type);
    glShaderSource(s, Files.readString(file));
    glCompileShader(s);
    if (glGetShaderi(s, GL_COMPILE_STATUS) == 0)
      throw new Exception(file.getFileName() + " " + glGetShaderInfoLog(s));
    return s;
  }

  static int link(Path dir, String v, String f) throws Exception {
    int p = glCreateProgram(), a = part(GL_VERTEX_SHADER, dir.resolve(v)), b = part(GL_FRAGMENT_SHADER, dir.resolve(f));
    glAttachShader(p, a);
    glAttachShader(p, b);
    glLinkProgram(p);
    glDeleteShader(a);
    glDeleteShader(b);
    if (glGetProgrami(p, GL_LINK_STATUS) == 0) throw new Exception(glGetProgramInfoLog(p));
    return p;
  }

  /** Where the bodies of long chants are for the eye: angle from the middle of the view, distance, size, light through creatures. */
  public static String bodies(net.minecraft.world.phys.Vec3 look) {
    var b = new StringBuilder();
    for (var s : Astral.objects.values()) {
      if (s.body == null || s.body.home == null) continue;
      var v = s.body.home.subtract(Astral.eye);
      double d = v.length(), a = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, v.dot(look) / Math.max(.01, d)))));
      b.append("%d/%d %.0f' %.1fm %s; ".formatted(s.body.reached, s.body.c.length, a, d, s.gone ? "gone" : ""));
    }
    return b + "through %.2f near %.1f".formatted(Astral.coreCount > 0 ? Astral.cores[3] : 0, Astral.nearLow[3]);
  }

  public static String reload(Path dir) {
    try {
      int g = link(dir, "lattice.vert", "lattice.frag"), r = link(dir, "quad.vert", "refraction.frag");
      glDeleteProgram(Astral.geometry);
      glDeleteProgram(Astral.resolve);
      Astral.geometry = g;
      Astral.resolve = r;
      Astral.fault = false;
      return "shaders reloaded";
    } catch (Exception e) {
      return "SHADER ERROR " + e.getMessage();
    }
  }

  public static String state() {
    return "fault=" + Astral.fault + " vertices=" + Astral.mesh.limit() / 7 + " fields=" + Astral.fieldCount;
  }
}
