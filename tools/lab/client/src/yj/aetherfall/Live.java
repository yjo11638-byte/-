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
  static Tally tally;
  /** A hand that is not a machine: it is behind by LAG ticks and wanders by SWAY degrees. */
  static double sway;
  static int lag;
  static net.minecraft.world.entity.Mob eyed;
  static final ArrayDeque<net.minecraft.world.phys.Vec3> trail = new ArrayDeque<>();
  static int enough;
  static String spoken = "";
  static int heard;
  static Reel reel;
  static Negative negative;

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
  /** Casts what the key K shows and nothing else, with half a second to read it. The enemies never run out. */
  static boolean obey;
  /** The enemies have a mind of their own. The mage holds S for every dash. */
  static boolean wild;
  /** How far away they may be before the next dash leads towards them. */
  static double wise = 1000;
  /** The tick in which the ultimate strikes, once it has been cast. */
  static int since, waited, back, strikes;
  static String said = "";
  static final List<String> fired = new ArrayList<>();
  static final Map<UUID, Double> hurt = new java.util.concurrent.ConcurrentHashMap<>();
  /** Enemies counted tick by tick: all of them, those that could strike, those that were held. */
  static volatile int seen, near, held;

  static void obey(Minecraft m) {
    if (!obey) return;
    if (back > 0 && --back == 0) { m.options.keyDown.setDown(false); m.options.keyUp.setDown(false); }
    boolean counts = since > 0 && (!said.equals("7") || strikes > Probe.tick);
    if (strikes > 0 && strikes == Probe.tick) Probe.log("STRIKE %d up to the strike: strike=%.0f%% held=%.0f%%".formatted(Spells.way + 1, 100. * near / Math.max(1, seen), 100. * held / Math.max(1, seen)));
    Probe.run(m, p -> {
      var f = Mage.world(p).w;
      double dx = 34.5 - p.getX(), dz = 12.5 - p.getZ();
      // Back to the middle of the floor, all of them by the same way.
      boolean home = wild && dx * dx + dz * dz > 200 && f.casts.isEmpty() && f.fields.isEmpty() && f.shots.isEmpty() && !genesis.Authority.busy(p);
      if (home) p.teleportTo(p.getX() + dx, p.getY(), p.getZ() + dz);
      for (var mob : Probe.targets) {
        if (!mob.isAlive()) continue;
        if (home) mob.teleportTo(mob.getX() + dx, mob.getY(), mob.getZ() + dz);
        if (frail == 0 && mob.getHealth() < mob.getMaxHealth()) {
          life.put(mob.getUUID(), mob.getMaxHealth());
          if (tally != null) loss += mob.getMaxHealth() - mob.getHealth();
          hurt.merge(mob.getUUID(), (double) mob.getMaxHealth() - mob.getHealth(), Double::sum);
          mob.setHealth(mob.getMaxHealth());
        }
        if (!counts) continue;
        seen++;
        var c = mob.getBoundingBox().getCenter();
        boolean still = f.frozen.containsKey(mob.getUUID());
        if (!still && Math.hypot(c.x - p.getX(), c.z - p.getZ()) < mob.getBbWidth() / 2 + 2.4) near++;
        if (still || f.fields.stream().anyMatch(x -> x.kind == 2 && x.active() && x.p.distanceTo(c) <= Fusion.fieldRadius(f, x))) held++;
      }
    });
    if (Spells.suggest.isEmpty()) return;
    if (since == 0) since = Probe.tick;
    if (!Spells.suggest.equals(said)) {
      said = Spells.suggest;
      waited = 0;
      if (said.equals("7")) Probe.log("RESULT %d %s t=%.1f hurt=%.0f strike=%.0f%% held=%.0f%% cast=%s".formatted(Spells.way + 1, Combo.WAYS[Spells.way].name(), (Probe.tick - since) / 20.,
          hurt.values().stream().mapToDouble(x -> x).sum(), 100. * near / Math.max(1, seen), 100. * held / Math.max(1, seen),
          fired.stream().map(c -> Spells.used.get(Grimoire.index(c)) ? c : "(" + c + ")").toList()));
    }
    if (Spells.due > 0 || genesis.Rite.veil()) return;
    waited++;
    if (waited == 5 && wild && said.contains("4")) {
      // The key first, as a hand does it. Away from them, but towards them when they are far: the points of haste would lead out of reach.
      double far = Probe.targets.stream().filter(x -> x.isAlive()).mapToDouble(x -> x.distanceTo(m.player)).min().orElse(0);
      (far > wise ? m.options.keyUp : m.options.keyDown).setDown(true);
      back = 8 * said.length() + 12;
    }
    if (waited < 11) return;
    waited = 0;
    Probe.log("COMBO t=%.1f %s points=%d mana=%.0f surge=%d at=%.0f,%.0f,%.0f behind=[%s]".formatted((Probe.tick - since) / 20., said, Spells.charge, Spells.mana, Spells.surge,
        m.player.getX() - 34.5, m.player.getY() - 154, m.player.getZ() - 12.5, Spells.behind));
    if (!fired.contains(said)) fired.add(said);
    if (said.equals("7") && strikes == 0) strikes = Probe.tick + 220;
    Spells.send(said);
  }

  static int gap;

  /** Enemies with ordinary health that come back when they have fallen, for a fight as it is in a world. */
  static int frail, fallen;
  static double hits, loss, waste;
  static final Map<UUID, Float> life = new HashMap<>();

  /** Another one of the same kind somewhere around the mage. */
  static net.minecraft.world.entity.Mob walker(net.minecraft.server.level.ServerPlayer p, double x, double z) {
    var e = net.minecraft.world.entity.EntityTypes.HUSK.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
    e.setPersistenceRequired();
    e.addTag("afLab");
    e.addTag("afSeen");
    double y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    e.setPos(x, Math.min(y, 160), z);
    e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(frail > 0 ? frail : 1024);
    e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(64);
    e.setHealth(frail > 0 ? frail : 1024);
    p.level().addFreshEntity(e);
    e.setTarget(p);
    return e;
  }

  static void count(Minecraft m) {
    if (tally == null || ArcaneWorld.witness == null) return;
    Probe.run(m, p -> {
      for (int k = 0; k < Probe.targets.size(); k++) {
        var mob = Probe.targets.get(k);
        float was = life.getOrDefault(mob.getUUID(), mob.getMaxHealth()), is = mob.isAlive() ? mob.getHealth() : 0;
        if (is < was) loss += was - is;
        life.put(mob.getUUID(), is);
        if (frail > 0 && !mob.isAlive()) {
          fallen++;
          life.remove(mob.getUUID());
          double a = p.getRandom().nextDouble() * Math.PI * 2, r = 11 + 5 * p.getRandom().nextDouble();
          Probe.targets.set(k, walker(p, p.getX() + r * Math.cos(a), p.getZ() + r * Math.sin(a)));
        }
      }
    });
  }

  static void step(Minecraft m) {
    Rival.chase(m);
    obey(m);
    count(m);
    if (gap > 0 && --gap >= 0) java.util.concurrent.CompletableFuture.runAsync(() -> m.execute(() -> {
      Spells.charge = 0;
      Spells.suggest = "7";
      Spells.due = 0;
      if (gap == 0) Probe.log("gap over, shown=" + Spells.tips);
    }));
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
        // The nearest one, but not another one with every step.
        if (sway > 0) {
          var from = m.player.position();
          for (var e : Probe.targets) if (e.isAlive() && (!boss.isAlive() || e.position().distanceTo(from) + (e == eyed ? 0 : 1.5) < boss.position().distanceTo(from))) boss = e;
          eyed = boss;
        }
        if (boss.isAlive()) {
          trail.addLast(boss.getBoundingBox().getCenter());
          while (trail.size() > lag + 1) trail.removeFirst();
          Album.aim(m, trail.getFirst(), sway * (Math.sin(Probe.tick * .137) + .6 * Math.sin(Probe.tick * .061 + 2)));
          m.player.setXRot((float) (m.player.getXRot() + .5 * sway * Math.sin(Probe.tick * .093 + 1)));
        }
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
      case "pic" -> picture=w[1];
      case "warden" -> Probe.run(m,p->{
        for(var old:Probe.targets) old.discard();
        Probe.targets.clear();
        var mob=net.minecraft.world.entity.EntityTypes.WARDEN.create(p.level(),net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        mob.setNoAi(true); mob.setPersistenceRequired(); mob.addTag("afLab");
        mob.setPos(34.5+Double.parseDouble(w[1]),154,12.5+Double.parseDouble(w[2]));
        p.level().addFreshEntity(mob);Probe.targets.add(mob);
        Probe.log("WARDEN "+mob.getHealth()+" box="+mob.getBoundingBox());
      });
      case "weather" -> Probe.run(m,p->Probe.log("Weather rain="+p.level().getRainLevel(1)+" thunder="+p.level().getThunderLevel(1)+" outside="+p.level().isRainingAt(p.blockPosition())));
      case "check" -> Probe.run(m,p->{
        var disp=p.level().getServer().getCommands().getDispatcher();
        var source=p.createCommandSourceStack();
        var b=Mage.books.get(p.getUUID());
        var root=disp.getRoot();
        Probe.log("CHECK "+rest+" op="+net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).test(source)
           +" genesis="+root.getChild("genesis")+" mage="+root.getChild("mage")+" job="+Combat.score(p,"job"));
        if(root.getChild("genesis")!=null) Probe.log("CHECK subs "+root.getChild("genesis").getChildren());
        Probe.cmd(p,rest);
        Probe.log("RESULT "+b.charge+" points="+b.growth.free+" power="+b.growth.power);
      });
      case "page" -> {
        Probe.log("SCREEN "+m.gui.screen());
        if(m.gui.screen() instanceof StatBook book){
          if(rest.equals("invest"))book.send("invest power 10");
          if(rest.equals("close"))book.onClose();
        }
      }
      case "menu" -> Spells.send("M");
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
      case "tips" -> Spells.tips = w[1].equals("on");
      case "obey" -> { obey = w[1].equals("on"); since = seen = near = held = strikes = 0; said = ""; hurt.clear(); fired.clear(); }
      case "wise" -> wise = Double.parseDouble(w[1]); // wise BLOCKS   towards them when they are farther than that
      case "away" -> wild = w[1].equals("on"); // S for every dash, and back to the middle of the floor
      case "gap" -> gap = Integer.parseInt(w[1]); // gap N   for N ticks a few frames are drawn in which the charge is spent and the display is not up to date
      case "combo" -> Spells.choose(Integer.parseInt(w[1]) - 1);
      case "route" -> { // route N CHANTS...   another order for a grown mage, to try it without a new build
        int n = Integer.parseInt(w[1]) - 1;
        var way = Combo.WAYS[n];
        Combo.WAYS[n] = new Combo.Way(way.name(), way.use(), way.route(), String.join(" ", Arrays.copyOfRange(w, 2, w.length)), way.round());
      }
      case "press" -> { // press KEY   a key of the keyboard goes down and up again
        var key = com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(Integer.parseInt(w[1]));
        KeyMapping.set(key, true);
        KeyMapping.click(key);
        KeyMapping.set(key, false);
        Probe.log("press " + w[1] + " active=" + m.isWindowActive() + " list=" + Spells.choosing + " shown=" + Spells.tips + " combo=" + (Spells.way + 1) + " slot=" + m.player.getInventory().getSelectedSlot());
      }
      case "wild" -> Probe.run(m, p -> { // wild N [DISTANCE]   that many husks that walk up to the mage, or stand that far away. They cannot hurt the mage.
        for (var e : Probe.targets) e.discard();
        Probe.targets.clear();
        Probe.cmd(p, "fill -14 153 -36 83 153 61 minecraft:polished_deepslate");
        // Whoever dashes away all the time needs a long floor. Strips, because a part that is not loaded fails.
        for (int k = 0; k < 5; k++) {
          Probe.cmd(p, "fill -46 153 %d 115 153 %d minecraft:polished_deepslate".formatted(-52 - 16 * k, -37 - 16 * k));
          Probe.cmd(p, "fill -46 153 %d 115 153 %d minecraft:polished_deepslate".formatted(62 + 16 * k, 77 + 16 * k));
        }
        Probe.cmd(p, "fill -46 153 -36 -15 153 61 minecraft:polished_deepslate");
        Probe.cmd(p, "fill 84 153 -36 115 153 61 minecraft:polished_deepslate");
        Probe.cmd(p, "effect give @s minecraft:resistance infinite 255 true");
        int n = Integer.parseInt(w[1]);
        for (int k = 0; k < n; k++) {
          var e = net.minecraft.world.entity.EntityTypes.HUSK.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
          e.setPersistenceRequired();
          e.addTag("afLab");
          e.addTag("afSeen"); // otherwise the data pack takes it for a minion, which gives no points
          e.setNoAi(w.length > 2);
          e.setPos(34.5 + 1.8 * ((k + 2) % 5 - 2), 154, 12.5 + (w.length > 2 ? Double.parseDouble(w[2]) : 11) + 1.9 * (k / 5));
          e.setYRot(180);
          e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
          e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(64);
          e.setHealth(1024);
          p.level().addFreshEntity(e);
          Probe.targets.add(e);
        }
        wild = w.length < 3;
      });
      case "frail" -> frail = Integer.parseInt(w[1]); // frail HEALTH   the next wild ones have so much and come back
      case "crowd" -> Probe.run(m, p -> { // crowd N   that many walkers around the mage, on whatever ground there is
        for (var e : Probe.targets) e.discard();
        Probe.targets.clear();
        Probe.cmd(p, "effect give @s minecraft:resistance infinite 255 true");
        for (int k = 0; k < Integer.parseInt(w[1]); k++) {
          double a = k * 2.39996, r = 9 + k % 4 * 2;
          Probe.targets.add(walker(p, p.getX() + r * Math.cos(a), p.getZ() + r * Math.sin(a)));
        }
      });
      case "hills" -> Probe.run(m, p -> { // hills [flat]   steps of one block, as in a meadow
        boolean flat = w.length > 1;
        for (int x = -10; x <= 80; x++) for (int z = -32; z <= 57; z++) {
          double h = 1.5 * Math.sin(x * .33 + 1) + 1.3 * Math.sin(z * .29) + 1.1 * Math.sin((x + z) * .21 + 2) + .4;
          int top = flat ? 0 : (int) Math.max(0, Math.min(4, Math.round(h)));
          for (int y = 1; y <= 9; y++) p.level().setBlock(new net.minecraft.core.BlockPos(x, 153 + y, z), (y <= top ? net.minecraft.world.level.block.Blocks.MOSS_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
          p.level().setBlock(new net.minecraft.core.BlockPos(x, 153, z), net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState(), 2);
        }
        if (!flat) p.teleportTo(p.getX(), 160, p.getZ());
      });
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
        for (var b : Probe.targets) if (b.getMaxHealth() < 1024) {
          b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
          b.setHealth(1024);
        }
        for (var b : Probe.targets) Probe.log("boss " + b.getName().getString() + " " + b.getHealth() + "/" + b.getMaxHealth());
      });
      case "follow" -> { follow = w[1].equals("on"); sway = w.length > 2 ? Double.parseDouble(w[2]) : 0; lag = w.length > 3 ? Integer.parseInt(w[3]) : 0; trail.clear(); }
      case "tally" -> { // tally on|TITLE   counts what the shots strike, and prints it
        if (rest.equals("on")) { life.clear(); loss = fallen = 0; began = System.nanoTime(); since = Probe.tick; ArcaneWorld.witness = tally = new Tally(); }
        else { ArcaneWorld.witness = null; double sec = (Probe.tick - since) / 20.; Probe.log("TALLY %s | damage/s=%.1f fallen=%d in %.0f s".formatted(rest, loss / sec, fallen, sec)); for (String s : tally.text().split("\n")) Probe.log("TALLY " + rest + " | " + s.stripTrailing()); }
      }
      case "rival" -> { // rival swordmaster|lancer TICKS LEVELS ARMORS DISTANCES ARTS GATES   lists with commas, every case is measured
        var list = new ArrayList<Rival.Trial>();
        for (String l : w[3].split(",")) for (String a : w[4].split(",")) for (String d : w[5].split(",")) for (String t : w[6].split(",")) for (String g : w[7].split(","))
          list.add(new Rival.Trial(Integer.parseInt(l), Integer.parseInt(a), Double.parseDouble(d), Integer.parseInt(t), Double.parseDouble(g)));
        Probe.run(m, p -> Rival.start(w[1], Integer.parseInt(w[2]), list));
      }
      case "mark" -> Probe.log("TALLY mark | %.0fs=%.1f".formatted((Probe.tick - since) / 20., loss * 20 / (Probe.tick - since))); // damage per second so far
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
      case "close" -> m.gui.setScreen(null);
      case "friend" -> Probe.run(m, p -> { // friend DAMAGE   another player strikes every enemy, in the way the sword and the lance do
        var f = net.fabricmc.fabric.api.entity.FakePlayer.get(p.level());
        var world = Mage.world(p).w;
        for (var e : Probe.targets) if (e.isAlive()) {
          float was = e.getHealth();
          boolean struck = e.hurtServer(p.level(), p.level().damageSources().playerAttack(f), Float.parseFloat(w[1]));
          var wound = world.wounds.get(e.getUUID());
          var hole = world.abyss.get(e.getUUID());
          Probe.log("FRIEND %s struck=%s lost=%.3f factor=%.2f clock=%s hole=%s left=%.3f".formatted(w[1], struck, was - e.getHealth(), world.frailty(e.getUUID()), wound == null ? "-" : "%.3f".formatted(wound.lost), hole == null ? "-" : "%.3f of %d".formatted(hole.swallowed, hole.caught.size()), e.getHealth()));
        }
      });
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
      case "negative" -> {
        var target=m.gameRenderer.mainRenderTarget();
        negative=new Negative(w[1], Integer.parseInt(w[2]),target.width,target.height);
        times.clear();
        previous=0;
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
        if(negative!=null){
          Negative n=negative;
          negative=null;
          n.finish();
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

  static String picture;
  static void frame(GameRenderer r) {
    if (picture!=null) {
      Album.width=1280;Album.height=720;Album.out=Path.of(".");
      Album.shoot(r,picture);
      picture=null;
    }
    Album.frame(r);
    long now = System.nanoTime();
    if (previous != 0) times.add((now - previous) / 1e6);
    previous = now;
    if(negative!=null){negative.read(r,now);return;}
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
