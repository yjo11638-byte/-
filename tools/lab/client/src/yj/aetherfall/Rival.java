package yj.aetherfall;

import java.lang.reflect.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * What the sword master or the lancer of the same game deals to one enemy that stands still in the best place for
 * them. Every tick the server gets the request that a player without any delay would send, so nobody does better.
 * With distance 0 the enemy keeps its own mind and armour, and the player runs after it.
 */
final class Rival {
  /** @param arts which of the three skills are used, one bit for each. @param gate share of the mana at which the aura is lit */
  record Trial(int level, int armor, double distance, int arts, double gate) {}

  static final Deque<Trial> plan = new ArrayDeque<>();
  static final Map<String, Member> known = new HashMap<>();
  static final int[] COST = {14, 24, 32};
  static String job;
  static Trial now;
  static int age, length;
  static double hurt;
  static final StringBuilder marks = new StringBuilder(); // damage per second up to 15, 30, 60, 120 seconds
  static boolean hooked;

  static void start(String which, int ticks, List<Trial> trials) {
    if (!hooked) ServerTickEvents.START_SERVER_TICK.register(Rival::tick);
    hooked = true;
    known.clear();
    plan.clear();
    plan.addAll(trials);
    length = ticks;
    now = null;
    job = which;
  }

  static Object get(Object o, String f) throws Exception {
    var x = (Field) known.get(o.getClass() + f);
    if (x == null) {
      x = o.getClass().getDeclaredField(f);
      x.setAccessible(true);
      known.put(o.getClass() + f, x);
    }
    return x.get(o);
  }

  static void set(Object o, String f, Object v) throws Exception {
    get(o, f);
    ((Field) known.get(o.getClass() + f)).set(o, v);
  }

  static Object call(Object o, String name, Object... a) throws Exception {
    var type = o == null ? Class.forName(job + ".Order") : o.getClass();
    var m = (Method) known.get(type + name + a.length);
    if (m == null) {
      m = Arrays.stream(type.getDeclaredMethods()).filter(x -> x.getName().equals(name) && x.getParameterCount() == a.length).findFirst().orElseThrow(() -> new NoSuchMethodException(name));
      m.setAccessible(true);
      known.put(type + name + a.length, m);
    }
    return m.invoke(o, a);
  }

  static float chain(int step) throws Exception {
    var f = Class.forName(job + ".Art").getDeclaredField("CUTS");
    f.setAccessible(true);
    return (float) call(((Object[]) f.get(null))[step], "chain");
  }

  static void tick(MinecraftServer server) {
    if (job == null || server.getPlayerList().getPlayers().isEmpty()) return;
    try {
      var p = server.getPlayerList().getPlayers().get(0);
      var s = call(null, "state", server);
      var k = call(null, "knight", s, p);
      var mob = Probe.targets.get(0);
      if (now == null) {
        now = plan.poll();
        if (now == null) {
          Probe.log("RIVAL done");
          job = null;
          var m = net.minecraft.client.Minecraft.getInstance();
          m.execute(m::stop);
          return;
        }
        Probe.cmd(p, job + " level " + now.level);
        set(k, "aura", 0);
        set(k, "step", 0);
        Arrays.fill((long[]) get(k, "ready"), 0);
        if (now.distance > 0) mob.getAttribute(Attributes.ARMOR).setBaseValue(now.armor);
        age = -20;
        return;
      }
      if (now.distance > 0) {
        mob.teleportTo(p.getX(), p.getY(), p.getZ() + now.distance);
        mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
      }
      if (age > 0) hurt += mob.getMaxHealth() - mob.getHealth();
      else hurt = 0;
      mob.setHealth(mob.getMaxHealth());
      if (++age <= 0) return;
      if (age == 1) marks.setLength(0);
      for (int t : new int[]{300, 600, 1000, 1200, 2400}) if (age == t + 1) marks.append(" %ds=%.1f".formatted(t / 20, hurt * 20 / t));
      if (now.distance == 0) p.setHealth(p.getMaxHealth());
      if (age > length) {
        Probe.log("RIVAL %s level=%d armor=%d distance=%.1f arts=%d gate=%.1f dps%s".formatted(job, now.level, now.armor, now.distance, now.arts, now.gate, marks));
        now = null;
        return;
      }
      fight(s, k, p);
    } catch (Exception e) {
      Probe.log("rival error " + e + " " + e.getCause());
      job = null;
    }
  }

  /** Runs after the enemy, on the side of the player. */
  static void chase(net.minecraft.client.Minecraft m) {
    var it = now;
    if (job == null || it == null || it.distance > 0 || Probe.targets.isEmpty()) return;
    var mob = Probe.targets.get(0);
    double far = Math.hypot(mob.getX() - m.player.getX(), mob.getZ() - m.player.getZ()) - mob.getBbWidth() / 2;
    m.options.keyUp.setDown(far > (job.equals("lancer") ? 3.2 : 1.8));
    m.options.keySprint.setDown(far > 4);
    m.options.keyJump.setDown(m.player.horizontalCollision);
  }

  static void fight(Object s, Object k, ServerPlayer p) throws Exception {
    boolean lance = job.equals("lancer");
    long time = (long) get(s, "time");
    int step = (int) get(k, "step"), aura = (int) get(k, "aura"), rank = (int) call(k, "rank");
    double mana = (double) get(k, "mp");
    if (lance && (long) get(k, "charge") >= 0) {
      if (time - (long) get(k, "charge") >= 40) {
        set(k, "charge", -1L);
        call(null, "skill", s, k, p, 1, 1.0);
      }
      return;
    }
    if ((boolean) call(k, "busy")) return;
    boolean free = step == 0 || (int) get(k, "age") * .05f >= chain(step) - .06f;
    if (rank >= 2 && aura == 0 && mana >= Math.max(10, now.gate * (100 + 10 * now.level))) {
      if (free) call(null, "aura", s, k, p);
      return;
    }
    if (rank >= 2) {
      long[] ready = (long[]) get(k, "ready");
      for (int id = 0; id < 3; id++) {
        if ((now.arts >> id & 1) == 0 || time < ready[id] || !lance && mana < COST[id]) continue;
        if (step != 0) return; // the last cut has to come to its end before
        if (!lance) call(null, "skill", s, k, p, id);
        else if (id == 1) set(k, "charge", time);
        else call(null, "skill", s, k, p, id, 1.0);
        return;
      }
    }
    if (free) call(null, "swing", s, k, p);
  }
}
