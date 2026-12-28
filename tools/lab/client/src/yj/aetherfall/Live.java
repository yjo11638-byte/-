package yj.aetherfall;

import static org.lwjgl.opengl.GL33C.*;

import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;

/** Lab only. Follows the lines of live.txt ("tick command words") and films the result. */
final class Live {
  record Line(int at, String[] word) {}

  static final Path script = Path.of("live.txt");
  static final List<Line> queue = new ArrayList<>();
  static long stamp = -1, began, sum, worst;
  static int start, last, frames;
  static String film;
  static float health;
  static boolean half;
  static ByteBuffer pixels;
  static int fb;
  static final List<Double> times = new ArrayList<>();
  static boolean follow;
  static int enough;
  static String spoken = "";
  static int heard;
  static Reel reel;

  /**
   * A long take: the frames go to ffmpeg on a thread of their own, at a steady rate that follows the clock. A
   * moment the game missed repeats the frame before it, so that picture and recorded sound stay together.
   */
  static final class Reel extends Thread {
    record Shot(ByteBuffer data, int times) {}

    final java.util.concurrent.BlockingQueue<Shot> queue = new java.util.concurrent.LinkedBlockingQueue<>();
    final java.util.concurrent.BlockingQueue<ByteBuffer> spare = new java.util.concurrent.LinkedBlockingQueue<>();
    final Process ffmpeg;
    final int rate, width, height;
    int written, held, deepest;

    Reel(String name, int rate, int width, int height) throws Exception {
      super("reel");
      this.rate = rate;
      this.width = width;
      this.height = height;
      for (int i = 0; i < 24; i++) spare.add(org.lwjgl.BufferUtils.createByteBuffer(width * height * 4));
      Files.createDirectories(Path.of("takes"));
      ffmpeg = new ProcessBuilder("ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pixel_format", "rgba", "-video_size", width + "x" + height, "-framerate", "" + rate, "-i", "pipe:0", "-vf", "vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv444p", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "9", "-threads", "4", "-colorspace", "bt709", "-color_trc", "bt709", "-color_primaries", "bt709", "takes/" + name + ".mkv")
          .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(Path.of("takes", name + ".txt").toFile()).start();
      start();
    }

    @Override public void run() {
      try (var out = java.nio.channels.Channels.newChannel(ffmpeg.getOutputStream())) {
        for (Shot s; (s = queue.take()).data != null; ) {
          for (int i = 0; i < s.times; i++) {
            s.data.rewind();
            while (s.data.hasRemaining()) out.write(s.data);
            written++;
          }
          spare.add(s.data);
        }
      } catch (Exception e) {
        Probe.log("reel error " + e);
      }
    }

    void finish() throws Exception {
      queue.add(new Shot(null, 0));
      join();
      Probe.log("reel frames=" + written + " held=" + held + " deepest queue=" + deepest + " ffmpeg=" + ffmpeg.waitFor());
    }
  }
  static long previous;

  static volatile boolean sustain;
  static int cycleTick = -1;
  static final Set<String> paid=new LinkedHashSet<>();
  static final String[] orders={"1111","3333","1131","3111","1113","1311","1133","3131","3311","3313","1331","1333","3331","1313","3113","3133","111","113","311","131","333","133","331","313","11","33","13","31","1","3"};
  static void step(Minecraft m) {
    if (sustain) Probe.run(m,p->{
      var b=Mage.books.get(p.getUUID());
      var f=Mage.world(p);
      for(var mob:Probe.targets) if(mob.isAlive()) {
        mob.setHealth(1024);
        mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
      }
      if(b.surge<=0 || genesis.Authority.busy(p))return;
      if(cycleTick<0)cycleTick=Mage.ticks;
      int elapsed=Mage.ticks-cycleTick;
      if (b.charge==50 && b.ultimateCd==0) {
        Probe.log("SUSTAIN before recast t="+elapsed+" charge="+b.charge+" mana="+b.mana+" overload="+b.surge+" paid="+paid);
        if(Mage.ultimate(p)==1)sustain=false;
        return;
      }
      if(elapsed%6!=0)return;
      for(String code:orders) {
        if(paid.contains(code))continue;
        if(!b.reject(Mage.rules.new Plan(code),(int)f.w.casts.stream().filter(q->!q.echo && q.plan.n>1).count()).isEmpty())continue;
        int ticket=b.serial;
        Mage.input(p,code);
        if(ticket!=b.serial){
          paid.add(code);
          Probe.log("SUSTAIN t="+elapsed+" cast="+code+" charge="+b.charge+" mana="+Math.round(b.mana));
        }
        break;
      }
    });
    try {
      if (follow && !Probe.targets.isEmpty()) {
        var boss = Probe.targets.get(0);
        if (boss.isAlive()) Album.aim(m, boss.getBoundingBox().getCenter(), 0);
        if (reel != null && boss.getHealth() != health) Probe.log("health %.1f at %.4f".formatted(health = boss.getHealth(), (System.nanoTime() - began) / 1e9));
      }
      if (Album.running()) {
        Album.step(m);
        return;
      }
      if (Files.exists(script)) {
        long now = Files.getLastModifiedTime(script).toMillis();
        if (now != stamp) {
          stamp = now;
          queue.clear();
          for (String s : Files.readAllLines(script)) {
            String[] w = s.trim().split("\\s+");
            if (w.length > 1 && !w[0].startsWith("#")) queue.add(new Line(Integer.parseInt(w[0]), Arrays.copyOfRange(w, 1, w.length)));
          }
          start = Probe.tick;
          Probe.log("live script " + queue.size() + " lines");
        }
      }
      for (Iterator<Line> it = queue.iterator(); it.hasNext(); ) {
        Line l = it.next();
        if (l.at > Probe.tick - start) continue;
        it.remove();
        act(m, l.word);
      }
    } catch (Exception e) {
      Probe.log("live error " + e);
    }
  }

  static void act(Minecraft m, String[] w) throws Exception {
    String rest = String.join(" ", Arrays.copyOfRange(w, 1, w.length));
    switch (w[0]) {
      case "reload" -> Probe.log(genesis.Bench.reload(Path.of(rest)));
      case "state" -> {
        Probe.log(genesis.Bench.state());
        Probe.stats(m);
      }
      case "cast" -> {
        Spells.send(w[1]);
        spoken = w[1];
        heard = 0;
        if (reel != null) Probe.log("page %s cast %.4f".formatted(spoken, (System.nanoTime() - began) / 1e9));
      }
      case "album" -> Album.open(w);
      case "sustain" -> sustain=true;
      case "mode" -> {
        if (!Spells.mode) Spells.send("T");
      }
      case "reset" -> Probe.run(m, p -> Probe.reset(p, w.length > 1 ? Integer.parseInt(w[1]) : 0));
      case "arena" -> Probe.run(m, p -> {
        Probe.targets.clear();
        Probe.setup(p);
        Probe.reset(p, 0);
      });
      case "ready" -> Probe.run(m, p -> {
        var b = Mage.books.get(p.getUUID());
        Arrays.fill(b.cd, 0);
        b.mana = b.capacity();
        b.lock = 0;
      });
      case "points" -> Probe.run(m, p -> { // points STAT N STAT N ...   the mage's own points, the other tracks back to nothing
        var g = Mage.books.get(p.getUUID()).growth;
        g.refund();
        g.free = java.math.BigInteger.ZERO;
        g.stored = 0;
        for (int i = 1; i + 1 < w.length; i += 2) {
          var n = new java.math.BigInteger(w[i + 1]);
          g.free = g.free.add(n);
          g.invest(Growth.Stat.valueOf(w[i]), n);
        }
        Mage.world(p).impact.clear(p.getUUID());
        Mage.status(p, "", "", true);
      });
      case "seal" -> Probe.run(m, p -> { // seal ABC [gold]   what comes out of the marks of these three spells, at the first target
        var e = Probe.targets.get(0);
        int mask = 0;
        for (char c : w[1].toCharArray()) mask |= 1 << c - '1';
        Mage.world(p).effect(new ArcaneWorld.Flash(33, e.getBoundingBox().getCenter(), new net.minecraft.world.phys.Vec3(e.getBbWidth(), e.getBbHeight(), 0), 2, mask,
            w[1].charAt(0) - '0' | w[1].charAt(2) - '0' << 3, w.length > 2 ? 2048 : 0));
        Probe.log("page %s cast %.4f".formatted(w[1], (System.nanoTime() - began) / 1e9));
      });
      case "surge" -> Probe.run(m, p -> { // surge TICKS   the state after the ultimate, 0 ends it
        Mage.books.get(p.getUUID()).surge = Integer.parseInt(w[1]);
        Mage.status(p, "", "", true);
      });
      case "hp" -> Probe.run(m, p -> { // every enemy that is alive
        var line = new StringBuilder("hp");
        for (var e : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) line.append(" %s@%.0f,%.0f=%.1f".formatted(e.getType().toShortString(), e.getX(), e.getZ(), e.getHealth()));
        Probe.log(line + " stored=" + Mage.books.get(p.getUUID()).growth.stored);
      });
      case "grow" -> Probe.run(m, p -> grow(p, Integer.parseInt(w[1])));
      case "boss" -> Probe.run(m, p -> { // boss NUMBER   a real boss of the mod, with its own mind
        for (var b : Probe.targets) b.discard();
        Probe.targets.clear();
        Probe.cmd(p, "execute positioned 34.5 154 " + (w.length > 2 ? w[2] : "24.5") + " run function aetherfall:boss/spawn" + w[1]);
        Probe.targets.addAll(p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(48), b -> b.entityTags().contains("afBoss")));
        for (var b : Probe.targets) Probe.log("boss " + b.getName().getString() + " " + b.getHealth() + "/" + b.getMaxHealth());
      });
      case "follow" -> follow = w[1].equals("on");
      case "cmd" -> Probe.run(m, p -> Probe.cmd(p, rest));
      case "camera" -> m.options.setCameraType(w[1].equals("back") ? CameraType.THIRD_PERSON_BACK : w[1].equals("front") ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
      case "look" -> {
        m.player.setYRot(Float.parseFloat(w[1]));
        m.player.setXRot(Float.parseFloat(w[2]));
      }
      case "hud" -> {
        if (m.gui.hud.isHidden() != w[1].equals("off")) m.gui.hud.toggle();
      }
      case "guide" -> {
        Journal page = new Journal();
        page.job = 2;
        m.gui.setScreen(page);
      }
      case "soft" -> Spells.soft = w[1].equals("on");
      case "film" -> {
        film = w[1];
        half = w.length > 2 && w[2].equals("half");
        enough = w.length > 3 ? Integer.parseInt(w[3]) : 0; // the script waits while a page is open, so the film ends by itself
        began = System.nanoTime();
        last = -1;
        frames = 0;
        times.clear();
        previous = 0;
        Path dir = Path.of("takes", film);
        if (Files.isDirectory(dir)) try (var s = Files.list(dir)) {
          for (Path f : s.toList()) Files.delete(f);
        }
        Files.createDirectories(dir);
      }
      case "reel" -> { // reel NAME RATE   a long take in one file, see Reel
        var target = m.gameRenderer.mainRenderTarget();
        reel = new Reel(w[1], Integer.parseInt(w[2]), target.width, target.height);
        times.clear();
        previous = 0;
        last = -1;
        began = System.nanoTime();
      }
      case "bench" -> {
        times.clear();
        previous = System.nanoTime();
      }
      case "cut" -> {
        var t = new ArrayList<>(times);
        Collections.sort(t);
        double all = t.stream().mapToDouble(v -> v).sum();
        Probe.log("cut " + film + " frames=" + frames + (t.isEmpty() ? "" : " fps=" + 1000 * t.size() / all + " p95=" + t.get((int) (t.size() * .95)) + " max=" + t.getLast()));
        film = null;
        times.clear();
        if (reel != null) {
          Reel r = reel;
          reel = null;
          r.finish();
        }
      }
      case "quit" -> {
        Probe.done = true;
        m.stop();
      }
      case "upload" -> Upload.run(w[1].equals("new"), Integer.parseInt(w[2]));
      case "end" -> Probe.log("scene end");
      default -> Probe.log("unknown " + w[0]);
    }
  }

  /** A mage of this level with the usual points and weapon, as in the measurements. */
  static void grow(net.minecraft.server.level.ServerPlayer p, int lv) {
    int points = 5 * (lv - 1), tier = lv >= 10 ? 3 : lv >= 5 ? 2 : 1;
    for (String k : List.of("int", "wis", "dex", "luk", "vit", "str")) {
      int n = Math.min(10, points);
      points -= n;
      Combat.score(p, k, n);
    }
    Combat.score(p, "lv", lv);
    Combat.score(p, "job", 2);
    Combat.score(p, "rank2", tier);
    Combat.score(p, "book", 1);
    Combat.score(p, "equip", 0);
    int max = 100 + 5 * Combat.score(p, "vit");
    Combat.score(p, "max", max);
    Combat.score(p, "mp", max);
    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Armory.weapon(2, tier)));
    var b = Mage.books.computeIfAbsent(p.getUUID(), u -> Mage.rules.new Book());
    Arrays.fill(b.cd, 0);
    b.mana = 100;
    b.lock = 0;
  }

  static void frame(GameRenderer r) {
    Album.frame(r);
    long now = System.nanoTime();
    if (previous != 0) times.add((now - previous) / 1e6);
    previous = now;
    if (reel != null) {
      int n = (int) ((now - began) * reel.rate / 1_000_000_000L);
      if (n == last) return;
      ByteBuffer b = reel.spare.poll();
      if (b == null) return; // every buffer waits for ffmpeg: the next frame stands in for this one
      read(r, b);
      reel.held += n - last - 1;
      reel.queue.add(new Reel.Shot(b, n - last));
      reel.deepest = Math.max(reel.deepest, reel.queue.size());
      last = n;
      return;
    }
    if (film == null) return;
    int n = (int) ((now - began) * 60 / 1_000_000_000L);
    if (n == last || half && (n & 1) != 0) return;
    last = n;
    frames++;
    if (enough > 0 && frames > enough) {
      Probe.done = true;
      Minecraft.getInstance().stop();
      return;
    }
    var target = r.mainRenderTarget();
    int w = target.width, h = target.height;
    if (pixels == null || pixels.capacity() != w * h * 4) pixels = org.lwjgl.BufferUtils.createByteBuffer(w * h * 4);
    read(r, pixels);
    try (var out = FileChannel.open(Path.of("takes", film, "%05d.rgba".formatted(n)), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
      while (pixels.hasRemaining()) out.write(pixels);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  static void read(GameRenderer r, ByteBuffer into) {
    var target = r.mainRenderTarget();
    if (fb == 0) fb = glGenFramebuffers();
    int old = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, fb);
    glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ((GlTexture) target.getColorTexture()).glId(), 0);
    into.clear();
    glReadPixels(0, 0, target.width, target.height, GL_RGBA, GL_UNSIGNED_BYTE, into);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, old);
  }
}
