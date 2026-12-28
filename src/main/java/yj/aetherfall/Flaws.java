package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a careful eye can use against each giant: a place on its body, something standing in its field, or a moment in one of
 * its arts. Nobody has to: every giant falls to plain blows as well. But whoever finds the flaw brings it to its knees, and a
 * giant on its knees is hurt far more. Arts asks here what a blow is worth, and tells this class what the giant is doing.
 */
public final class Flaws {
   /** Things that stand in a field. */
   static final int SWORD = 0, MIRROR = 1, BRAZIER = 2, THORN = 3, CANDLE = 4, PILLAR = 5, CRYSTAL = 6, MOON = 7, STAR = 8, ANCHOR = 9, SOUL = 10;
   /** From the middle to the side, and how high, in blocks. */
   static final float[][] BULK = {{0.6F, 2.8F}, {1.1F, 3.0F}, {0.8F, 1.7F}, {2.1F, 1.1F}, {0.5F, 2.0F}, {1.0F, 4.2F}, {0.9F, 2.5F}, {0.9F, 1.7F}, {0.9F, 1.8F}, {0.5F, 2.2F}, {0.5F, 1.8F}};
   /** How a weak place shows: a ring to aim at, the open side behind a guard, a flash to answer, a quiet glow, somebody to bring down. */
   static final int RING = 0, ARC = 1, FLASH = 2, GLOW = 3, PREY = 4;
   private static final int REST = 340;
   /** Longest way from the eyes to something that is swung at, beyond its own size. */
   private static final double REACH = 3.4;

   /** name, what to do about it in a few words, and the whole of it for the journal. */
   record Tip(String name, String hint, String how) {
   }

   static final Tip[] TIPS = {
      new Tip("금 간 무릎", "빛나는 무릎을 치세요", "빛나는 무릎을 네 번 치면 무릎을 꿇고, 가슴의 핵이 드러납니다."),
      new Tip("맹세의 방패", "정면은 막힙니다. 등 뒤를 치세요", "정면 공격은 맹세의 방패가 막습니다. 기술을 피하며 등 뒤로 돌아가 네 번 치면 방패가 깨집니다."),
      new Tip("떨어지는 별", "날아오는 큰 별을 휘둘러 되받아치세요", "크게 빛나는 별이 날아오면 공격을 휘둘러 되받아치세요. 두 번 맞으면 하늘에서 떨어집니다."),
      new Tip("영혼 운반자", "빛나는 망자가 주인에게 닿기 전에 쓰러뜨리세요", "그의 영혼을 나르는 망자를 먼저 쓰러뜨리면 그가 무너집니다. 주인에게 닿으면 체력을 되찾습니다."),
      new Tip("균열 닻", "땅에 박힌 균열 화살 두 개를 부수세요", "땅에 박힌 균열 화살 두 개를 부수면 균열이 닫히며 튕겨 나옵니다. 시위를 당긴 손도 약점입니다."),
      new Tip("왕의 검", "땅에 박힌 왕의 검을 쳐서 되돌려주세요", "검의 비가 지나간 자리에 남은 검을 치면 왕에게 날아갑니다. 세 자루를 되돌려주면 왕관이 떨어집니다."),
      new Tip("청동 거울", "거울을 쳐서 돌리고, 빛줄기가 거울에 닿게 하세요", "거울을 쳐서 돌려 두면 그 거울에 닿은 빛줄기가 세트라의 눈으로 되돌아갑니다."),
      new Tip("얼음 갑옷", "화로에 불을 붙이고 그 곁으로 유인하세요", "얼음 갑옷이 피해를 줄입니다. 화로를 쳐서 불을 붙이고 그 곁으로 끌어들이면 갑옷이 녹습니다."),
      new Tip("가시덤불", "가시덤불 곁에 서서 도약을 유인하세요", "가시덤불 곁에 서 있다가 도약을 피하면, 카안이 덤불에 걸려 움직이지 못합니다."),
      new Tip("저주의 촛불", "타오르는 촛불을 차례로 끄세요", "촛불이 그를 지킵니다. 타오르는 촛불만 골라 차례로 네 개를 끄면 저주가 그에게 돌아갑니다."),
      new Tip("돌기둥", "돌기둥 곁에 서서 돌진을 유인하세요", "돌기둥을 사이에 두거나 등지고 섰다가 돌진을 피하면 기둥에 머리를 박습니다."),
      new Tip("받아치기", "칼이 번쩍이는 순간 휘두르세요", "칼이 번쩍이는 순간 하쿠렌을 보며 공격을 휘두르면 칼을 받아칩니다. 두 번 받아치면 자세가 무너집니다."),
      new Tip("무릎 갑주", "두 무릎의 갑주를 모두 부수세요", "두 무릎의 갑주를 세 번씩 쳐서 모두 부수면 주저앉고, 가슴의 용암 심장이 드러납니다."),
      new Tip("별뿔", "돌격 뒤 땅에 박힌 뿔을 치세요", "돌격이 끝나면 뿔이 땅에 박힙니다. 빠져나오기 전에 머리를 세 번 치세요."),
      new Tip("공명 수정", "심장과 같은 색 수정을 치세요", "심장이 빛나는 색과 같은 색 수정을 세 번 이어서 치면 심장이 무너집니다. 틀리면 수정이 터집니다."),
      new Tip("박힌 주먹", "땅에 박힌 두 팔을 치세요", "용암 주먹과 대지 가르기 뒤에는 두 팔이 땅에 박힙니다. 빠지기 전에 세 번 치세요."),
      new Tip("심연의 눈동자", "눈동자가 내려온 동안 세 번 치세요", "눈동자를 맞히면 언제나 피해가 늘어납니다. 응시하려고 내려온 동안 모두 세 번 맞히면 눈이 멉니다. 응시가 끝나도 맞힌 횟수는 남습니다."),
      new Tip("달 조각", "달 조각 세 개를 모두 주우세요", "흩어진 달 조각 세 개를 사라지기 전에 모두 주우면 보름달이 떠올라 셀레네의 눈을 가립니다."),
      new Tip("별의 대검", "땅에 박힌 대검을 치세요", "별빛 대검 뒤에는 검이 땅에 박힙니다. 네 번 치면 무너집니다. 격노한 뒤에는 떨어진 별 셋을 쳐서 날개를 꺾으세요."),
   };
   /** What the last giant asks for once it rages. */
   private static final Tip WINGS = new Tip("떨어진 별", "떨어진 별을 쳐서 날개로 되돌려주세요", "");
   private static final String[] TONES = {"붉은색", "초록색", "푸른색"};

   private Flaws() {
   }

   /** Somewhere on a giant, or on something it called. bone is -1 for a place above the feet. */
   record Spot(int entity, int bone, Vec3 at, float r, int look) {
   }

   static final class Prop {
      final int id;
      final int kind;
      Vec3 at;
      float yaw;
      int state;
      int hits = 1;
      int life = -1;

      Prop(int id, int kind, Vec3 at, float yaw) {
         this.id = id;
         this.kind = kind;
         this.at = at;
         this.yaw = yaw;
      }
   }

   private static int count;
   /** What the blow that is being dealt right now has met. */
   private static Flaw met;
   private static Spot place;
   private static boolean guarded;
   private static boolean raw;
   private static final Map<UUID, long[]> swings = new HashMap<>();

   // ---- what every flaw can do --------------------------------------------------------------------------------------

   abstract static class Flaw {
      Arts.Play p;
      Tip tip;
      final List<Spot> spots = new ArrayList<>();
      final List<Prop> props = new ArrayList<>();
      int have;
      int need = 3;
      /** Ticks until it can be used again. */
      int rest = 50;
      Vec3 home;
      private Stage told;
      private int since;
      private final List<Object[]> later = new ArrayList<>();

      /** Once a tick, also while the giant is on its knees. */
      abstract void tick();

      void began(int which) {
      }

      /** What a blow is worth. spot is null when it met no weak place. */
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         return spot == null ? 1 : 1.4F;
      }

      void weak(ServerPlayer by, Spot spot) {
      }

      void struck(ServerPlayer by, Prop prop) {
      }

      void landed(Vec3 at) {
      }

      /** Every step of a charge; true stops it. */
      boolean runs(Vec3 at) {
         return false;
      }

      /** Somebody swings; true when that was the answer to something. */
      boolean answers(ServerPlayer by) {
         return false;
      }

      boolean spares(ServerPlayer one) {
         return false;
      }

      /** An art that would give somebody the chance they are waiting for, or -1. */
      int wish() {
         return -1;
      }

      void anger() {
      }

      void end() {
      }

      final boolean open() {
         return rest <= 0 && p.stun <= 0;
      }

      final void step() {
         if (home == null) {
            home = p.me();
         }
         if (rest > 0 && p.stun <= 0) {
            rest--;
         }
         for (int i = 0; i < later.size(); i++) {
            Object[] one = later.get(i);
            if ((Integer)one[0] <= p.clock) {
               later.remove(i--);
               ((Runnable)one[1]).run();
            }
         }
         for (int i = 0; i < props.size(); i++) {
            Prop one = props.get(i);
            if (one.life > 0 && --one.life == 0) {
               props.remove(i--);
               p.level.sendParticles(ParticleTypes.POOF, one.at.x, one.at.y + 0.8, one.at.z, 12, 0.3, 0.5, 0.3, 0.02);
            }
         }
         tick();
         if (!props.isEmpty()) {
            arrows();
         }
         tell();
      }

      final void in(int ticks, Runnable run) {
         later.add(new Object[] {p.clock + ticks, run});
      }

      final Spot spot(String bone, double x, double y, double z, double r, int look) {
         Body.Shape shape = Body.shape(p.number);
         int i = java.util.Arrays.asList(shape.head.bones).indexOf(bone);
         if (i < 0) {
            throw new IllegalStateException(bone);
         }
         return new Spot(p.boss.getId(), i, new Vec3(shape.head.rest[i * 3] + x, shape.head.rest[i * 3 + 1] + y, shape.head.rest[i * 3 + 2] + z), (float)r, look);
      }

      /** Part of the way from one joint to the next. */
      final Spot between(String bone, String next, double t, double r, int look) {
         Spot a = spot(bone, 0, 0, 0, r, look), b = spot(next, 0, 0, 0, r, look);
         return new Spot(a.entity, a.bone, a.at.lerp(b.at, t), a.r, look);
      }

      final Prop put(int kind, Vec3 at, int hits, int life) {
         Prop one = new Prop(++count, kind, at, p.dice.nextFloat() * 360);
         one.hits = hits;
         one.life = life;
         props.add(one);
         return one;
      }

      /** So many places spread around the middle of the field. */
      final List<Vec3> places(int n, double near, double far) {
         List<Vec3> out = new ArrayList<>();
         float turn = p.dice.nextFloat() * 360;
         for (int i = 0; i < n; i++) {
            Vec3 best = null;
            for (int k = 0; k < 14 && best == null; k++) {
               Vec3 at = Arts.Play.off(home, turn + 360F * i / n + (p.dice.nextFloat() - 0.5F) * 40, near + p.dice.nextDouble() * (far - near));
               Vec3 on = p.spot(at, 0, 1.5);
               if (Math.abs(on.y - home.y) < 1.7 && p.open(home.add(0, 1.4, 0), on.add(0, 1.4, 0))) {
                  best = on;
               }
            }
            out.add(best == null ? p.spot(home, near * 0.5, far) : best);
         }
         return out;
      }

      final void noise(Vec3 at, SoundEvent what, float loud, float pitch) {
         p.level.playSound(null, at.x, at.y + 1, at.z, what, SoundSource.PLAYERS, loud, pitch);
      }

      /** One step nearer. True when that was the last one. */
      final boolean step(Vec3 at) {
         have++;
         noise(at, SoundEvents.AMETHYST_BLOCK_CHIME, 2.2F, 0.7F + 0.5F * have / need);
         noise(at, SoundEvents.PLAYER_ATTACK_CRIT, 1.2F, 0.8F);
         return have >= need;
      }

      /** Found and used: the giant goes down. */
      final void win(String name, String words, int ticks, double soft) {
         have = 0;
         rest = REST;
         spots.clear();
         Arts.note("flaw");
         burst(3, p.number, p.me().add(0, Foes.ALL[p.number].size() * 0.9, 0), Vec3.ZERO, 0);
         p.expose(name, words, ticks, (float)soft);
      }

      /** Something flies from a place into the giant and then does its work. */
      final void fly(int kind, Vec3 from, Runnable then) {
         burst(2, kind, from, Vec3.ZERO, 13);
         noise(from, SoundEvents.TRIDENT_RETURN, 1.6F, 0.8F);
         in(13, then);
      }

      final void burst(int what, int kind, Vec3 at, Vec3 to, int ticks) {
         Burst message = new Burst(what, kind, p.boss.getId(), at, to, ticks);
         for (ServerPlayer one : p.level.players()) {
            if (one.distanceToSqr(p.boss) < 140 * 140) {
               Aetherfall.send(one, message);
            }
         }
      }

      /** Takes a share of its whole health, on somebody's account. */
      final void bite(ServerPlayer by, double share) {
         if (!p.boss.isAlive() || by == null || by.hasDisconnected()) {
            return;
         }
         raw = true;
         try {
            p.boss.invulnerableTime = 0;
            p.boss.hurtServer(p.level, p.level.damageSources().indirectMagic(by, by), (float)(share * p.boss.getMaxHealth() * Saga.toughness(p.boss)));
         } finally {
            raw = false;
         }
      }

      final void smash(Prop prop) {
         props.remove(prop);
         burst(1, prop.kind, prop.at, Vec3.ZERO, 0);
      }

      /** Stays bent down with its weapon in the ground for a while. */
      final void stuck(int ticks) {
         p.busy = ticks + 8;
         Foes.play(p.boss, Foes.STUCK, p.rage);
         noise(p.me(), SoundEvents.ANVIL_LAND, 1.4F, 0.5F);
         p.after(ticks, () -> Foes.play(p.boss, 0, p.rage));
      }

      private void arrows() {
         AABB all = new AABB(p.me(), p.me()).inflate(48, 16, 48);
         for (Projectile one : p.level.getEntitiesOfClass(Projectile.class, all, one -> one.getOwner() instanceof ServerPlayer && one.getDeltaMovement().lengthSqr() > 0.04)) {
            Vec3 to = one.position().add(one.getDeltaMovement()), from = one.position().subtract(one.getDeltaMovement().scale(0.5));
            for (Prop prop : props) {
               if (crosses(from, to, prop, 0.35)) {
                  one.discard();
                  struck((ServerPlayer)one.getOwner(), prop);
                  break;
               }
            }
         }
      }

      Spot find(ServerPlayer by, DamageSource source) {
         Spot best = null;
         double near = Double.MAX_VALUE;
         for (Spot one : spots) {
            if (one.look == RING || one.look == GLOW) {
               double off = miss(by, source, where(one)) - one.r - 0.3;
               if (off < 0 && off < near) {
                  near = off;
                  best = one;
               }
            }
         }
         return best;
      }

      final Vec3 where(Spot spot) {
         Entity on = spot.entity == p.boss.getId() ? p.boss : p.level.getEntity(spot.entity);
         return on == null ? spot.at : spot.bone < 0 ? on.position().add(spot.at) : Body.point(p.boss, p.number, spot.bone, spot.at);
      }

      Tip tip() {
         return tip;
      }

      String hint() {
         return tip().hint;
      }

      /** Tells everybody near what there is to see, when it changes and now and then for those who came later. */
      private void tell() {
         List<Thing> things = new ArrayList<>();
         for (Prop one : props) {
            things.add(new Thing(one.id, one.kind, one.at, one.yaw, one.state));
         }
         boolean quiet = spots.isEmpty() && things.isEmpty();
         Stage now = new Stage(p.number, p.boss.getId(), quiet ? "" : tip().name, quiet ? "" : hint(), quiet ? 0 : have, quiet ? 0 : need, List.copyOf(spots), things);
         if (!now.equals(told) || ++since > 40) {
            told = now;
            since = 0;
            for (ServerPlayer one : p.level.players()) {
               if (one.distanceToSqr(p.boss) < 140 * 140) {
                  Aetherfall.send(one, now);
               }
            }
         }
      }

      final void close() {
         spots.clear();
         props.clear();
         end();
         told = null;
         tell();
      }
   }

   // ---- meeting it --------------------------------------------------------------------------------------------------

   /** How far a blow passes from a place, or far away when it cannot have reached it. */
   private static double miss(ServerPlayer by, DamageSource source, Vec3 at) {
      Entity what = source.getDirectEntity();
      if (what == by) {
         double reach = source.is(Combat.TYPE) ? 40 : by.entityInteractionRange() + 0.7;
         Vec3 eye = by.getEyePosition(), way = by.getLookAngle();
         double along = Mth.clamp(at.subtract(eye).dot(way), 0, reach);
         return eye.add(way.scale(along)).distanceTo(at);
      }
      if (what instanceof Projectile) {
         Vec3 way = what.getDeltaMovement();
         double fast = way.length();
         if (fast < 0.05) {
            return what.position().distanceTo(at);
         }
         way = way.scale(1 / fast);
         double along = Mth.clamp(at.subtract(what.position()).dot(way), -fast - 0.5, fast + 1.5);
         return what.position().add(way.scale(along)).distanceTo(at);
      }
      return what == null ? 99 : what.position().distanceTo(at);
   }

   private static boolean crosses(Vec3 from, Vec3 to, Prop prop, double margin) {
      float[] bulk = BULK[prop.kind];
      double far = from.distanceTo(to);
      for (double d = 0; d <= far + 0.1; d += 0.15) {
         Vec3 q = from.lerp(to, far < 1.0E-6 ? 0 : Math.min(1, d / far));
         double x = q.x - prop.at.x, z = q.z - prop.at.z;
         if (q.y > prop.at.y - 0.3 && q.y < prop.at.y + bulk[1] + 0.3 && x * x + z * z < (bulk[0] + margin) * (bulk[0] + margin)) {
            return true;
         }
      }
      return false;
   }

   /** What a blow on a giant is worth. Called while the blow is on its way in. */
   static float strike(LivingEntity target, ServerPlayer by, DamageSource source) {
      met = null;
      place = null;
      guarded = false;
      Arts.Play play = Arts.of(target);
      if (play == null || raw) {
         return 1;
      }
      Spot spot = play.flaw.find(by, source);
      float force = play.flaw.force(by, source, spot);
      met = play.flaw;
      place = spot;
      guarded = force < 1;
      return force;
   }

   /** The blow went in. */
   static void landed(LivingEntity target, ServerPlayer by) {
      Flaw flaw = met;
      Spot spot = place;
      met = null;
      place = null;
      if (flaw != null && spot != null && !raw && flaw.p.boss == target && target.isAlive()) {
         flaw.burst(0, flaw.p.number, flaw.where(spot), Vec3.ZERO, 0);
         flaw.weak(by, spot);
      }
   }

   /** 3: a weak place was met, 4: a guard was in the way, 0: neither. Asked before landed. */
   static int style(LivingEntity target) {
      return met == null || met.p.boss != target ? 0 : place != null ? 3 : guarded ? 4 : 0;
   }

   /** Every swing of a player, at something or not. */
   public static void swung(LivingEntity who) {
      if (!(who instanceof ServerPlayer by) || by.isSpectator() || !by.isAlive()) {
         return;
      }
      long now = by.level().getGameTime();
      long[] last = swings.computeIfAbsent(by.getUUID(), key -> new long[] {-99, -99});
      if (now == last[0]) {
         return;
      }
      // holding the button down is no answer to anything
      boolean fresh = now - last[0] >= 6;
      last[0] = now;
      for (Arts.Play play : Arts.near(by, 60)) {
         Flaw flaw = play.flaw;
         if (fresh && flaw.answers(by)) {
            last[1] = now;
            return;
         }
         if (now - last[1] < 5) {
            continue;
         }
         double reach = Aetherfall.id(by.getMainHandItem()) > 0 ? 14 : REACH;
         Vec3 eye = by.getEyePosition();
         for (Prop prop : flaw.props) {
            if (crosses(eye, eye.add(by.getLookAngle().scale(reach)), prop, 0.25)) {
               last[1] = now;
               flaw.struck(by, prop);
               break;
            }
         }
      }
   }

   static void forget(UUID player) {
      swings.remove(player);
   }

   private static double flat(Vec3 a, Vec3 b) {
      double x = a.x - b.x, z = a.z - b.z;
      return Math.sqrt(x * x + z * z);
   }

   // ---- one for each --------------------------------------------------------------------------------------------------

   static Flaw make(int number) {
      Flaw flaw = switch (number) {
         case 0 -> new Knee();
         case 1 -> new Guard();
         case 2 -> new Comet();
         case 3 -> new Bearer();
         case 4 -> new Anchors();
         case 5 -> new Swords();
         case 6 -> new Mirrors();
         case 7 -> new Frost();
         case 8 -> new Thorns();
         case 9 -> new Candles();
         case 10 -> new Pillars();
         case 11 -> new Parry();
         case 12 -> new Plates();
         case 13 -> new Antlers();
         case 14 -> new Crystals();
         case 15 -> new Fists();
         case 16 -> new Eye();
         case 17 -> new Moon();
         default -> new Fallen();
      };
      flaw.tip = TIPS[number];
      return flaw;
   }

   /** 0: one knee is cracked, now the left, now the right. */
   private static final class Knee extends Flaw {
      private int side;
      private int turn;

      Knee() {
         need = 4;
      }

      @Override
      void tick() {
         if (p.stun > 0) {
            if (spots.isEmpty()) {
               spots.add(spot("chest", 0, 0.05, 0.20, 1.2, RING));
            }
            return;
         }
         if (!open()) {
            spots.clear();
            turn = 0;
         } else if (turn-- <= 0) {
            turn = 260;
            side ^= 1;
            spots.clear();
            spots.add(spot(side == 0 ? "shin.L" : "shin.R", 0, 0, 0.07, 0.75, RING));
         }
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (p.stun <= 0 && step(where(spot))) {
            win("무릎이 꺾였다", "가슴의 핵이 드러났습니다", 110, 1.35);
         }
      }
   }

   /** 1: nothing gets past the shield of his oath from in front. */
   private static final class Guard extends Flaw {
      Guard() {
         need = 4;
      }

      @Override
      void tick() {
         if (!open()) {
            spots.clear();
         } else if (spots.isEmpty()) {
            spots.add(new Spot(p.boss.getId(), -1, Vec3.ZERO, (float)(Body.girth(p.boss, p.number) + 2.4), ARC));
         }
      }

      private double turned(ServerPlayer by) {
         return Math.abs(Mth.wrapDegrees(p.to(by.position()) - p.boss.yBodyRot));
      }

      @Override
      Spot find(ServerPlayer by, DamageSource source) {
         return open() && !spots.isEmpty() && turned(by) > 112 ? spots.getFirst() : null;
      }

      @Override
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         if (spot != null) {
            return 1.35F;
         }
         if (open() && turned(by) < 62) {
            noise(by.position(), SoundEvents.SHIELD_BLOCK.value(), 0.8F, 0.7F);
            return 0.65F;
         }
         return 1;
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (step(p.me())) {
            win("맹세가 깨졌다", "방패가 사라졌습니다. 어디서든 치세요", 100, 1.5);
         }
      }
   }

   /** 2: a star she throws can be sent back to her. */
   private static final class Comet extends Flaw {
      private Arts.Zone star;

      Comet() {
         need = 2;
      }

      @Override
      void tick() {
         if (star != null && star.over) {
            star = null;
            rest = Math.max(rest, 90);
         }
         spots.clear();
         if (star != null && star.back == null) {
            spots.add(new Spot(p.boss.getId(), -1, new Vec3(star.x, star.y, star.z).subtract(p.me()), 1.3F, FLASH));
         }
         if (open() && star == null && p.busy <= 0 && p.prey != null && p.prey.distanceToSqr(p.boss) > 16) {
            p.again();
            p.busy = 52;
            p.swing(Foes.CAST, 26);
            star = p.hurl(Arts.Play.off(p.me().add(0, 1.35, 0), p.aim, 2.4), p.prey, 0.46, 3.5, 30, 1.5, null);
            noise(p.me(), SoundEvents.BEACON_POWER_SELECT, 2, 1.5F);
         }
      }

      @Override
      boolean answers(ServerPlayer by) {
         if (star == null || star.back != null || star.age < 12) {
            return false;
         }
         Vec3 at = new Vec3(star.x, star.y, star.z), way = at.subtract(by.getEyePosition());
         if (way.length() > 4.6 || way.length() > 1.3 && way.normalize().dot(by.getLookAngle()) < 0.45) {
            return false;
         }
         star.over = true;
         Arts.change(star, 1);
         star = p.hurl(at, p.boss, 1.15, 40, 1, 0, by);
         noise(at, SoundEvents.SHIELD_BLOCK.value(), 1.4F, 1.5F);
         noise(at, SoundEvents.TRIDENT_RETURN, 1.6F, 1.2F);
         star.then = () -> {
            bite(by, 0.02);
            if (p.boss.isAlive() && step(p.me())) {
               win("별이 떨어졌다", "하늘에서 떨어졌습니다. 지금 공격하세요", 110, 1.5);
            } else {
               rest = 60;
            }
         };
         return true;
      }
   }

   /** 3: one of the dead carries his soul back to him. */
   private static final class Bearer extends Flaw {
      private Mob soul;
      private int late;

      Bearer() {
         need = 1;
         rest = 90;
      }

      @Override
      void tick() {
         if (soul == null) {
            spots.clear();
            if (open() && p.busy <= 0) {
               raise();
            }
            return;
         }
         Vec3 at = soul.position();
         if (!soul.isAlive()) {
            soul = null;
            spots.clear();
            fly(SOUL, at.add(0, 1.1, 0), () -> win("영혼을 되찾지 못했다", "텅 빈 몸이 무너집니다. 지금 공격하세요", 110, 1.5));
            return;
         }
         if (p.stun > 0) {
            return;
         }
         soul.setTarget(null);
         if (p.clock % 10 == 0) {
            soul.getNavigation().moveTo(p.boss, 0.66);
         }
         if (p.clock % 5 == 0) {
            p.level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 2, 0.2, 0.4, 0.2, 0.02);
         }
         if (flat(at, p.me()) < Body.girth(p.boss, p.number) + 1.2 || ++late > 700) {
            p.level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 1, at.z, 40, 0.5, 0.8, 0.5, 0.06);
            soul.discard();
            soul = null;
            spots.clear();
            p.boss.heal(p.boss.getMaxHealth() * 0.03F);
            p.call(1, "영혼을 되찾다", "체력을 되찾았습니다. 다음 망자는 먼저 쓰러뜨리세요");
            noise(p.me(), SoundEvents.SOUL_ESCAPE.value(), 3, 0.6F);
            rest = 260;
         }
      }

      private void raise() {
         Mob one = EntityTypes.HUSK.create(p.level, EntitySpawnReason.MOB_SUMMONED);
         if (one == null) {
            return;
         }
         Vec3 at = p.spot(p.me(), 14, 18);
         if (flat(at, p.me()) < 7) {
            at = p.spot(p.me(), 8, 14);
         }
         one.snapTo(at.x, at.y, at.z, p.to(at) + 180, 0);
         one.addTag("afAdd");
         one.addTag("afSeen");
         one.removeAllGoals(goal -> true);
         one.setSilent(true);
         AttributeInstance most = one.getAttribute(Attributes.MAX_HEALTH);
         if (most != null) {
            most.setBaseValue(10 + 2 * Foes.ALL[p.number].level());
         }
         one.setHealth(one.getMaxHealth());
         one.addEffect(new MobEffectInstance(MobEffects.GLOWING, 1200, 0, false, false));
         p.level.addFreshEntity(one);
         soul = one;
         late = 0;
         spots.add(new Spot(one.getId(), -1, new Vec3(0, 1.1, 0), 0.9F, PREY));
         noise(at, SoundEvents.SOUL_ESCAPE.value(), 3, 0.9F);
         p.level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.6, at.z, 30, 0.4, 0.6, 0.4, 0.04);
      }

      @Override
      void end() {
         if (soul != null && soul.isAlive()) {
            soul.discard();
         }
         soul = null;
      }
   }

   /** 4: the rifts she walks through hang on two arrows. */
   private static final class Anchors extends Flaw {
      private int drawn;

      Anchors() {
         need = 2;
      }

      @Override
      void began(int which) {
         if (which == 0 || which == 1 || which == 3 || which == 5) {
            drawn = which == 5 ? 92 : which == 1 ? 36 : 24;
         }
      }

      @Override
      void tick() {
         spots.clear();
         if (p.stun > 0) {
            return;
         }
         if (drawn > 0) {
            drawn--;
            spots.add(spot("hand.L", 0, 0, 0, 0.9, RING));
         }
         if (open() && props.isEmpty()) {
            have = 0;
            for (Vec3 at : places(2, 6, 10)) {
               put(ANCHOR, at, 2, 520);
               noise(at, SoundEvents.TRIDENT_HIT_GROUND, 1.5F, 0.7F);
            }
         }
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (!open()) {
            return;
         }
         burst(0, p.number, prop.at.add(0, 1.2, 0), Vec3.ZERO, 0);
         noise(prop.at, SoundEvents.AMETHYST_BLOCK_HIT, 1.6F, 0.8F);
         if (--prop.hits > 0) {
            return;
         }
         smash(prop);
         if (step(prop.at)) {
            Vec3 at = p.spot(prop.at, 1.5, 3.5);
            p.drop();
            p.puff();
            p.boss.teleportTo(at.x, at.y, at.z);
            p.puff();
            win("균열이 닫혔다", "균열에서 튕겨 나왔습니다. 지금 공격하세요", 110, 1.5);
         }
      }
   }

   /** 5: the swords that rained down answer to whoever strikes them. */
   private static class Swords extends Flaw {
      int wait = 170;
      int kind = SWORD;

      @Override
      void began(int which) {
         if (open() && props.isEmpty() && (which == 0 || which == 3 || which == 5)) {
            wait = which == 0 ? 52 : 76;
         }
      }

      @Override
      void tick() {
         if (p.stun > 0) {
            props.clear();
            return;
         }
         if (open() && props.isEmpty() && --wait <= 0) {
            wait = 230;
            for (int i = have; i < need; i++) {
               Vec3 at = p.spot(p.prey(), 3.5, 8.5);
               put(kind, at, 1, 330);
               noise(at, kind == SWORD ? SoundEvents.ANVIL_LAND : SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.3F);
               p.level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.1, at.z, 14, 0.4, 0.05, 0.4, 0.05);
            }
         }
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (!open()) {
            return;
         }
         props.remove(prop);
         noise(prop.at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.3F);
         fly(kind, prop.at.add(0, 1, 0), () -> {
            bite(by, kind == SWORD ? 0.015 : 0.01);
            if (p.boss.isAlive() && p.stun <= 0 && step(p.me())) {
               done();
            }
         });
      }

      void done() {
         props.clear();
         win("왕관이 떨어졌다", "왕의 검이 왕을 꿰뚫었습니다. 지금 공격하세요", 110, 1.5);
      }
   }

   /** 6: his own light, turned round. */
   private static final class Mirrors extends Flaw {
      Mirrors() {
         need = 1;
      }

      @Override
      void tick() {
         if (p.stun > 0) {
            return;
         }
         if (!open()) {
            return;
         }
         if (props.isEmpty()) {
            for (Vec3 at : places(2, 7, 9.5)) {
               Prop one = put(MIRROR, at, 1, -1);
               one.yaw = p.to(at);                                  // looks away from the middle
               noise(at, SoundEvents.BELL_BLOCK, 1, 0.6F);
            }
         }
         spots.clear();
         for (Prop one : props) {
            if (one.state > 0) {
               one.yaw = (float)Math.toDegrees(Math.atan2(one.at.x - p.boss.getX(), p.boss.getZ() - one.at.z));
               if (Arts.lit(p, one.at, 1.3)) {
                  burst(5, p.number, one.at.add(0, 1.8, 0), Vec3.ZERO, 16);
                  noise(one.at, SoundEvents.BEACON_ACTIVATE, 2, 1.6F);
                  props.clear();
                  win("태양이 눈을 멀게 했다", "제 빛에 눈이 멀었습니다. 지금 공격하세요", 110, 1.5);
                  return;
               }
               if (--one.hits <= 0) {
                  one.state = 0;
                  one.yaw += 180;
               }
            }
         }
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (open() && prop.state == 0) {
            prop.state = 1;
            prop.hits = 460;
            noise(prop.at, SoundEvents.BELL_BLOCK, 1.6F, 1.4F);
            burst(0, p.number, prop.at.add(0, 1.8, 0), Vec3.ZERO, 0);
         }
      }

      @Override
      int wish() {
         for (Prop one : props) {
            if (one.state > 0) {
               return p.rage && p.dice.nextBoolean() ? 3 : 0;
            }
         }
         return -1;
      }

      @Override
      String hint() {
         for (Prop one : props) {
            if (one.state > 0) {
               return "거울이 그를 비춥니다. 빛줄기를 기다리세요";
            }
         }
         return tip.hint;
      }
   }

   /** 7: ice that a fire can take from her. */
   private static final class Frost extends Flaw {
      private int warm;

      Frost() {
         need = 1;
      }

      @Override
      void tick() {
         if (!open()) {
            spots.clear();
            return;
         }
         if (props.isEmpty()) {
            for (Vec3 at : places(3, 6.5, 10)) {
               put(BRAZIER, at, 0, -1);
            }
         }
         if (spots.isEmpty()) {
            spots.add(new Spot(p.boss.getId(), -1, new Vec3(0, 0.1, 0), (float)(Body.girth(p.boss, p.number) + 0.9), GLOW));
         }
         boolean near = false;
         for (Prop one : props) {
            if (one.state > 0) {
               near |= flat(one.at, p.me()) < 6.2;
               if (--one.hits <= 0) {
                  one.state = 0;
                  noise(one.at, SoundEvents.FIRE_EXTINGUISH, 1, 1);
               }
            }
         }
         if (near && ++warm % 4 == 0) {
            p.level.sendParticles(ParticleTypes.CLOUD, p.boss.getX(), p.boss.getY() + 3, p.boss.getZ(), 8, 1, 1.6, 1, 0.03);
         }
         if (!near) {
            warm = 0;
         } else if (warm > 16) {
            warm = 0;
            for (Prop one : props) {
               one.state = 0;
            }
            noise(p.me(), SoundEvents.GLASS_BREAK, 3, 0.6F);
            noise(p.me(), SoundEvents.FIRE_EXTINGUISH, 2, 0.7F);
            win("얼음 갑옷이 녹았다", "갑옷 없이 얼어붙었습니다. 지금 공격하세요", 110, 1.5);
         }
      }

      @Override
      Spot find(ServerPlayer by, DamageSource source) {
         return null;
      }

      @Override
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         return open() ? 0.7F : 1;
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (open() && prop.state == 0) {
            prop.state = 1;
            prop.hits = 420;
            noise(prop.at, SoundEvents.FIRECHARGE_USE, 1.4F, 0.9F);
            p.level.sendParticles(ParticleTypes.FLAME, prop.at.x, prop.at.y + 1.5, prop.at.z, 24, 0.3, 0.3, 0.3, 0.05);
         }
      }

      @Override
      String hint() {
         for (Prop one : props) {
            if (one.state > 0) {
               return "불붙은 화로 곁으로 유인하세요";
            }
         }
         return tip.hint;
      }
   }

   /** 8: the jungle holds whatever leaps into it. */
   private static final class Thorns extends Flaw {
      Thorns() {
         need = 1;
      }

      @Override
      void tick() {
         if (open() && props.isEmpty()) {
            for (Vec3 at : places(3, 6, 10)) {
               put(THORN, at, 1, -1);
               noise(at, SoundEvents.EVOKER_FANGS_ATTACK, 0.7F, 0.6F);
            }
         }
      }

      private Prop close(Vec3 at, double far) {
         for (Prop one : props) {
            if (flat(one.at, at) < far) {
               return one;
            }
         }
         return null;
      }

      @Override
      void landed(Vec3 at) {
         Prop one = open() ? close(at, BULK[THORN][0] + 1.7) : null;
         if (one != null) {
            smash(one);
            props.clear();
            noise(at, SoundEvents.SWEET_BERRY_BUSH_BREAK, 2, 0.5F);
            win("가시덤불에 걸렸다", "덤불에 묶였습니다. 지금 공격하세요", 110, 1.5);
         }
      }

      @Override
      int wish() {
         return open() && close(p.prey(), 4.6) != null && flat(p.prey(), p.me()) > 2 ? 1 : -1;
      }
   }

   /** 9: four candles stand between him and every blade. */
   private static final class Candles extends Flaw {
      private int burns;

      Candles() {
         need = 4;
      }

      @Override
      void tick() {
         if (!open()) {
            spots.clear();
            props.clear();
            return;
         }
         if (props.isEmpty()) {
            have = 0;
            for (Vec3 at : places(4, 5.5, 8.5)) {
               put(CANDLE, at, 1, -1);
            }
            next();
         }
         if (spots.isEmpty()) {
            spots.add(new Spot(p.boss.getId(), -1, new Vec3(0, 0.1, 0), (float)(Body.girth(p.boss, p.number) + 0.9), GLOW));
         }
         if (--burns <= 0) {
            next();
         }
      }

      /** Another of those that are not out yet begins to burn. */
      private void next() {
         burns = 220;
         List<Prop> left = new ArrayList<>();
         for (Prop one : props) {
            if (one.state != 2) {
               if (one.state == 0) {
                  left.add(one);
               }
               one.state = 0;
            }
         }
         if (left.isEmpty()) {
            for (Prop one : props) {
               if (one.state == 0) {
                  left.add(one);
               }
            }
         }
         if (!left.isEmpty()) {
            Prop one = left.get(p.dice.nextInt(left.size()));
            one.state = 1;
            noise(one.at, SoundEvents.FIRECHARGE_USE, 0.8F, 1.5F);
         }
      }

      @Override
      Spot find(ServerPlayer by, DamageSource source) {
         return null;
      }

      @Override
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         return open() ? 0.7F : 1;
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (!open() || prop.state != 1) {
            return;
         }
         prop.state = 2;
         noise(prop.at, SoundEvents.CANDLE_EXTINGUISH, 2, 0.8F);
         p.level.sendParticles(ParticleTypes.SMOKE, prop.at.x, prop.at.y + 1.8, prop.at.z, 16, 0.1, 0.2, 0.1, 0.02);
         burst(0, p.number, prop.at.add(0, 1.7, 0), Vec3.ZERO, 0);
         if (step(prop.at)) {
            for (Prop one : props) {
               burst(2, SOUL, one.at.add(0, 1.7, 0), Vec3.ZERO, 13);
            }
            win("저주가 되돌아왔다", "촛불이 모두 꺼졌습니다. 지금 공격하세요", 110, 1.5);
         } else {
            next();
         }
      }
   }

   /** 10: stone that his own charge breaks on. */
   private static final class Pillars extends Flaw {
      Pillars() {
         need = 1;
      }

      @Override
      void tick() {
         if (open() && props.isEmpty()) {
            for (Vec3 at : places(3, 8, 11)) {
               put(PILLAR, at, 1, -1);
               noise(at, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.6F);
               p.level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 24, 0.9, 0.1, 0.9, 0.05);
            }
         }
      }

      @Override
      boolean runs(Vec3 at) {
         if (!open()) {
            return false;
         }
         for (Prop one : props) {
            if (flat(one.at, at) < Body.girth(p.boss, p.number) * 0.55 + BULK[PILLAR][0] + 0.4) {
               smash(one);
               props.clear();
               noise(at, SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
               win("기둥에 머리를 박았다", "정신을 잃었습니다. 지금 공격하세요", 120, 1.5);
               return true;
            }
         }
         return false;
      }

      @Override
      int wish() {
         if (!open() || flat(p.prey(), p.me()) < 5.5) {
            return -1;
         }
         for (Prop one : props) {
            // the prey stands by a pillar, or behind it
            if (flat(one.at, p.prey()) < 5) {
               return 0;
            }
         }
         return -1;
      }
   }

   /** 11: the one who draws first can still be answered. */
   private static final class Parry extends Flaw {
      private final List<int[]> moments = new ArrayList<>();
      private final Map<UUID, Integer> safe = new HashMap<>();

      Parry() {
         need = 2;
         rest = 20;
      }

      private void moment(int lands) {
         moments.add(new int[] {p.clock + lands - 10, p.clock + lands + 1});
      }

      @Override
      void began(int which) {
         moments.clear();
         if (open()) {
            switch (which) {
               case 0 -> moment(18);
               case 1 -> {
                  moment(21);
                  moment(36);
               }
               case 2 -> {
                  moment(20);
                  moment(48);
               }
               default -> {
               }
            }
         }
      }

      private boolean now() {
         if (!open()) {
            return false;
         }
         Foes.Live live = Foes.live(p.boss);
         if (live != null && live.blow > 0 && live.blow <= 10) {
            return true;
         }
         for (int[] one : moments) {
            if (p.clock >= one[0] && p.clock <= one[1]) {
               return true;
            }
         }
         return false;
      }

      @Override
      void tick() {
         boolean before = !spots.isEmpty();
         spots.clear();
         if (now()) {
            spots.add(spot("held.R", 0, 0, 0, 1.0, FLASH));
            if (!before) {
               noise(p.me(), SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 1.8F);
            }
         }
         moments.removeIf(one -> p.clock > one[1]);
      }

      @Override
      boolean answers(ServerPlayer by) {
         if (!now() || flat(by.position(), p.me()) > 15) {
            return false;
         }
         Vec3 way = Body.nearest(p.boss, by.getEyePosition()).subtract(by.getEyePosition());
         if (way.length() > 1.5 && way.normalize().dot(by.getLookAngle()) < 0.4) {
            return false;
         }
         moments.clear();
         spots.clear();
         safe.put(by.getUUID(), p.clock + 20);
         Foes.Live live = Foes.live(p.boss);
         if (live != null) {
            live.blow = 0;
         }
         p.drop();
         Vec3 at = by.getEyePosition().add(by.getLookAngle().scale(1.2));
         burst(4, p.number, at, Vec3.ZERO, 0);
         noise(at, SoundEvents.ANVIL_LAND, 1.2F, 1.9F);
         noise(at, SoundEvents.SHIELD_BLOCK.value(), 1.4F, 1.3F);
         if (step(at)) {
            win("자세가 무너졌다", "칼을 두 번 받아쳤습니다. 지금 공격하세요", 110, 1.5);
         } else {
            p.busy = 34;
            p.call(3, "받아치기", "한 번 더 받아치면 무너집니다");
            p.hold(Foes.STUN, 26);
         }
         return true;
      }

      @Override
      boolean spares(ServerPlayer one) {
         return safe.getOrDefault(one.getUUID(), -1) >= p.clock;
      }
   }

   /** 12: both plates must break before the heart lies open. */
   private static final class Plates extends Flaw {
      private final int[] left = {3, 3};

      Plates() {
         need = 6;
      }

      @Override
      void tick() {
         if (p.stun > 0) {
            if (spots.isEmpty()) {
               spots.add(spot("chest", 0, 0.05, 0.20, 1.4, RING));
            }
            return;
         }
         spots.clear();
         if (!open()) {
            left[0] = left[1] = 3;
            return;
         }
         for (int i = 0; i < 2; i++) {
            if (left[i] > 0) {
               spots.add(spot(i == 0 ? "shin.L" : "shin.R", 0, 0, 0.09, 0.85, RING));
            }
         }
      }

      @Override
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         return spot == null ? 1 : p.stun > 0 ? 1.5F : 1.25F;
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (p.stun > 0) {
            return;
         }
         int i = spot.bone == spot("shin.L", 0, 0, 0, 1, RING).bone ? 0 : 1;
         boolean done = step(where(spot));
         if (--left[i] == 0) {
            burst(1, PILLAR, where(spot), Vec3.ZERO, 0);
            noise(where(spot), SoundEvents.SHIELD_BREAK.value(), 2, 0.6F);
         }
         if (done) {
            win("갑주가 부서졌다", "가슴의 용암 심장을 노리세요", 130, 1.35);
         }
      }
   }

   /** Something that stays in the ground after an art, until it is pulled out again. */
   private abstract static class Caught extends Flaw {
      private int left;

      final void caught(int ticks) {
         if (rest <= 0 && p.stun <= 0) {
            have = 0;
            left = ticks;
            stuck(ticks);
         }
      }

      abstract void show();

      abstract void fell();

      @Override
      void tick() {
         spots.clear();
         if (left > 0) {
            left--;
            if (p.stun <= 0) {
               show();
            }
            if (left == 0) {
               have = 0;
            }
         }
      }

      @Override
      void anger() {
         left = 0;
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (left > 0 && step(where(spot))) {
            left = 0;
            fell();
         }
      }
   }

   /** 13: antlers that dig into the ground when a charge has missed. */
   private static final class Antlers extends Caught {
      private int runs;
      private boolean ran;

      @Override
      void began(int which) {
         runs = which == 0 ? 1 : which == 3 ? 3 : 0;
         ran = false;
      }

      @Override
      void tick() {
         super.tick();
         if (runs > 0) {
            if (p.dashing > 0) {
               ran = true;
            } else if (ran) {
               ran = false;
               if (--runs == 0) {
                  caught(96);
               }
            }
         }
      }

      @Override
      void show() {
         spots.add(spot("head", 0, 0.10, 0, 1.3, RING));
      }

      @Override
      void fell() {
         win("별뿔이 부러졌다", "뿔의 빛이 꺼졌습니다. 지금 공격하세요", 110, 1.5);
      }

      @Override
      int wish() {
         return rest <= 0 && have == 0 && p.clock % 2 == 0 && flat(p.prey(), p.me()) > 3 ? 0 : -1;
      }
   }

   /** 14: three crystals, and a heart that shows which one it answers to. */
   private static final class Crystals extends Flaw {
      private int tone;

      @Override
      void tick() {
         if (!open()) {
            spots.clear();
            return;
         }
         if (props.isEmpty()) {
            have = 0;
            int k = 0;
            for (Vec3 at : places(3, 6, 8.5)) {
               put(CRYSTAL, at, 1, -1).state = k++;
               noise(at, SoundEvents.AMETHYST_CLUSTER_PLACE, 1.6F, 0.7F);
            }
            tone = p.dice.nextInt(3);
         }
         spots.clear();
         spots.add(spot("core", 0, 0, 0, 1.1, 10 + tone));
      }

      @Override
      void struck(ServerPlayer by, Prop prop) {
         if (!open()) {
            return;
         }
         burst(0, p.number, prop.at.add(0, 1.4, 0), Vec3.ZERO, 0);
         if (prop.state == tone) {
            burst(6, tone, prop.at.add(0, 1.4, 0), Vec3.ZERO, 14);
            tone = (tone + 1 + p.dice.nextInt(2)) % 3;
            if (step(prop.at)) {
               props.clear();
               win("수정 심장이 무너졌다", "공명이 깨졌습니다. 지금 공격하세요", 110, 1.5);
            }
         } else {
            have = 0;
            noise(prop.at, SoundEvents.GLASS_BREAK, 1.6F, 0.7F);
            p.circle(prop.at, 3.2, 22, Arts.SPIKE, 0.6);
            tone = p.dice.nextInt(3);
         }
      }

      @Override
      String hint() {
         return "심장이 " + TONES[tone] + "으로 빛납니다. 같은 색 수정을 치세요";
      }
   }

   /** 15: fists that went too deep. */
   private static final class Fists extends Caught {
      @Override
      void began(int which) {
         if (which == 0) {
            p.after(28, () -> caught(52));
         } else if (which == 4) {
            p.after(54, () -> caught(52));
         }
      }

      @Override
      void show() {
         spots.add(between("armL.L", "hand.L", 0.52, 1.2, RING));
         spots.add(between("armL.R", "hand.R", 0.52, 1.2, RING));
      }

      @Override
      void fell() {
         win("바위 주먹이 부서졌다", "두 팔을 쓰지 못합니다. 지금 공격하세요", 110, 1.5);
      }

      @Override
      int wish() {
         return rest <= 0 && p.clock % 3 == 0 && flat(p.prey(), p.me()) < 10 ? 0 : -1;
      }
   }

   /** 16: the eye is always worth a blow, and when it comes down to stare it can be blinded. */
   private static final class Eye extends Flaw {
      private int from;
      private int until;
      private int long_;

      @Override
      void began(int which) {
         if (rest <= 0 && which == 0) {
            from = p.clock + 6;
            until = p.clock + 108;
         } else if (rest <= 0 && which == 4) {
            from = p.clock + 28;
            until = p.clock + 80;
         }
         if (which == 0) {
            long_ = 0;
         }
      }

      private boolean down() {
         return p.stun <= 0 && p.clock >= from && p.clock < until;
      }

      @Override
      void tick() {
         long_++;
         spots.clear();
         if (p.stun > 0) {
            return;
         }
         // what was hit stays hit until the next stare
         spots.add(spot("iris", 0, 0, 0.40, 1.35, down() ? RING : GLOW));
      }

      @Override
      float force(ServerPlayer by, DamageSource source, Spot spot) {
         return spot == null ? 1 : 1.5F;
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (!down()) {
            noise(where(spot), SoundEvents.SLIME_ATTACK, 1.6F, 0.6F);
            return;
         }
         p.level.sendParticles(ParticleTypes.SQUID_INK, where(spot).x, where(spot).y, where(spot).z, 12, 0.4, 0.4, 0.4, 0.08);
         if (step(where(spot))) {
            until = 0;
            win("눈이 멀었다", "눈을 감은 동안 마음껏 공격하세요", 120, 1.5);
         }
      }

      @Override
      int wish() {
         return rest <= 0 && long_ > 160 ? 0 : -1;
      }
   }

   /** 17: gather the pieces and the moon is whole again, for a moment. */
   private static final class Moon extends Flaw {
      private int left;

      @Override
      void tick() {
         if (p.stun > 0) {
            props.clear();
            return;
         }
         if (left <= 0) {
            if (open() && props.isEmpty()) {
               left = 360;
               have = 0;
               for (Vec3 at : places(3, 9, 13)) {
                  put(MOON, at, 1, -1);
                  noise(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.8F);
               }
               p.call(1, "흩어진 달", tip.hint);
            }
            return;
         }
         if (--left == 0) {
            props.clear();
            rest = 160;
            have = 0;
            return;
         }
         for (Prop one : new ArrayList<>(props)) {
            for (ServerPlayer who : p.players()) {
               if (flat(who.position(), one.at) < 1.7 && Math.abs(who.getY() - one.at.y) < 2.5) {
                  props.remove(one);
                  burst(2, MOON, one.at.add(0, 1, 0), Vec3.ZERO, 13);
                  if (step(one.at)) {
                     left = 0;
                     win("보름달이 떠올랐다", "달빛에 눈이 멀었습니다. 지금 공격하세요", 120, 1.5);
                     return;
                  }
                  break;
               }
            }
         }
      }

      @Override
      String hint() {
         return left > 0 ? tip.hint + " (" + (left + 19) / 20 + "초)" : tip.hint;
      }
   }

   /** 18: first the sword he cannot pull out, then, once he rages, the stars he brought down with him. */
   private static final class Fallen extends Swords {
      private int left;

      Fallen() {
         need = 4;
         kind = STAR;
      }

      @Override
      Tip tip() {
         return p.rage ? WINGS : tip;
      }

      @Override
      void began(int which) {
         if (p.rage) {
            if (open() && props.isEmpty() && (which == 1 || which == 4)) {
               wait = 60;
            }
         } else if (which == 0 && rest <= 0) {
            p.after(56, () -> {
               have = 0;
               left = 92;
               stuck(92);
            });
         }
      }

      @Override
      void tick() {
         spots.clear();
         if (p.rage) {
            need = 3;
            super.tick();
         } else if (left > 0) {
            left--;
            if (p.stun <= 0) {
               spots.add(spot("held.R", 0, 0, 0, 1.4, RING));
            }
         }
      }

      @Override
      void anger() {
         left = 0;
         have = 0;
         rest = 60;
         spots.clear();
      }

      @Override
      void weak(ServerPlayer by, Spot spot) {
         if (left > 0 && step(where(spot))) {
            left = 0;
            win("별의 대검을 놓쳤다", "검을 잃고 무릎을 꿇었습니다. 지금 공격하세요", 110, 1.5);
         }
      }

      @Override
      void done() {
         props.clear();
         win("날개가 꺾였다", "하늘이 그를 놓았습니다. 지금 공격하세요", 130, 1.6);
      }

      @Override
      int wish() {
         return !p.rage && rest <= 0 && p.clock % 3 == 0 && flat(p.prey(), p.me()) < 12 ? 0 : -1;
      }
   }

   // ---- messages ------------------------------------------------------------------------------------------------------

   record Thing(int id, int kind, Vec3 at, float yaw, int state) {
   }

   /** Everything there is to see about the flaw of one giant right now. */
   record Stage(int boss, int entity, String name, String hint, int have, int need, List<Spot> spots, List<Thing> things) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Stage> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("flaw"));
      static final StreamCodec<FriendlyByteBuf, Stage> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.boss);
         buf.writeVarInt(m.entity);
         buf.writeUtf(m.name);
         buf.writeUtf(m.hint);
         buf.writeByte(m.have);
         buf.writeByte(m.need);
         buf.writeByte(m.spots.size());
         for (Spot one : m.spots) {
            buf.writeVarInt(one.entity);
            buf.writeByte(one.bone);
            place(buf, one.at);
            buf.writeFloat(one.r);
            buf.writeByte(one.look);
         }
         buf.writeByte(m.things.size());
         for (Thing one : m.things) {
            buf.writeVarInt(one.id);
            buf.writeByte(one.kind);
            place(buf, one.at);
            buf.writeFloat(one.yaw);
            buf.writeByte(one.state);
         }
      }, buf -> {
         int boss = buf.readByte(), entity = buf.readVarInt();
         String name = buf.readUtf(64), hint = buf.readUtf(128);
         int have = buf.readByte(), need = buf.readByte();
         List<Spot> spots = new ArrayList<>();
         for (int n = buf.readByte(); n > 0; n--) {
            spots.add(new Spot(buf.readVarInt(), buf.readByte(), place(buf), buf.readFloat(), buf.readByte()));
         }
         List<Thing> things = new ArrayList<>();
         for (int n = buf.readByte(); n > 0; n--) {
            things.add(new Thing(buf.readVarInt(), buf.readByte(), place(buf), buf.readFloat(), buf.readByte()));
         }
         return new Stage(boss, entity, name, hint, have, need, spots, things);
      });

      @Override
      public CustomPacketPayload.Type<Stage> type() {
         return TYPE;
      }
   }

   /** what: 0 a weak place was hit, 1 something broke, 2 something flies into the giant, 3 it goes down, 4 a blade was turned aside, 5 light thrown back at it, 6 a crystal answers its heart. */
   record Burst(int what, int kind, int entity, Vec3 at, Vec3 to, int ticks) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Burst> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("flaw_burst"));
      static final StreamCodec<FriendlyByteBuf, Burst> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.what);
         buf.writeByte(m.kind);
         buf.writeVarInt(m.entity);
         place(buf, m.at);
         place(buf, m.to);
         buf.writeByte(m.ticks);
      }, buf -> new Burst(buf.readByte(), buf.readByte(), buf.readVarInt(), place(buf), place(buf), buf.readByte()));

      @Override
      public CustomPacketPayload.Type<Burst> type() {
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
}
