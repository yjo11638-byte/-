package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * How the giants fight. Every one of them has a book of its own (see Book): three or four arts from the start, more once
 * it rages, and one grand art that can be broken off by staggering it. An art lays zones on the ground; the clients draw
 * them (ArtView) and this class alone decides who was standing in one when it went off.
 */
final class Arts {
   static final int CIRCLE = 0, RING = 1, CONE = 2, LINE = 3, BEAM = 4, WAVE = 5, POOL = 6, GAZE = 7, SHOT = 8, STILL = 9;
   static final int PLAIN = 0, STAR = 1, PILLAR = 2, SPIKE = 3, SLASH = 4, FLAME = 5, QUAKE = 6, VOID = 7, BOLT = 8, BLADE = 9, ICE = 10, PETAL = 11, ROCK = 12, MIST = 13;
   /** A zone that follows somebody stops this many ticks before it goes off. */
   static final int LOCK = 11;
   /** Share of its health a giant can lose before it staggers. */
   private static final float FIRM = 0.13F;
   private static final Map<UUID, Play> plays = new HashMap<>();
   private static final List<Zone> zones = new ArrayList<>();
   private static int count;
   /** The last arts begun and blows dealt, for the checks. */
   private static final java.util.ArrayDeque<String> begun = new java.util.ArrayDeque<>();

   private Arts() {
   }

   /** busy: ticks until the giant is free again. near and far: how far away its prey may be. */
   record Art(String name, String hint, int weight, double near, double far, int busy, boolean rage, boolean grand, Consumer<Play> act) {
      Art raging() {
         return new Art(name, hint, weight, near, far, busy, true, grand, act);
      }

      Art greatest() {
         return new Art(name, hint, weight, near, far, busy, true, true, act);
      }

      Art tell(String words) {
         return new Art(name, words, weight, near, far, busy, rage, grand, act);
      }
   }

   static Art art(String name, int weight, double near, double far, int busy, Consumer<Play> act) {
      return new Art(name, "", weight, near, far, busy, false, false, act);
   }

   static final class Zone {
      int id, shape, look, fuse, last, age;
      double x, y, z, x0, z0;
      float yaw, a, b, spin, hurt;
      float pitch;
      Play play;
      LivingEntity follow;
      final Set<UUID> hit = new HashSet<>();
      final Map<UUID, Vec3> stood = new HashMap<>();
      boolean over;
      /** Whoever sent it back, and what happens when it arrives. */
      ServerPlayer back;
      Runnable then;
   }

   private record Step(int at, Runnable run) {
   }

   // ---- one giant in a fight --------------------------------------------------------------------------------------

   static final class Play {
      final int number;
      Mob boss;
      ServerLevel level;
      LivingEntity prey;
      RandomSource dice;
      boolean rage;
      private int rest = 34, last = -1, grand, pull, firm;
      int clock, busy, stun, dashing;
      /** How long it is on its knees this time, and how much more it is hurt. */
      private int full = 80;
      private float soft = 1.3F;
      final Flaws.Flaw flaw;
      private float poise, need = FIRM, told = -1, pulling;
      private boolean channel, track;
      private Float stare;
      private final List<Step> steps = new ArrayList<>();
      private Vec3 dash;
      private float dashHurt;
      private final Set<UUID> dashed = new HashSet<>();
      private Vec3 from, to;
      private int air, flight;
      private double arch;
      private final List<Mob> adds = new ArrayList<>();
      /** Where the prey stood and the way to it when the art began. */
      Vec3 you = Vec3.ZERO;
      float aim;

      Play(int number) {
         this.number = number;
         flaw = Flaws.make(number);
         flaw.p = this;
      }

      // -- what an art may use --

      Vec3 me() {
         return boss.position();
      }

      /** Now, not when the art began. */
      Vec3 prey() {
         return prey == null ? you : prey.position();
      }

      float to(Vec3 at) {
         return (float)Math.toDegrees(Math.atan2(boss.getX() - at.x, at.z - boss.getZ()));
      }

      static Vec3 off(Vec3 from, double yaw, double far) {
         double a = Math.toRadians(yaw);
         return new Vec3(from.x - Math.sin(a) * far, from.y, from.z + Math.cos(a) * far);
      }

      Vec3 ahead(double far) {
         return off(me(), aim, far);
      }

      /** Looks at the prey again. */
      float again() {
         you = prey();
         aim = to(you);
         stare = aim;
         return aim;
      }

      void after(int ticks, Runnable run) {
         steps.add(new Step(clock + ticks, run));
      }

      /** Starts a move so that its blow lands after so many ticks. */
      void swing(int move, int lands) {
         int early = lands - impact(move);
         if (early <= 0) {
            Foes.play(boss, move, rage);
         } else {
            after(early, () -> Foes.play(boss, move, rage));
         }
      }

      void hold(int move, int ticks) {
         Foes.play(boss, move, rage);
         after(ticks, () -> Foes.play(boss, 0, rage));
      }

      Zone circle(Vec3 at, double r, int fuse, int look, double hurt) {
         return lay(CIRCLE, look, at, 0, r, 0, fuse, 0, 0, null, hurt);
      }

      Zone ring(Vec3 at, double in, double out, int fuse, int look, double hurt) {
         return lay(RING, look, at, 0, in, out, fuse, 0, 0, null, hurt);
      }

      Zone cone(double yaw, double half, double r, int fuse, int look, double hurt) {
         return lay(CONE, look, me(), (float)yaw, half, r, fuse, 0, 0, null, hurt);
      }

      /** A sickle: nothing happens nearer than in. */
      Zone moon(double yaw, double half, double in, double r, int fuse, int look, double hurt) {
         return lay(CONE, look, me(), (float)yaw, half, r, fuse, 0, in, null, hurt);
      }

      Zone line(Vec3 at, double yaw, double len, double half, int fuse, int look, double hurt) {
         return stroke(at, yaw, wide(len), half, fuse, look, hurt);
      }

      /** Exactly as long as it says, for figures drawn with several lines. */
      Zone stroke(Vec3 at, double yaw, double len, double half, int fuse, int look, double hurt) {
         return lay(LINE, look, at, (float)yaw, len, half, fuse, 0, 0, null, hurt);
      }

      /** The fields are three times as wide as the old halls were, so whatever once reached the walls reaches further now. */
      private static double wide(double len) {
         return len < 12 ? len : len * 1.5;
      }

      /** A line whose middle is given. */
      Zone cut(Vec3 middle, double yaw, double len, double half, int fuse, int look, double hurt) {
         return stroke(off(middle, yaw, -wide(len) / 2), yaw, wide(len), half, fuse, look, hurt);
      }

      void cross(Vec3 at, double yaw, int arms, double len, double half, int fuse, int look, double hurt) {
         for (int i = 0; i < arms; i++) {
            line(at, yaw + 360.0 * i / arms, len, half, fuse, look, hurt);
         }
      }

      Zone aimed(double len, double half, int fuse, int look, double hurt) {
         track = true;
         after(fuse - LOCK, () -> track = false);
         return lay(LINE, look, me(), aim, wide(len), half, fuse, 0, 0, prey, hurt);
      }

      void beams(int arms, double yaw, double len, double half, int fuse, int last, double spin, double hurt) {
         for (int i = 0; i < arms; i++) {
            lay(BEAM, PLAIN, me(), (float)(yaw + 360.0 * i / arms), len < 12 ? len : len * 1.25, half, fuse, last, spin, null, hurt);
         }
      }

      Zone gazeBeam(double len, double half, int fuse, int last, double turn, double hurt) {
         return lay(BEAM, VOID, me(), aim, wide(len), half, fuse, last, turn, prey, hurt);
      }

      Zone wave(Vec3 at, double far, int fuse, double speed, double hurt) {
         return lay(WAVE, PLAIN, at, 0, 0, wide(far), fuse, (int)Math.ceil(wide(far) / speed), speed, null, hurt);
      }

      Zone pool(Vec3 at, double r, int fuse, int last, int look, double hurt) {
         return lay(POOL, look, at, 0, r, 0, fuse, last, 0, null, hurt);
      }

      void chase(double r, int fuse, int look, double hurt) {
         for (ServerPlayer one : players()) {
            lay(CIRCLE, look, one.position(), 0, r, 0, fuse, 0, 0, one, hurt);
         }
      }

      void shot(double yaw, double pitch, int fuse, double speed, double homing, double hurt) {
         Vec3 at = off(me().add(0, 1.3, 0), yaw, boss.getBbWidth() * 0.5 + 0.7);
         Zone z = lay(SHOT, PLAIN, at, (float)yaw, speed, pitch, fuse, 90, homing, homing > 0 ? prey : null, hurt);
         z.pitch = (float)pitch;
      }

      /** A star that turns towards somebody all the way, up and down as well. */
      Zone hurl(Vec3 at, LivingEntity target, double speed, double turn, int fuse, double hurt, ServerPlayer by) {
         float pitch = dive(0, at.x, at.y, at.z, target, 90);
         Zone z = lay(SHOT, STAR, at, yaw(at.x, at.z, target.position()), speed, pitch, fuse, 110, turn, target, hurt);
         z.pitch = pitch;
         z.back = by;
         return z;
      }

      void gaze(double far, int fuse, double hurt) {
         lay(GAZE, VOID, me(), 0, far, 0, fuse, 0, 0, null, hurt);
      }

      void still(double far, int fuse, int last, double hurt) {
         lay(STILL, ICE, me(), 0, far, 0, fuse, last, 0, null, hurt);
      }

      /** Everything outside a small circle of light; the circle is somewhere the prey can get to. */
      Vec3 refuge(double r, int fuse, int look, double hurt) {
         Vec3 spot = spot(prey(), 5, 10);
         ring(spot, r, 90, fuse, look, hurt);
         return spot;
      }

      /** A free place on the floor of this room. */
      Vec3 spot(Vec3 around, double near, double far) {
         for (int i = 0; i < 24; i++) {
            Vec3 at = off(around, dice.nextFloat() * 360, near + dice.nextDouble() * (far - near));
            double y = floor(level, at.x, around.y, at.z);
            Vec3 on = new Vec3(at.x, y, at.z);
            if (Math.abs(y - around.y) < 1.7 && open(around.add(0, 1.4, 0), on.add(0, 1.4, 0))) {
               return on;
            }
         }
         return around;
      }

      boolean open(Vec3 a, Vec3 b) {
         return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
      }

      /** Runs straight ahead and through whoever stands there. */
      void dash(double yaw, int ticks, double speed, double hurt) {
         Foes.play(boss, Foes.RUSH, rage);
         dash = off(Vec3.ZERO, yaw, speed);
         dashing = ticks;
         dashHurt = (float)hurt;
         dashed.clear();
         stare = (float)yaw;
         sound(SoundEvents.RAVAGER_ROAR, 0.7F, 1.3F);
      }

      /** Warns with a line, then runs along it. */
      void charge(double yaw, double len, double half, int fuse, double hurt) {
         stroke(me(), yaw, wide(len), half, fuse, PLAIN, 0);
         after(fuse - 2, () -> dash(yaw, (int)Math.ceil(wide(len) / 1.5), 1.5, hurt));
      }

      /** A jump that lands after so many ticks (30 in the move itself). */
      Vec3 leap(Vec3 goal) {
         return leap(goal, 22, 16, 7);
      }

      /** most: the longest jump, ticks: in the air, high: how far up at most. */
      private Vec3 leap(Vec3 goal, double furthest, int ticks, double highest) {
         Vec3 start = me(), way = goal.subtract(start);
         double far = Math.sqrt(way.x * way.x + way.z * way.z), most = Math.min(furthest, Math.max(0, far - 0.5));
         Vec3 end = start;
         for (double d = most; d > 0.5; d -= 1) {
            Vec3 at = new Vec3(start.x + way.x / far * d, 0, start.z + way.z / far * d);
            double y = floor(level, at.x, start.y, at.z);
            Vec3 on = new Vec3(at.x, y, at.z);
            if (Math.abs(y - start.y) < 3 && level.noCollision(boss, boss.getBoundingBox().move(on.subtract(start)).deflate(0.05)) && open(start.add(0, 2, 0), on.add(0, 2, 0))) {
               end = on;
               break;
            }
         }
         Vec3 land = end;
         Foes.play(boss, Foes.LEAP, rage);
         double up = 0;
         while (up < highest && level.noCollision(boss, boss.getBoundingBox().move(0, up + 0.5, 0).deflate(0.05))) {
            up += 0.5;
         }
         double high = up;
         after(14, () -> {
            from = me();
            to = land;
            air = 0;
            flight = ticks;
            arch = high;
            boss.setNoGravity(true);
            sound(SoundEvents.ENDER_DRAGON_FLAP, 1, 0.7F);
         });
         return land;
      }

      /** Steps through the air to a place about so far from the prey, seen from behind if it can. */
      void blink(double far, double yaw) {
         Vec3 goal = prey();
         for (int i = 0; i < 12; i++) {
            Vec3 at = off(goal, yaw + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 30, far);
            double y = floor(level, at.x, goal.y, at.z);
            Vec3 on = new Vec3(at.x, y, at.z);
            if (Math.abs(y - goal.y) < 2.5 && level.noCollision(boss, boss.getBoundingBox().move(on.subtract(me())).deflate(0.05)) && open(goal.add(0, 1.4, 0), on.add(0, 1.4, 0))) {
               puff();
               boss.teleportTo(on.x, on.y, on.z);
               puff();
               break;
            }
         }
         Foes.play(boss, Foes.BLINK, rage);
         sound(SoundEvents.ENDERMAN_TELEPORT, 1, 0.7F);
         again();
      }

      void puff() {
         level.sendParticles(ParticleTypes.REVERSE_PORTAL, boss.getX(), boss.getY() + 2, boss.getZ(), 60, 0.7, 1.6, 0.7, 0.08);
      }

      void pull(int ticks, double force) {
         pull = ticks;
         pulling = (float)force;
      }

      /** The long breath before a grand art. While it lasts blows count for much more towards a stagger. */
      void channel(int ticks) {
         channel = true;
         track = true;
         poise = Math.min(poise, need * 0.5F);
         Foes.play(boss, Foes.CHANNEL, rage);
         sound(Aetherfall.sound("boss.charge"), 1.4F, 0.7F);
         after(ticks, () -> {
            channel = false;
            track = false;
            Foes.play(boss, Foes.NOVA, rage);
         });
      }

      void adds(EntityType<? extends Mob> type, int n) {
         adds.removeIf(one -> !one.isAlive());
         for (int i = adds.size(); i < Math.min(5, n); i++) {
            Mob one = type.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (one == null) {
               return;
            }
            Vec3 at = spot(me(), 4, 8);
            one.snapTo(at.x, at.y, at.z, dice.nextFloat() * 360, 0);
            one.addTag("afAdd");
            one.addTag("afSeen");
            one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
            level.addFreshEntity(one);
            one.setTarget(prey);
            adds.add(one);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.6, at.z, 18, 0.3, 0.5, 0.3, 0.03);
         }
      }

      void sound(SoundEvent what, float loud, float pitch) {
         level.playSound(null, boss.getX(), boss.getY() + 2, boss.getZ(), what, SoundSource.HOSTILE, loud * 3.5F, pitch);
      }

      List<ServerPlayer> players() {
         List<ServerPlayer> out = new ArrayList<>();
         for (ServerPlayer one : level.players()) {
            if (one.isAlive() && !one.isCreative() && !one.isSpectator() && one.distanceToSqr(boss) < 96 * 96) {
               out.add(one);
            }
         }
         return out;
      }

      private Zone lay(int shape, int look, Vec3 at, float yaw, double a, double b, int fuse, int last, double spin, LivingEntity follow, double hurt) {
         Zone z = new Zone();
         z.id = ++count;
         z.shape = shape;
         z.look = look;
         z.play = this;
         z.x = z.x0 = at.x;
         z.z = z.z0 = at.z;
         z.y = shape == SHOT ? at.y : floor(level, at.x, at.y, at.z);
         z.yaw = yaw;
         z.a = (float)a;
         z.b = (float)b;
         z.fuse = Math.max(1, fuse);
         z.last = last;
         z.spin = (float)spin;
         z.follow = follow;
         z.hurt = (float)hurt;
         zones.add(z);
         Mark mark = new Mark(z.id, shape, look, number, new Vec3(z.x, z.y, z.z), yaw, z.a, z.b, z.fuse, last, z.spin, follow == null ? 0 : follow.getId());
         for (ServerPlayer one : level.players()) {
            if (one.distanceToSqr(boss) < 150 * 150) {
               Aetherfall.send(one, mark);
            }
         }
         return z;
      }

      // -- from tick to tick --

      private void tick(Foes.Live now) {
         clock++;
         dice = level.getRandom();
         rage = now.rage;
         flaw.step();
         if (grand > 0) {
            grand--;
         }
         if (firm > 0) {
            firm--;
         }
         poise = Math.max(0, poise - need / 900);
         if (clock % 4 == 0) {
            tell();
         }
         if (stun > 0) {
            now.held = 3;
            if (--stun == 0) {
               Foes.play(boss, 0, rage);
               rest = 16;
               firm = 100;
            }
            return;
         }
         LivingEntity target = boss.getTarget();
         if (target == null || !target.isAlive() || target instanceof ServerPlayer one && (one.isCreative() || one.isSpectator())) {
            target = null;
            double best = 96 * 96;
            for (ServerPlayer one : players()) {
               if (one.distanceToSqr(boss) < best) {
                  best = one.distanceToSqr(boss);
                  target = one;
               }
            }
         }
         if (prey == null || target != null && busy <= 0) {
            prey = target;
         }
         for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step.at <= clock) {
               steps.remove(i--);
               step.run.run();
               if (stun > 0) {
                  return;
               }
            }
         }
         travel();
         if (pull > 0) {
            pull--;
            for (ServerPlayer one : players()) {
               Vec3 way = me().subtract(one.position());
               double far = Math.sqrt(way.x * way.x + way.z * way.z);
               if (far > 1.5 && far < 48) {
                  one.push(way.x / far * pulling, 0, way.z / far * pulling);
                  one.hurtMarked = true;
               }
            }
            if (pull % 3 == 0) {
               level.sendParticles(ParticleTypes.REVERSE_PORTAL, boss.getX(), boss.getY() + 1, boss.getZ(), 30, 4, 0.6, 4, 0.2);
            }
         }
         if (busy > 0) {
            busy--;
            now.held = Math.max(now.held, 2);
            if (track && prey != null) {
               stare = to(prey.position());
            }
            if (stare != null) {
               boss.setYRot(stare);
               boss.setYBodyRot(stare);
               boss.setYHeadRot(stare);
            }
            if (busy == 0) {
               stare = null;
               track = false;
               rest = rage ? 16 + dice.nextInt(12) : 32 + dice.nextInt(18);
            }
            return;
         }
         if (prey == null || now.blow > 0 || boss.isNoAi() || --rest > 0 || now.held > 0) {
            return;
         }
         Art[] book = Book.ALL[number];
         double far = Math.sqrt(prey.distanceToSqr(boss));
         int wish = flaw.wish();
         if (wish >= 0 && (wish != last || dice.nextBoolean()) && (rage || !book[wish].rage) && far <= book[wish].far + 4) {
            begin(wish);
            return;
         }
         if (far > 30 || far > 17 && dice.nextInt(3) == 0) {
            reach();
            return;
         }
         int total = 0;
         int[] share = new int[book.length];
         for (int i = 0; i < book.length; i++) {
            Art art = book[i];
            if (i != last && (rage || !art.rage) && far >= art.near && far <= art.far && (!art.grand || grand == 0)) {
               share[i] = art.grand ? 1000 : art.weight * (art.rage ? 2 : 1);
               total += share[i];
            }
         }
         if (total == 0) {
            last = -1;
            if (far > 12) {
               reach();
            } else {
               rest = 8;
            }
            return;
         }
         int roll = dice.nextInt(total);
         for (int i = 0; i < book.length; i++) {
            roll -= share[i];
            if (roll < 0) {
               begin(i);
               return;
            }
         }
      }

      /** The prey is far away across the field: the heavy ones come down on it out of the air, the others step through it. */
      private void reach() {
         again();
         String way = Foes.ALL[number].moves();
         if (way.equals("caster") || way.equals("archer") || way.equals("prism") || way.equals("eye")) {
            busy = 14;
            note("blinks closer");
            blink(way.equals("archer") ? 12 : 9, aim + 180);
            return;
         }
         busy = 58;
         note("bounds closer");
         Vec3 land = leap(off(you, aim + 180, 1.5), 46, 26, 12);
         circle(land, 3 + boss.getBbWidth() * 0.6, 40, QUAKE, 1.1);
      }

      void begin(int which) {
         Art art = Book.ALL[number][which];
         last = which;
         busy = art.busy;
         if (art.grand) {
            grand = 760;
         }
         again();
         note(art.name);
         call(art.grand ? 2 : art.rage ? 1 : 0, art.name, art.hint);
         sound(Aetherfall.sound("boss.charge"), 0.6F, art.grand ? 0.7F : 1);
         art.act.accept(this);
         flaw.began(which);
      }

      private void travel() {
         if (flight > 0) {
            air++;
            double t = Math.min(1, air / (double)flight);
            Vec3 at = from.lerp(to, t);
            boss.setPos(at.x, at.y + Math.sin(Math.PI * t) * arch, at.z);
            boss.setDeltaMovement(Vec3.ZERO);
            boss.fallDistance = 0;
            if (air >= flight) {
               flight = 0;
               boss.setNoGravity(false);
               sound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F);
               level.sendParticles(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.1, boss.getZ(), 40, 1.6, 0.1, 1.6, 0.06);
               flaw.landed(me());
            }
         }
         if (dashing > 0) {
            dashing--;
            double x = boss.getX(), z = boss.getZ();
            boss.move(MoverType.SELF, dash);
            if (flaw.runs(me())) {
               return;
            }
            if (dashHurt > 0) {
               for (ServerPlayer one : players()) {
                  if (one.getBoundingBox().intersects(boss.getBoundingBox().inflate(0.7, 0, 0.7)) && dashed.add(one.getUUID())) {
                     harm(one, dashHurt, PLAIN);
                     Vec3 way = one.position().subtract(me()).normalize();
                     one.push(way.x * 0.9, 0.35, way.z * 0.9);
                     one.hurtMarked = true;
                  }
               }
            }
            level.sendParticles(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.2, boss.getZ(), 4, 0.5, 0.1, 0.5, 0.02);
            if (Math.abs(boss.getX() - x) + Math.abs(boss.getZ() - z) < 0.15) {
               dashing = 0;
            }
         }
      }

      private void harm(LivingEntity one, float weight, int look) {
         if (weight <= 0 || one instanceof ServerPlayer player && flaw.spares(player)) {
            return;
         }
         float hurt = (6 + 0.35F * Foes.ALL[number].level()) * weight;
         DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Foes.SKILL), boss);
         boolean felt = one.hurtServer(level, source, hurt);
         note((felt ? "hit " : "miss ") + Math.round(hurt * 10) / 10F);
         if (!felt) {
            return;
         }
         switch (look) {
            case FLAME -> one.setRemainingFireTicks(Math.max(one.getRemainingFireTicks(), 60));
            case ICE -> one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, false, true), boss);
            case MIST -> one.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, false, true), boss);
            case VOID -> one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false, true), boss);
            default -> {
            }
         }
      }

      void call(int style, String name, String hint) {
         Call call = new Call(number, style, name, hint);
         for (ServerPlayer one : level.players()) {
            if (one.distanceToSqr(boss) < 140 * 140) {
               Aetherfall.send(one, call);
            }
         }
      }

      private void tell() {
         float share = stun > 0 ? -stun / (float)full : Math.min(1, poise / need);
         if (Math.abs(share - told) > 0.01F) {
            told = share;
            Poise message = new Poise(number, share);
            for (ServerPlayer one : level.players()) {
               if (one.distanceToSqr(boss) < 140 * 140) {
                  Aetherfall.send(one, message);
               }
            }
         }
      }

      /** Drops everything: zones, plans and movement. */
      void drop() {
         steps.clear();
         busy = pull = dashing = 0;
         stare = null;
         track = false;
         channel = false;
         if (flight > 0) {
            flight = 0;
            boss.setNoGravity(false);
         }
         for (Zone z : zones) {
            if (z.play == this && !z.over) {
               z.over = true;
               change(z, 1);
            }
         }
      }

      private void stagger() {
         boolean broke = channel;
         need = Math.min(0.30F, need * 1.2F);
         expose(broke ? "저지 성공" : "무력화", "지금 공격하면 피해가 30% 늘어납니다", 80, 1.3F);
      }

      /** Down on its knees for so long, and hurt so much more. */
      void expose(String name, String words, int ticks, float much) {
         drop();
         stun = full = ticks;
         soft = much;
         poise = 0;
         told = -9;
         Foes.play(boss, Foes.STUN, rage);
         sound(SoundEvents.SHIELD_BREAK.value(), 1.2F, 0.6F);
         sound(SoundEvents.ANVIL_LAND, 0.5F, 0.6F);
         level.sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY() + 2, boss.getZ(), 60, 1, 1.4, 1, 0.5);
         call(3, name, words);
      }

      void end() {
         drop();
         flaw.close();
         for (Mob one : adds) {
            if (one.isAlive()) {
               level.sendParticles(ParticleTypes.POOF, one.getX(), one.getY() + 0.8, one.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
               one.discard();
            }
         }
         adds.clear();
      }
   }

   private static int impact(int move) {
      return switch (move) {
         case Foes.SWEEP, Foes.THRUST -> 20;
         case Foes.STOMP -> 18;
         case Foes.NOVA -> 36;
         case Foes.SHOOT -> 10;
         case Foes.LEAP -> 30;
         default -> 24;
      };
   }

   // ---- the world -------------------------------------------------------------------------------------------------

   /** Top of the floor near a height. */
   static double floor(net.minecraft.world.level.Level level, double x, double y, double z) {
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int d = 2; d >= -7; d--) {
         pos.set(Mth.floor(x), Mth.floor(y + 0.01) + d, Mth.floor(z));
         VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
         if (!shape.isEmpty()) {
            double top = pos.getY() + shape.max(Direction.Axis.Y);
            if (top <= y + 1.6) {
               return top;
            }
         }
      }
      return y;
   }

   static void tick(Mob boss, ServerLevel level, int number, Foes.Live now) {
      Play play = play(boss, level, number);
      play.tick(now);
   }

   static Play play(Mob boss, ServerLevel level, int number) {
      Play play = plays.get(boss.getUUID());
      if (play == null || play.number != number) {
         play = new Play(number);
         plays.put(boss.getUUID(), play);
      }
      play.boss = boss;
      play.level = level;
      play.dice = level.getRandom();
      return play;
   }

   /** A giant that begins to rage forgets what it was doing and shows its greatest art first. */
   static void anger(Mob boss) {
      Play play = plays.get(boss.getUUID());
      if (play != null) {
         play.drop();
         play.stun = 0;
         play.grand = 0;
         play.poise = 0;
         play.rest = 52;
         play.busy = 0;
         play.flaw.anger();
      }
   }

   /** Forgets giants that are gone, and lets every zone run. */
   static void run(Set<UUID> present) {
      plays.entrySet().removeIf(entry -> {
         if (!present.contains(entry.getKey())) {
            entry.getValue().end();
            return true;
         }
         return false;
      });
      for (int i = 0; i < zones.size(); i++) {
         Zone z = zones.get(i);
         if (!z.over) {
            step(z);
         }
      }
      zones.removeIf(z -> z.over);
   }

   static void clear() {
      plays.clear();
      zones.clear();
   }

   /** Whoever fights near somebody. */
   static List<Play> near(ServerPlayer by, double far) {
      List<Play> out = new ArrayList<>();
      for (Play play : plays.values()) {
         if (play.level == by.level() && play.boss != null && play.boss.isAlive() && play.boss.distanceToSqr(by) < far * far) {
            out.add(play);
         }
      }
      return out;
   }

   static Play of(LivingEntity boss) {
      return plays.get(boss.getUUID());
   }

   /** Whether a beam of this giant falls on a place right now. */
   static boolean lit(Play play, Vec3 at, double margin) {
      for (Zone z : zones) {
         if (z.play == play && z.shape == BEAM && !z.over && z.age >= z.fuse) {
            double a = Math.toRadians(z.yaw), x = at.x - z.x, w = at.z - z.z, along = -x * Math.sin(a) + w * Math.cos(a), across = x * Math.cos(a) + w * Math.sin(a);
            if (along > 0 && along < z.a + margin && Math.abs(across) < z.b + margin) {
               return true;
            }
         }
      }
      return false;
   }

   /** The angle down to somebody, turned by no more than so much. */
   static float dive(float pitch, double x, double y, double z, net.minecraft.world.entity.Entity to, double most) {
      int giant = Body.number(to);
      double high = to.getY() + (giant < 0 ? 1 : Foes.ALL[giant].size() * 1.1), far = Math.max(0.3, Math.sqrt((to.getX() - x) * (to.getX() - x) + (to.getZ() - z) * (to.getZ() - z)));
      return turn(pitch, (float)Math.toDegrees(Math.atan2(y - high, far)), (float)most);
   }

   static void change(Zone z, int what) {
      Change message = new Change(z.id, what, new Vec3(z.x, z.y, z.z), z.yaw);
      for (ServerPlayer one : z.play.level.players()) {
         if (one.distanceToSqr(z.play.boss) < 150 * 150) {
            Aetherfall.send(one, message);
         }
      }
   }

   static float turn(float from, float to, float most) {
      return from + Mth.clamp(Mth.wrapDegrees(to - from), -most, most);
   }

   private static float yaw(double x, double z, Vec3 to) {
      return (float)Math.toDegrees(Math.atan2(x - to.x, to.z - z));
   }

   private static void step(Zone z) {
      Play play = z.play;
      z.age++;
      if (z.follow != null && (!z.follow.isAlive() || z.follow.level() != play.level)) {
         z.follow = null;
      }
      if (z.follow != null && z.age <= z.fuse - LOCK) {
         Vec3 at = z.follow.position();
         if (z.shape == CIRCLE) {
            z.x = at.x;
            z.z = at.z;
            z.y = floor(play.level, at.x, at.y, at.z);
         } else if (z.shape == LINE || z.shape == BEAM) {
            z.yaw = yaw(z.x, z.z, at);
         }
         if (z.age == z.fuse - LOCK) {
            change(z, 0);
         }
      }
      if (z.age < z.fuse) {
         return;
      }
      int age = z.age - z.fuse;
      if (z.age == z.fuse) {
         noise(z);
      }
      switch (z.shape) {
         case BEAM -> {
            if (z.follow != null) {
               z.yaw = turn(z.yaw, yaw(z.x, z.z, z.follow.position()), z.spin);
            } else {
               z.yaw += z.spin;
            }
            if (age % 10 == 0) {
               z.hit.clear();
            }
         }
         case POOL, STILL -> {
            if (age % 14 == 0) {
               z.hit.clear();
            }
         }
         case SHOT -> {
            if (z.follow != null) {
               Vec3 at = z.follow.position();
               z.yaw = turn(z.yaw, yaw(z.x, z.z, at), z.spin);
               if (z.look == STAR) {
                  z.pitch = dive(z.pitch, z.x, z.y, z.z, z.follow, z.spin);
               }
            }
            double a = Math.toRadians(z.yaw), p = Math.toRadians(z.pitch);
            z.x -= Math.sin(a) * Math.cos(p) * z.a;
            z.z += Math.cos(a) * Math.cos(p) * z.a;
            z.y -= Math.sin(p) * z.a;
            if (z.back != null) {
               Vec3 at = new Vec3(z.x, z.y, z.z);
               if (age > 60 || Body.nearest(play.boss, at).distanceToSqr(at) < 1.4) {
                  z.over = true;
                  change(z, 2);
                  z.then.run();
               }
               return;
            }
            BlockPos pos = BlockPos.containing(z.x, z.y, z.z);
            if (!play.level.getBlockState(pos).getCollisionShape(play.level, pos).isEmpty()) {
               z.over = true;
               change(z, 2);
               return;
            }
         }
         default -> {
         }
      }
      boolean lasting = z.shape == BEAM || z.shape == POOL || z.shape == WAVE || z.shape == SHOT || z.shape == STILL;
      if (z.hurt > 0) {
         for (ServerPlayer one : play.players()) {
            if (!z.hit.contains(one.getUUID()) && inside(z, one, age)) {
               z.hit.add(one.getUUID());
               play.harm(one, z.hurt, z.look);
               if (z.look == QUAKE || z.look == ROCK) {
                  one.push(0, 0.42, 0);
                  one.hurtMarked = true;
               }
               if (z.shape == SHOT) {
                  z.over = true;
                  change(z, 2);
                  return;
               }
            }
         }
      }
      if (!lasting || age >= z.last) {
         z.over = true;
      }
   }

   /** Whether somebody stands in a zone, so many ticks after it went off. */
   private static boolean inside(Zone z, ServerPlayer one, int age) {
      double x = one.getX() - z.x, y = one.getY() - z.y, w = one.getZ() - z.z, far = Math.sqrt(x * x + w * w);
      if (z.shape == SHOT) {
         return far < 1.05 && y > -2.3 && y < 0.9;
      }
      if (y < -2.5 || y > (z.shape == WAVE ? 0.85 : z.shape == BEAM ? 2.6 : 4.5)) {
         return false;
      }
      double a = Math.toRadians(z.yaw), along = -x * Math.sin(a) + w * Math.cos(a), across = x * Math.cos(a) + w * Math.sin(a);
      return switch (z.shape) {
         case CIRCLE, POOL -> far <= z.a;
         case RING -> far >= z.a && far <= z.b;
         case CONE -> far <= z.b && far >= z.spin && (far < 0.8 || Math.abs(Mth.wrapDegrees(yaw(z.x, z.z, one.position()) - z.yaw)) <= z.a);
         case LINE, BEAM -> along >= -0.2 && along <= z.a && Math.abs(across) <= z.b + 0.15;
         case WAVE -> Math.abs(far - (0.5 + age * z.spin)) < 0.55;
         case GAZE -> far <= z.a && looks(one, z.play.boss);
         case STILL -> {
            Vec3 before = z.stood.get(one.getUUID());
            boolean check = age % 14 == 13;
            if (age % 14 == 5) {
               z.stood.put(one.getUUID(), one.position());
            }
            yield check && far <= z.a && before != null && before.distanceToSqr(one.position()) < 0.6;
         }
         default -> false;
      };
   }

   private static boolean looks(ServerPlayer one, Mob boss) {
      Vec3 way = boss.getEyePosition().subtract(one.getEyePosition()).normalize();
      return one.getLookAngle().dot(way) > 0.62;
   }

   private static void noise(Zone z) {
      if (z.shape == SHOT) {
         sound(z, SoundEvents.BLAZE_SHOOT, 0.5F, 1.2F);
         return;
      }
      if (z.hurt <= 0) {
         return;
      }
      float deep = 0.75F + z.play.dice.nextFloat() * 0.2F;
      switch (z.look) {
         case STAR -> sound(z, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, deep + 0.25F);
         case PILLAR -> sound(z, SoundEvents.BEACON_POWER_SELECT, 1, deep + 0.6F);
         case SPIKE -> sound(z, SoundEvents.EVOKER_FANGS_ATTACK, 1, deep);
         case SLASH, PETAL -> sound(z, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, deep - 0.1F);
         case FLAME -> sound(z, SoundEvents.FIRECHARGE_USE, 1, deep);
         case VOID -> sound(z, SoundEvents.WITHER_SHOOT, 0.7F, deep - 0.2F);
         case BOLT -> sound(z, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.9F, deep + 0.3F);
         case BLADE -> sound(z, SoundEvents.ANVIL_LAND, 0.4F, deep + 0.5F);
         case ICE -> sound(z, SoundEvents.GLASS_BREAK, 1.2F, deep);
         case MIST -> sound(z, SoundEvents.BREWING_STAND_BREW, 1.2F, deep);
         default -> sound(z, Aetherfall.sound("boss.blast"), 0.9F, deep + 0.1F);
      }
      if (z.look == QUAKE || z.look == ROCK || z.look == STAR && z.a > 2) {
         double r = z.shape == CIRCLE ? z.a * 0.4 : 1.2;
         z.play.level.sendParticles(ParticleTypes.CLOUD, z.x, z.y + 0.2, z.z, 14, r, 0.1, r, 0.05);
      }
   }

   private static void sound(Zone z, SoundEvent what, float loud, float pitch) {
      z.play.level.playSound(null, z.x, z.y + 0.5, z.z, what, SoundSource.HOSTILE, loud, pitch);
   }

   // ---- stagger ---------------------------------------------------------------------------------------------------

   /** After a blow has landed on a giant. */
   static void struck(LivingEntity target, ServerPlayer player, float lost) {
      Play play = plays.get(target.getUUID());
      if (play == null || play.stun > 0 || play.firm > 0 || !target.isAlive()) {
         return;
      }
      play.poise += lost / target.getMaxHealth() * (float)(1 + Stats.of(player)[Stats.POISE] / 100) * (play.channel ? 2.2F : 1);
      if (play.poise >= play.need) {
         play.stagger();
      }
   }

   static float soft(LivingEntity target) {
      Play play = plays.get(target.getUUID());
      return play != null && play.stun > 0 ? play.soft : 1;
   }

   static void note(String what) {
      begun.addLast(what);
      if (begun.size() > 40) {
         begun.removeFirst();
      }
   }

   /** What has happened since the last time somebody asked. */
   static String recent() {
      String all = String.join(", ", begun);
      begun.clear();
      return all;
   }

   /** What every giant is about, for the checks. */
   static String state() {
      StringBuilder all = new StringBuilder();
      for (Play play : plays.values()) {
         Foes.Live now = Foes.live(play.boss);
         all.append(Foes.ALL[play.number].model()).append(" clock ").append(play.clock).append(" rest ").append(play.rest).append(" busy ").append(play.busy).append(" stun ").append(play.stun)
            .append(" firm ").append(play.firm).append(" poise ").append(Math.round(play.poise / play.need * 100)).append("% prey ").append(play.prey == null ? "none" : play.prey.getPlainTextName())
            .append(now == null ? "" : " held " + now.held + " blow " + now.blow + " pause " + now.rest).append("; ");
      }
      return all.toString();
   }

   /** For the checks and the test command: begins an art at once. */
   static String show(Mob boss, int number, int which) {
      if (which < 0 || which >= Book.ALL[number].length) {
         return "";
      }
      Play play = play(boss, (ServerLevel)boss.level(), number);
      play.drop();
      if (play.prey == null) {
         play.prey = boss.getTarget() != null ? boss.getTarget() : boss.level().getNearestPlayer(boss, 40);
      }
      play.stun = 0;
      play.begin(which);
      return Book.ALL[number][which].name;
   }

   // ---- messages --------------------------------------------------------------------------------------------------

   record Mark(int id, int shape, int look, int boss, Vec3 at, float yaw, float a, float b, int fuse, int last, float spin, int follow) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Mark> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("mark"));
      static final StreamCodec<FriendlyByteBuf, Mark> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeVarInt(m.id);
         buf.writeByte(m.shape);
         buf.writeByte(m.look);
         buf.writeByte(m.boss);
         place(buf, m.at);
         buf.writeFloat(m.yaw);
         buf.writeFloat(m.a);
         buf.writeFloat(m.b);
         buf.writeVarInt(m.fuse);
         buf.writeVarInt(m.last);
         buf.writeFloat(m.spin);
         buf.writeVarInt(m.follow);
      }, buf -> new Mark(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readByte(), place(buf), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readVarInt()));

      @Override
      public CustomPacketPayload.Type<Mark> type() {
         return TYPE;
      }
   }

   private static void place(FriendlyByteBuf buf, Vec3 at) {
      buf.writeDouble(at.x);
      buf.writeDouble(at.y);
      buf.writeDouble(at.z);
   }

   private static Vec3 place(FriendlyByteBuf buf) {
      return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
   }

   /** what: 0 it stays here now, 1 it is broken off, 2 it bursts. */
   record Change(int id, int what, Vec3 at, float yaw) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Change> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("change"));
      static final StreamCodec<FriendlyByteBuf, Change> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeVarInt(m.id);
         buf.writeByte(m.what);
         place(buf, m.at);
         buf.writeFloat(m.yaw);
      }, buf -> new Change(buf.readVarInt(), buf.readByte(), place(buf), buf.readFloat()));

      @Override
      public CustomPacketPayload.Type<Change> type() {
         return TYPE;
      }
   }

   /** The name of an art. style: 0 plain, 1 learnt in rage, 2 grand, 3 the giant staggers. */
   record Call(int boss, int style, String name, String hint) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Call> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("call"));
      static final StreamCodec<FriendlyByteBuf, Call> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.boss);
         buf.writeByte(m.style);
         buf.writeUtf(m.name);
         buf.writeUtf(m.hint);
      }, buf -> new Call(buf.readByte(), buf.readByte(), buf.readUtf(64), buf.readUtf(128)));

      @Override
      public CustomPacketPayload.Type<Call> type() {
         return TYPE;
      }
   }

   /** How near a giant is to staggering, 0 to 1; below nothing: how much of its weakness is left. */
   record Poise(int boss, float share) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Poise> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("poise"));
      static final StreamCodec<FriendlyByteBuf, Poise> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.boss);
         buf.writeFloat(m.share);
      }, buf -> new Poise(buf.readByte(), buf.readFloat()));

      @Override
      public CustomPacketPayload.Type<Poise> type() {
         return TYPE;
      }
   }
}
