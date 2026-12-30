package yj.aetherfall;

import static java.lang.Math.*;
import static yj.aetherfall.ArcaneWorld.*;
import static yj.aetherfall.MageNet.*;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import yj.aetherfall.ArcaneWorld.*;

/** Collision and transport live here, separate from the deterministic chant state. */
final class Battlefield implements ArcaneWorld.Space {
  static final ResourceKey<DamageType> TYPE =
      ResourceKey.create(Registries.DAMAGE_TYPE, Aetherfall.at("arcane")),
      WOUND = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherfall.at("wound"));
  final ServerLevel level;
  final Impact impact = new Impact(this);
  boolean inBattle(UUID id) {
    return combatUntil.getOrDefault(id,0) > w.now
        || w.casts.stream().anyMatch(c -> c.owner.equals(id))
        || w.echoes.stream().anyMatch(e -> e.parent.owner.equals(id))
        || w.fields.stream().anyMatch(f -> f.c.owner.equals(id));
  }
  final Grimoire g;
  final ArcaneWorld w;
  final ArrayList<Flash> flashes = new ArrayList<>();
  final ArrayList<Glyph> gestures = new ArrayList<>();
  final Set<UUID> viewing = new HashSet<>(), bossPause = new HashSet<>();
  final Map<UUID, Integer> combatUntil = new HashMap<>();
  final Map<UUID, ServerPlayer> heroes = new HashMap<>();
  long sent, bytes, simNanos;
  /** The numbers of bodies lie between those of the far mouths of gates and those of events. */
  static final int BODY = -500000000;
  int eventId = -1000000000;

  Battlefield(ServerLevel l, Grimoire g) {
    level = l;
    this.g = g;
    w = new ArcaneWorld(g, this);
  }

  ServerPlayer player(UUID id) {
    return heroes.get(id);
  }

  public Aim aim(UUID id) {
    ServerPlayer p = player(id);
    Vec3 front = turn(new Vec3(0, 0, 1), -toRadians(p.getYRot()));
    var keys = p.getLastClientInput();
    Vec3 move =
        front
            .scale((keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0))
            .add(side(front).scale((keys.right() ? 1 : 0) - (keys.left() ? 1 : 0)));
    return new Aim(
        p.getEyePosition(),
        p.getLookAngle(),
        move.normalize(),
        p.isPassenger() || p.entityTags().contains("afRooted"));
  }

  public boolean loaded(Vec3 p) {
    return level.isInWorldBounds(BlockPos.containing(p))
        && level.getWorldBorder().isWithinBounds(p)
        && level.getChunkSource().getChunkNow((int) floor(p.x) >> 4, (int) floor(p.z) >> 4) != null;
  }

  boolean loadedBox(AABB box) {
    if (!level.getWorldBorder().isWithinBounds(box)) return false;
    for (int x = (int) floor(box.minX) >> 4; x <= ((int) floor(box.maxX) >> 4); x++)
      for (int z = (int) floor(box.minZ) >> 4; z <= ((int) floor(box.maxZ) >> 4); z++)
        if (level.getChunkSource().getChunkNow(x, z) == null) return false;
    return true;
  }

  public double wall(Vec3 a, Vec3 b) {
    if (!loaded(a)) return 0;
    if (!loadedBox(new AABB(a, b))) {
      int steps = (int) ceil(a.distanceTo(b) * 2);
      for (int n = 1; n <= steps; n++)
        if (!loaded(a.lerp(b, (double) n / steps))) {
          b = a.lerp(b, (n - 1.) / steps);
          var hit =
              level.clip(
                  new ClipContext(
                      a,
                      b,
                      ClipContext.Block.COLLIDER,
                      ClipContext.Fluid.NONE,
                      net.minecraft.world.phys.shapes.CollisionContext.empty()));
          return a.distanceTo(hit.getLocation());
        }
    }
    var h =
        level.clip(
            new ClipContext(
                a,
                b,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
    return h.getType() == HitResult.Type.MISS
        ? Double.POSITIVE_INFINITY
        : a.distanceTo(h.getLocation());
  }

  public Body find(UUID id, Vec3 near) {
    return level.getEntity(id) instanceof LivingEntity m && m.isAlive() && !m.isRemoved() && !m.isInvulnerable()
        ? new Body(id, m.getBoundingBox(), resistance(m), combatant(m)) : null;
  }

  public Vec3 drift(Body b) {
    Entity m = level.getEntity(b.id());
    return m == null ? Vec3.ZERO : new Vec3(m.getX() - m.xo, 0, m.getZ() - m.zo);
  }

  public double life(Cast c, Body b) {
    return level.getEntity(b.id()) instanceof LivingEntity m
        ? (m.getHealth() + m.getAbsorptionAmount()) / max(1e-6, c.spell.scale * w.frailty(b.id())) : 0;
  }

  public boolean burst(Cast c, UUID victim, double lost, int skill) {
    var p = player(c.owner);
    return p != null && level.getEntity(victim) instanceof LivingEntity m && impact.burst(p, m, lost, c.spell, skill);
  }

  public Vec3 sight(UUID id, double range) {
    Aim a = aim(id);
    Vec3 end = a.eye().add(a.look().scale(range));
    double first = min(range, max(0, wall(a.eye(), end) - .08));
    for (Body b : enemies(new AABB(a.eye(), end).inflate(.1))) {
      double t = clip(b.box(), a.eye(), end);
      if (t < first) first = min(first, t + .35);
    }
    return a.eye().add(a.look().scale(first));
  }

  boolean clear(Entity p, AABB box) {
    if (!loadedBox(box)
        || !loaded(box.getBottomCenter())
        || !loaded(box.getCenter().add(0, box.getYsize() * .5, 0))
        || !level.noBlockCollision(p, box)) return false;
    Vec3 floor = box.getBottomCenter().add(0, .05, 0);
    if (!Double.isFinite(wall(floor, new Vec3(floor.x, level.getMinY(), floor.z)))) return false;
    return !level.getBlockState(BlockPos.containing(floor)).liquid()
        && !level
            .getBlockState(BlockPos.containing(floor.add(0, -.1, 0)))
            .is(net.minecraft.world.level.block.Blocks.LAVA);
  }

  public boolean safe(UUID id, Vec3 eye) {
    ServerPlayer p = player(id);
    if (p == null) return false;
    return clear(p, p.getBoundingBox().move(eye.subtract(p.getEyePosition())));
  }

  public Vec3 gatePoint(UUID id, Vec3 eye) {
    ServerPlayer p = player(id);
    if (p == null || !loaded(eye)) return null;
    if (safe(id, eye)) return eye;
    // An aimed point can lie just above the floor. Rebuild the eye anchor on that surface.
    var ray =
        level.clip(
            new ClipContext(
                eye,
                eye.add(0, -p.getEyeHeight() - .02, 0),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                p));
    if (ray.getType() == HitResult.Type.MISS
        || ray.getDirection() != net.minecraft.core.Direction.UP) return null;
    Vec3 above = ray.getLocation().add(0, p.getEyeHeight() + .001, 0);
    if (wall(eye, above) <= eye.distanceTo(above)) return null;
    return safe(id, above) ? above : null;
  }

  public boolean open(Vec3 center, double radius) {
    AABB box = around(center, radius);
    return loadedBox(box)
        && level.noBlockCollision(
            null, new AABB(box.minX, center.y - .15, box.minZ, box.maxX, center.y + .25, box.maxZ));
  }

  public boolean move(UUID id, Vec3 eye, double rot) {
    ServerPlayer p = player(id);
    if (p == null || p.isPassenger() || !safe(id, eye)) return false;
    Vec3 dest = eye.add(0, -p.getEyeHeight(), 0), v = turn(p.getDeltaMovement(), rot);
    double fall = p.fallDistance;
    if (!p.teleportTo(
        level,
        dest.x,
        dest.y,
        dest.z,
        Set.of(),
        p.getYRot() - (float) toDegrees(rot),
        p.getXRot(),
        false)) return false;
    p.fallDistance = fall;
    p.setDeltaMovement(v);
    p.hurtMarked = true;
    return true;
  }

  public boolean busy(UUID owner) {
    var p = player(owner);
    return p != null && genesis.Authority.busy(p);
  }

  public boolean damage(UUID owner, UUID victim, double amount) {
    var book = w.users.get(owner);
    if (book == null) return false;
    var spell = new Impact.Spell(book.power * (1 - g.d("resist.magic")) * book.boost(), book.surge > 0);
    return apply(owner,victim,amount,spell,0);
  }

  public boolean damage(Cast c, UUID victim, double amount, int skills) {
    return !c.dead && apply(c.owner,victim,amount,c.spell,skills);
  }

  private boolean apply(UUID owner, UUID victim, double amount, Impact.Spell spell, int skills) {
    var p = player(owner);
    return p != null && level.getEntity(victim) instanceof LivingEntity target
        && impact.hit(p, target, impact.source(p), amount * spell.scale, spell, skills);
  }

  public void mark(Cast c, UUID victim, int skill) {
    if (!c.dead && c.book.growth.seal > 0 && level.getEntity(victim) instanceof LivingEntity m)
      impact.mark(player(c.owner), m, c.spell, 1 << (skill - 1));
  }

  double resistance(LivingEntity m) {
    var tags = m.entityTags();
    if (tags.contains("afGiant")
        || m instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
        || m.getBbWidth() > 3) return g.d("resist.giant");
    if (tags.contains("afFastBoss")) return g.d("resist.fast");
    if (tags.contains("afBoss")
        || m instanceof net.minecraft.world.entity.boss.wither.WitherBoss
        || m.getMaxHealth() >= 150) return g.d("resist.boss");
    if (tags.contains("afElite")) return g.d("resist.elite");
    return 0;
  }

  static boolean combatant(LivingEntity m) {
    var t = m.entityTags();
    return !t.contains("afDummy")
        && !t.contains("afSummon")
        && !t.contains("afMinion")
        && !t.contains("afSummoned")
        && !(m instanceof OwnableEntity)
        && m.isAlive()
        && !m.isInvulnerable();
  }

  public Collection<Body> enemies(AABB area) {
    List<Body> bodies = new ArrayList<>();
    for (var m :
        level.getEntitiesOfClass(
            LivingEntity.class,
            area,
            e ->
                (e instanceof Enemy || e.entityTags().contains("afBoss"))
                    && !(e instanceof net.minecraft.world.entity.player.Player)
                    && e.isAlive()
                    && !e.isRemoved()
                    && !e.isInvulnerable()
                    && !e.isSpectator())) {
      if (heroes.values().stream().anyMatch(p -> p.isAlliedTo(m))) continue;
      bodies.add(new Body(m.getUUID(), m.getBoundingBox(), resistance(m), combatant(m)));
    }
    return bodies;
  }

  public double pull(Body body, Vec3 offset) {
    Entity e = level.getEntity(body.id());
    if (e == null || !loadedBox(e.getBoundingBox().move(offset))) return 0;
    Vec3 old = e.position();
    e.move(MoverType.SELF, offset);
    return min(offset.length(), old.distanceTo(e.position()));
  }

  public boolean pushed(Body b) {
    Entity m = level.getEntity(b.id());
    return m instanceof LivingEntity e
        && e.hurtTime > 0
        && e.getDeltaMovement().horizontalDistanceSqr() > .025;
  }

  public boolean transport(Body b, Vec3 to, double rot) {
    Entity m = level.getEntity(b.id());
    if (m == null || m.isPassenger() || !clear(m, b.box().move(to.subtract(b.center()))))
      return false;
    Vec3 pos = m.position().add(to.subtract(b.center())), v = turn(m.getDeltaMovement(), rot);
    m.teleportTo(pos.x, pos.y, pos.z);
    m.setDeltaMovement(v);
    m.hurtMarked = true;
    return true;
  }

  public boolean engaged(Body b) {
    return level.getEntity(b.id()) instanceof Mob m
        && m.isAlive()
        && (m.getTarget() != null
            || m.getLastHurtByMob() != null
            || m.hurtTime > 0
            || m.entityTags().contains("afBoss"));
  }

  public boolean engaged(UUID id) {
    var p = player(id);
    if (p == null) return false;
    if (combatUntil.getOrDefault(id, 0) > w.now || p.hurtTime > 0) return true;
    return !level
        .getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), e -> e.getTarget() == p)
        .isEmpty();
  }

  public boolean threatened(UUID id, Vec3 a, Vec3 b) {
    ServerPlayer p = player(id);
    if (p == null) return false;
    // An enemy shot would intersect the former player box within the next second.
    var oldBox = p.getBoundingBox().move(a.subtract(p.getEyePosition())).inflate(.1);
    var newBox = p.getBoundingBox().move(b.subtract(p.getEyePosition())).inflate(.1);
    for (var projectile :
        level.getEntitiesOfClass(
            net.minecraft.world.entity.projectile.Projectile.class,
            around(a, 28),
            v -> v.getOwner() instanceof Mob m && m.getTarget() == p && combatant(m))) {
      Vec3 first = projectile.position();
      Vec3 end = first.add(projectile.getDeltaMovement().scale(g.i("contribution.windowTicks")));
      double hit = clip(oldBox, first, end);
      if (Double.isFinite(hit)
          && hit < wall(first, end)
          && !Double.isFinite(clip(newBox, first, end))) return true;
    }
    for (Mob m :
        level.getEntitiesOfClass(
            Mob.class, around(a, 7), e -> e.getTarget() == player(id) && combatant(e))) {
      double reach = max(2.5, m.getBbWidth() * 2 + 1);
      if ((m.swinging
              || p.hurtTime > 0
              || (p.getLastHurtByMob() == m
                  && p.tickCount - p.getLastHurtByMobTimestamp()
                      <= g.i("contribution.windowTicks")))
          && m.distanceToSqr(a) < sq(reach)
          && m.distanceToSqr(b) > sq(reach)) return true;
    }
    return false;
  }

  public void report(UUID id, String text) {
    if (heroes.containsKey(id)) Mage.status(player(id), text, "", false);
  }

  public void effect(Flash f) {
    if (flashes.size() < 128) flashes.add(f);
    else if (f.kind() == 33 || f.kind() == 34 || f.kind() == 38 || f.kind() == 39) {
      for (int i=flashes.size()-1; i>=0; --i) {
        if (flashes.get(i).kind() == 20) { flashes.set(i,f); break; }
      }
    }
  }

  void tick() {
    long begin = System.nanoTime();
    for (var p : level.players()) {
      heroes.put(p.getUUID(), p);
      if (!p.isSpectator() && p.isAlive() && !w.fields.isEmpty()) w.walk(p.getUUID());
      else w.previous.remove(p.getUUID());
    }
    w.tick();
    impact.sync(gestures);
    marks();
    // Remnant of the guardian. One stable trace per overloaded mage.
    for (var actor : level.players()) {
      var b = w.users.get(actor.getUUID());
      if (b == null || !b.mode || b.surge <= 0 || !actor.isAlive()) continue;
      Vec3 rear = unit(actor.getLookAngle().multiply(1,0,1),new Vec3(0,0,1)).scale(-.46);
      gestures.add(new Glyph(-1500000000 + actor.getId(),35,0,0,w.now,b.surge,
          actor.getEyePosition().add(rear).add(0,.17,0),rear.normalize().scale(-1),1,0,2048));
    }
    combatUntil.values().removeIf(t -> t <= w.now);
    for (UUID id : List.copyOf(bossPause))
      if (!w.frozen.containsKey(id)) {
        pause(id, false);
        bossPause.remove(id);
      }
    for (UUID id : w.frozen.keySet())
      if (!bossPause.contains(id)
          && level.getEntity(id) instanceof Mob mob
          && mob.entityTags().contains("afBoss")) {
        pause(id, true);
        bossPause.add(id);
      }
    sync();
    simNanos += System.nanoTime() - begin;
  }

  /** What everybody sees on an enemy: that it is weakened, and that its wounds will come again. */
  void marks() {
    w.weak.forEach((id, f) -> {
      if (level.getEntity(id) instanceof LivingEntity m && m.isAlive())
        gestures.add(new Glyph(-1600000000 + m.getId(), 36, 0, 0, w.now - f.since(), f.until() - w.now, m.getBoundingBox().getCenter(),
            new Vec3(m.getBbWidth(), m.getBbHeight(), 0), 1, 0, 0));
    });
    w.wounds.forEach((id, z) -> {
      if (level.getEntity(id) instanceof LivingEntity m && m.isAlive())
        gestures.add(new Glyph(-1700000000 + m.getId(), 37, 0, z.lost > 0 ? (int) clamp(ceil(12 * max(z.lost / m.getMaxHealth(), 1 - exp(-z.lost / 90))), 1, 12) : 0, w.now - z.since, max(0, z.due() - w.now),
            m.getBoundingBox().getCenter(), new Vec3(m.getBbWidth(), m.getBbHeight(), 0), 1, z.f.c.line[z.f.step], z.f.c.visual()));
    });
  }

  void pause(UUID id, boolean value) {
    var board = level.getScoreboard();
    var key = board.getObjective("af_stasis");
    if (key != null)
      board
          .getOrCreatePlayerScore(
              net.minecraft.world.scores.ScoreHolder.forNameOnly(id.toString()), key)
          .set(value ? 1 : 0);
  }

  // Visual only. Type 27 uses the entity ID for the pose, leaving projectile IDs untouched.
  void gesture(ServerPlayer actor, String code) {
    int skill = code.charAt(0) - '0';
    gestures.add(new Glyph(actor.getId(), 27, code.length() - 1, skill, 0, 12,
        actor.getEyePosition(), actor.getLookAngle(), 1, Grimoire.index(code), Grimoire.index(code) | (w.users.get(actor.getUUID()).surge > 0 ? 2048 : 0)));
  }

  void sync() {
    if (w.shots.isEmpty() && w.fields.isEmpty() && w.bodies.isEmpty() && flashes.isEmpty() && gestures.isEmpty() && viewing.isEmpty()) return;
    var all = new ArrayList<Glyph>(gestures);
    gestures.clear();
    for (Shot s : w.shots)
      all.add(
          new Glyph(
              s.id,
              s.kind,
              s.gen,
              (s.locked ? 1 : 0) | (s.delay > 0 ? 2 : 0) | (s.orbit != null ? 4 : 0),
              w.now - s.born,
              s.delay,
              s.p,
              s.dir,
              s.kind == 1 ? (float) g.d("s1.halfWidth") : 1,
              s.c.line[s.step],
              s.c.visual()));
    for (Field f : w.fields)
      if (f.end >= w.now) {
        float rad = (float) Fusion.fieldRadius(w,f);
        all.add(
            new Glyph(
                f.id,
                f.kind,
                f.step,
                (f.start > w.now ? 2 : 0) | f.gateFlags() | f.weight() << 2,
                w.now - f.born,
                f.end - w.now,
                f.p,
                f.forward,
                rad,
                f.c.line[f.step],
                f.c.visual()));
        if (f.kind == 5)
          all.add(
              new Glyph(
                  -f.id,
                  5,
                  f.step,
                  (f.start > w.now ? 10 : 8) | f.gateFlags(),
                  w.now - f.born,
                  f.end - w.now,
                  f.exit,
                  f.out,
                  rad,
                  f.c.line[f.step],
                  f.c.visual()));
      }
    for (Cast c : w.bodies)
      all.add(
          new Glyph(
              BODY - c.id,
              31,
              max(0, c.reached - 1),
              (c.carrier != null ? 1 : 0) | (c.held ? 2 : 0) | (c.overloaded ? 4 : 0),
              w.now - c.born,
              c.rest(),
              c.heart,
              c.way,
              (float) c.far,
              c.line[max(0, c.reached - 1)],
              c.visual()));
    for (Flash f : flashes)
      all.add(
          new Glyph(
              eventId--, f.kind(), f.stage(), f.how(), 0, 8, f.p(), f.dir(), 1, f.line(), f.whole()));
    flashes.clear();
    for (var p : level.players()) {
      double max = min(200, g.d("fx.distance"));
      var list =
          all.stream()
              .filter(a -> a.p().distanceToSqr(p.position()) <= max * max)
              .limit(4096)
              .toList();
      UUID id = p.getUUID();
      if (list.isEmpty()) {
        if (!viewing.remove(id)) continue;
      } else {
        if (viewing.contains(id)
            && w.now % 4 != 0
            && list.stream()
                .allMatch(
                    a ->
                        a.kind() == 32 || a.kind() == 35 || a.kind() == 36 || a.kind() == 37 || a.kind() == 31 && (a.flags() & 1) == 0 && a.age() > 1
                            || a.kind() <= 6
                                && a.age() > 1
                                && (a.kind() != 1 && a.kind() != 3 || (a.flags() & 1) != 0)))
          continue;
        viewing.add(id);
      }
      var pos = p.blockPosition();
      Frame packet = new Frame(w.now, pos.getX(), pos.getY(), pos.getZ(), list);
      Aetherfall.send(p, packet);
      sent++;
      if (Boolean.getBoolean("aetherfall.metrics")) {
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
          Frame.CODEC.encode(buf, packet);
          bytes += buf.readableBytes();
        } finally {
          buf.release();
        }
      }
    }
  }

  void leave(UUID id) {
    impact.clear(id);
    w.cancel(id, false);
    viewing.remove(id);
    heroes.remove(id);
    combatUntil.remove(id);
  }
}
