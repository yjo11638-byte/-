package yj.aetherfall;

import static org.lwjgl.opengl.GL33C.*;

import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Lab only. Casts a list of chants one after the other in the running game, notes which steps came
 * to life and takes pictures at given moments of the last passage. A line of the list file:
 * "code distance camera yaw pitch when,when,...". "when" is a share of the passage (p.5), ticks
 * after the last step was born (b3) or ticks after the cast (c4). The camera "stay" goes to
 * the place of the last dash once the last step is born, "wait" stands behind the caster's first place all the time.
 */
final class Album {
  record Page(String code, double away, String camera, float yaw, float pitch, String[] when, boolean track) {}

  static final List<Page> pages = new ArrayList<>();
  static final List<double[]> spots = new ArrayList<>();
  static int at = -1, clock, frames, shots, width = 480, height = 270, limit = 150, quiet, extra = 9;
  static long opened, castAt, bornAt, slowest, previous;
  static double first;
  static boolean[] taken;
  static int reached, links, wrong;
  static final Set<Integer> spoken = new TreeSet<>();
  static Path out;
  static StringBuilder table;
  static int fbo, tex, read;
  static ByteBuffer pixels;
  static volatile String verdict;
  static volatile boolean clean;
  static double rate, slowAt, shooting;
  static int count;
  static final ArrayDeque<Vec3> trod = new ArrayDeque<>();
  static Vec3 left;

  static boolean running() {
    return at >= 0;
  }

  /**
   * album LIST FOLDER [width height [extra ticks]]   With -Dmage.growth=plain the mage has a larger bar and no
   * other points, with gold every chant is cast in the overload, with full also echoes and seals are at work.
   */
  static void open(String[] w) throws Exception {
    pages.clear();
    for (String s : Files.readAllLines(Path.of(w[1]))) {
      String[] a = s.trim().split("\\s+");
      if (a.length > 5) pages.add(new Page(a[0], Double.parseDouble(a[1]), a[2], Float.parseFloat(a[3]), Float.parseFloat(a[4]), a[5].split(","), a.length > 6 && a[6].equals("track")));
    }
    out = Path.of(w[2]);
    Files.createDirectories(out);
    if (w.length > 4) {
      width = Integer.parseInt(w[3]);
      height = Integer.parseInt(w[4]);
    }
    if (w.length > 5) extra = Integer.parseInt(w[5]);
    table = new StringBuilder();
    at = 0;
    clock = 0;
    opened = System.nanoTime();
    Probe.log("album " + pages.size() + " pages");
  }

  static void step(Minecraft m) throws Exception {
    if (at >= pages.size()) {
      Files.writeString(out.resolve("album.tsv"), table);
      Files.writeString(out.resolve("bodies.tsv"), placed);
      placed.setLength(0);
      Probe.log("album done " + pages.size() + " pages " + (System.nanoTime() - opened) / 1_000_000_000L + "s");
      at = -1;
      Probe.eye = null;
      return;
    }
    Page q = pages.get(at);
    clock++;
    if (clock == 1) {
      clean = false;
      verdict = null;
      Probe.run(m, p -> {
        var f = Mage.world(p);
        f.w.cancel(p.getUUID(), false);
        if (spots.isEmpty()) for (Mob b : Probe.targets) spots.add(new double[] {b.getX(), b.getY(), b.getZ()});
        for (int i = 0; i < spots.size(); i++) {
          Mob b = Probe.targets.get(i);
          double[] s = spots.get(i).clone();
        s[2] += q.away > 17 ? q.away - 17 : 0; // the floor ends behind the start
          b.setPos(s[0], s[1], s[2]);
          b.setDeltaMovement(Vec3.ZERO);
          b.invulnerableTime = 0;
        }
        Probe.reset(p, 0);
        String growth = System.getProperty("mage.growth", "");
        if (!growth.isEmpty()) {
          var b=Mage.books.get(p.getUUID());
          b.growth.refund();
          b.growth.free=java.math.BigInteger.valueOf(300);
          b.growth.invest(Growth.Stat.spirit,java.math.BigInteger.valueOf(100));
          if (growth.equals("full")) {
            b.growth.invest(Growth.Stat.echo,java.math.BigInteger.valueOf(100));
            b.growth.invest(Growth.Stat.seal,java.math.BigInteger.TEN);
          }
          b.charge=32;
          b.mana=b.capacity();
          b.surge=0;
          if (!growth.equals("plain")) b.surge();
          f.impact.clear(p.getUUID());
          Mage.status(p,"","",true);
        }
        p.teleportTo(p.level(), 34.5, 154.01, 25.5 - Math.min(17, q.away), Set.of(), q.yaw, q.pitch, false);
        clean = true;
      });
      reached = links = wrong = 0;
      spoken.clear();
      castAt = bornAt = 0;
      Probe.eye = null;
      left = null;
      trod.clear();
      taken = new boolean[q.when.length];
      boolean wait = q.camera.equals("wait");
      m.options.setCameraType(q.camera.equals("back") || wait ? CameraType.THIRD_PERSON_BACK : q.camera.equals("front") ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
      if (wait) stay(m, q);
      return;
    }
    if (clock == 2) {
      if (!clean) clock--;
      return;
    }
    if (clock < 5) {
      m.player.setYRot(q.yaw);
      m.player.setXRot(q.pitch);
      genesis.Astral.clear();
      return;
    }
    if (clock == 5) {
      Probe.run(m, p -> first = hurt());
      Spells.send(q.code);
      castAt = System.nanoTime();
      if (Live.reel != null) Probe.log("page %s cast %.4f".formatted(q.code, (castAt - Live.began) / 1e9));
      rate = 0;
      count = 0;
      slowest = 0;
      shooting = 0;
      quiet = 0;
      return;
    }
    trod.addLast(m.player.position());
    if (trod.size() > 5) trod.removeFirst();
    if (q.track && Probe.targets.size() > 0) { // a player keeps the eyes on the enemy
      // After the last step the view swings aside, so that the caster does not hide what stands behind.
      double swing = !q.camera.equals("front") || reached < q.code.length() ? 0 : Math.min(1, (System.nanoTime() - bornAt) / 1.5e8);
      aim(m, Probe.targets.get(0).getBoundingBox().getCenter(), 30 * swing * swing * (3 - 2 * swing));
    }
    if (q.camera.equals("stay") && reached == q.code.length() && Probe.eye == null) stay(m, q);
    Probe.run(m, p -> {
      var w = Mage.world(p).w;
      quiet = w.casts.isEmpty() ? quiet + 1 : 0;
      verdict = "%.1f".formatted(hurt() - first);
    });
    boolean all = true;
    for (boolean b : taken) all &= b;
    if (all && quiet > extra || clock > limit) {
      double mean = rate / Math.max(1, count);
      table.append(q.code).append('\t').append(reached).append('\t').append(links).append('\t').append(wrong).append('\t').append(verdict).append('\t')
          .append("%.2f\t%.2f\t%.1f\t%.1f\t%d".formatted(mean, slowest / 1e6, slowAt, shooting, clock)).append('\t').append(all ? "ok" : "missing").append('\n');
      if (at % 60 == 59) Probe.log("album " + (at + 1) + "/" + pages.size());
      at++;
      clock = 0;
    }
  }

  static final StringBuilder placed = new StringBuilder();

  static void aim(Minecraft m, Vec3 at, double aside) {
    Vec3 to = at.subtract(m.player.getEyePosition());
    double flat = Math.hypot(to.x, to.z);
    if (flat <= 1.2) return;
    m.player.setYRot((float) (Math.toDegrees(Math.atan2(-to.x, to.z)) + aside));
    m.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, flat)));
  }

  /** From behind the place of the last dash: what opens there lies between this eye and the caster. */
  static void stay(Minecraft m, Page q) {
    Vec3 p = left == null ? new Vec3(34.5, 154.01, 25.5 - Math.min(17, q.away)) : left;
    double way = left == null || m.player.getZ() > p.z ? 1 : -1, near = q.code.substring(q.code.lastIndexOf('4', q.code.length() - 2) + 1).contains("6") ? 1 : .68;
    Vec3 from = new Vec3(p.x - 5.2 * way * near, 154.01 + .8 + 3.8 * near, p.z - 6.4 * way * near), to = new Vec3(p.x, 154.01 + 1.5, p.z + 3.2 * way * near).subtract(from);
    m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    Probe.eye = new double[] {from.x, from.y, from.z, Math.toDegrees(Math.atan2(-to.x, to.z)), -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)))};
  }

  static double hurt() {
    double all = 0;
    for (var b : Probe.targets) all += 1024 - b.getHealth();
    return all;
  }

  /** Called with every packet of spell objects. */
  static void cues(MageNet.Frame frame) {
    if (at < 0 && Live.reel != null)
      for (var g : frame.list()) {
        int n = g.stage() + 1;
        if (g.kind() < 11 || g.kind() > 16 || n <= Live.heard || n > Live.spoken.length() || g.line() != Grimoire.index(Live.spoken.substring(0, n))) continue;
        Live.heard = n;
        Probe.log("page %s step %d %.4f".formatted(Live.spoken, n, (System.nanoTime() - Live.began) / 1e9));
      }
    if (at < 0 || at >= pages.size() || castAt == 0) return;
    String code = pages.get(at).code;
    for (var g : frame.list()) {
      if (g.kind() == 28) links++;
      if (g.kind() < 11 || g.kind() > 16) continue;
      int n = g.stage() + 1;
      spoken.add(g.line());
      if (n > code.length() || g.line() != Grimoire.index(code.substring(0, n)) || g.kind() != 10 + code.charAt(n - 1) - '0') wrong++;
      if (n > reached) {
        reached = n;
        if (code.charAt(n - 1) == '4' && n > 1 && n < code.length() && !trod.isEmpty()) left = trod.peekFirst();
        bornAt = System.nanoTime();
        if (Live.reel != null) Probe.log("page %s step %d %.4f".formatted(code, n, (bornAt - Live.began) / 1e9));
      }
    }
  }

  static void frame(GameRenderer r) {
    long now = System.nanoTime();
    if (at < 0 || at >= pages.size() || castAt == 0) {
      previous = now;
      return;
    }
    if (previous != 0 && now - previous < 1_000_000_000L) {
      rate += (now - previous) / 1e6;
      count++;
      if (now - previous > slowest) {
        slowest = now - previous;
        slowAt = (now - castAt) / 5e7;
      }
    }
    previous = now;
    Page q = pages.get(at);
    double cast = (now - castAt) / 5e7, born = bornAt == 0 ? -1 : (now - bornAt) / 5e7;
    boolean last = reached == q.code.length();
    for (int i = 0; i < taken.length; i++) {
      if (taken[i]) continue;
      String w = q.when[i];
      double v = Double.parseDouble(w.substring(1));
      boolean go = switch (w.charAt(0)) {
        case 'c' -> cast >= v;
        case 'p' -> last && born >= v * 14.5;
        default -> last && born >= v;
      };
      if (!go) continue;
      taken[i] = true;
      if (Live.reel != null) break; // the film is the picture
      long t0 = System.nanoTime();
      shoot(r, q.code + "_" + i);
      var look = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera();
      placed.append(q.code).append('\t').append(w).append('\t').append(genesis.Bench.bodies(new Vec3(look.forwardVector().x(), look.forwardVector().y(), look.forwardVector().z()))).append('\n');
      shooting = Math.max(shooting, (System.nanoTime() - t0) / 1e6);
      break;
    }
  }

  static void shoot(GameRenderer r, String name) {
    var target = r.mainRenderTarget();
    int oldRead = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), oldDraw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), oldTex = glGetInteger(GL_TEXTURE_BINDING_2D);
    boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
    if (fbo == 0) {
      fbo = glGenFramebuffers();
      read = glGenFramebuffers();
      tex = glGenTextures();
      glBindTexture(GL_TEXTURE_2D, tex);
      glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, 0L);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
      glBindTexture(GL_TEXTURE_2D, oldTex);
      glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo);
      glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
      pixels = org.lwjgl.BufferUtils.createByteBuffer(width * height * 4);
    }
    if (scissor) glDisable(GL_SCISSOR_TEST);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
    glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ((GlTexture) target.getColorTexture()).glId(), 0);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo);
    glBlitFramebuffer(0, 0, target.width, target.height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_LINEAR);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo);
    pixels.clear();
    glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, oldRead);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, oldDraw);
    if (scissor) glEnable(GL_SCISSOR_TEST);
    shots++;
    try (var file = FileChannel.open(out.resolve(name + ".rgba"), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
      while (pixels.hasRemaining()) file.write(pixels);
    } catch (Exception e) {
      Probe.log("album error " + e);
    }
  }
}
