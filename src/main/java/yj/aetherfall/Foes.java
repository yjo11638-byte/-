package yj.aetherfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

/**
 * The bosses. The data pack still decides when a boss attacks and how much it hurts; this class tells every client which
 * move belongs to that attack and where the warning marks lie, and gives a boss its entrance and its rage.
 */
public final class Foes {
   /** Order of the moves in a message. */
   static final String[] MOVES = {"idle", "walk", "rush", "slam", "cast", "line", "nova", "shoot", "blink", "rise", "roar", "fall", "sweep", "thrust", "stomp"};
   static final int RUSH = 2, SLAM = 3, CAST = 4, LINE = 5, NOVA = 6, SHOOT = 7, BLINK = 8, RISE = 9, ROAR = 10, FALL = 11, SWEEP = 12, THRUST = 13, STOMP = 14, KEEP = 127;
   static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> SKILL =
      net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Aetherfall.at("boss_skill"));
   private static final int ENTRANCE = 50;
   private static final int ANGER = 46;

   /** plan: tick and move of every attack in boss/b&lt;n&gt;.mcfunction; + marks the ones a raging boss adds. */
   record Kind(String model, String moves, String name, String place, int level, int color, float size, String plan) {
   }

   static final Kind[] ALL = {
      new Kind("sentinel", "heavy", "타락한 파수꾼", "무너진 유적", 3, 0x35FFD9, 4.3F, "c60 r100 s112 c30+ s140+"),
      new Kind("valgar", "heavy", "강철맹세 발가르", "발가르의 산채", 4, 0xFF5030, 3.8F, "c45 r90 s102 s130+ c150+"),
      new Kind("seraphine", "caster", "별을 잃은 세라핀", "별빛 첨탑", 5, 0x73CCFF, 3.6F, "c40 l95 c120+ s150+"),
      new Kind("morgas", "scythe", "망각의 군주 모르가스", "거인의 묘지", 7, 0x4DFFCC, 4.3F, "c40 c80 s120 s150+ l180+"),
      new Kind("neria", "archer", "균열의 사냥꾼 네리아", "균열의 성채", 9, 0xCC59FF, 3.4F, "l40 b80 c110 b130+ s145+"),
      new Kind("aldric", "heavy", "망국의 왕 알드릭", "왕의 대성채", 6, 0xFFD94D, 4.3F, "c30 r70 s82 n120 s160+ s185+"),
      new Kind("setra", "caster", "태양왕 세트라", "태양의 대신전", 8, 0xFFA01A, 4.5F, "o25 c60 l100 n135 o160+ c180+"),
      new Kind("iskaria", "caster", "얼음 여왕 이스카리아", "얼음 궁전", 6, 0x99E6FF, 4.3F, "o30 c65 s100 n130+ s165+"),
      new Kind("kaan", "dual", "밀림의 수호자 카안", "밀림의 고대 사원", 7, 0x66FF59, 3.8F, "r30 s40 l70 b100 s115 o140+ c155+"),
      new Kind("malakai", "caster", "검은 주교 말라카이", "검은 대성당", 8, 0xA04DFF, 4.4F, "o35 c70 n110 l140+ s170+"),
      new Kind("bron", "heavy", "투신 브론", "투신의 원형투기장", 9, 0xFF6626, 4.7F, "r25 s36 r70 s81 n110 s135+ s150+"),
      new Kind("hakuren", "katana", "벚꽃 검귀 하쿠렌", "벚꽃 천탑", 10, 0xFF99CC, 3.7F, "b20 s28 o50 b80 l88 b110+ s118+ c138+"),
      new Kind("ignis", "heavy", "재앙의 군주 이그니스", "재앙의 요새", 12, 0xFF4A10, 5.1F, "o25 r55 s66 c100 n130 l160 s185+ o205+ s222+"),
      new Kind("stag_lord", "stag", "별의 수호령 엘드린", "별빛 평원의 제단", 10, 0x8CCCFF, 4.4F, "r25 s36 c65 o100 n130+ s160+ c178+"),
      new Kind("prism_lord", "prism", "수정 심장 프리즈마", "수정 협곡의 심장", 11, 0xFF80F0, 4.4F, "o20 s60 l90 o115 s140+ o165+"),
      new Kind("tyrant_lord", "brute", "용암 폭군 바르칸", "잿불 황야의 왕좌", 12, 0xFF7A1A, 5.3F, "r25 s36 l70 n105 s140 s165+ s185+"),
      new Kind("eye_lord", "eye", "심연의 눈 오르보스", "심연 늪의 눈", 12, 0x33E6D0, 4.5F, "o20 o36 c70 l110 n140+ o170+"),
      new Kind("empress_lord", "caster", "달서리 여제 셀레네", "달서리 고원의 초승달", 13, 0xC8DCFF, 4.9F, "c20 s55 o85 n120 s150+ s180+"),
      new Kind("fallen_lord", "heavy", "추락한 하늘 아스테리온", "천공의 거점", 13, 0xFFD060, 6.5F, "o20 r45 s56 c85 n115 l145 o170+ s195+ s220+ c245+"),
   };

   private static final int[][] TICKS = new int[ALL.length][];
   private static final int[][] PLAY = new int[ALL.length][];
   private static final boolean[][] RAGE = new boolean[ALL.length][];
   private static final Map<UUID, Live> live = new HashMap<>();
   private static final Set<UUID> marks = new HashSet<>();

   static {
      for (int i = 0; i < ALL.length; i++) {
         String[] steps = ALL[i].plan.split(" ");
         TICKS[i] = new int[steps.length];
         PLAY[i] = new int[steps.length];
         RAGE[i] = new boolean[steps.length];
         for (int k = 0; k < steps.length; k++) {
            RAGE[i][k] = steps[k].endsWith("+");
            int at = Integer.parseInt(steps[k].replaceAll("\\D", ""));
            int move = switch (steps[k].charAt(0)) {
               case 'r' -> RUSH;
               case 's' -> SLAM;
               case 'c' -> CAST;
               case 'l' -> LINE;
               case 'n' -> NOVA;
               case 'o' -> SHOOT;
               default -> BLINK;
            };
            PLAY[i][k] = move;
            // shots leave the hand and rushes set off at their tick, marks are laid at theirs
            TICKS[i][k] = at - (move == SHOOT ? 10 : move == BLINK ? 7 : move == RUSH ? 3 : 0);
         }
      }
   }

   private Foes() {
   }

   private static final class Live {
      int number;
      boolean rage;
      int held;
      int seen;
      /** A plain blow on its way: ticks until it lands, which one, and how long the arm rests afterwards. */
      int blow;
      int kind;
      int rest;
      int count;
   }

   private static boolean landing;

   /** A giant that wants to hit first swings. True keeps the hit from landing at once. */
   public static boolean swings(Mob boss, Entity target) {
      if (landing) {
         return false;
      }
      int number = number(boss);
      if (number < 0) {
         return false;
      }
      Live now = live.get(boss.getUUID());
      if (now == null || now.blow > 0 || now.rest > 0 || now.held > 0 || boss.isNoAi()) {
         return true;
      }
      double wide = boss.getBbWidth() * 0.5, away = Math.sqrt(sq(target.getX() - boss.getX()) + sq(target.getZ() - boss.getZ()));
      now.count++;
      now.kind = away < wide + 0.9 && now.count % 2 == 0 ? STOMP : now.count % 3 == 0 ? THRUST : SWEEP;
      now.blow = now.kind == STOMP ? 18 : 20;
      now.held = now.blow + 6;
      now.rest = now.rage ? 38 : 46;
      play(boss, now.kind, now.rage);
      boss.level().playSound(null, boss.getX(), boss.getY() + 2, boss.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, net.minecraft.sounds.SoundSource.HOSTILE, 1.2F, 0.45F);
      return true;
   }

   /** The blow lands on whoever still stands in its way. */
   private static void land(ServerLevel level, Mob boss, Live now) {
      net.minecraft.world.item.component.AttackRange range = boss.getActiveItem().get(net.minecraft.core.component.DataComponents.ATTACK_RANGE);
      double wide = boss.getBbWidth() * 0.5, far = wide + (range == null ? 0.9 : range.effectiveMaxRange(boss)) + (now.kind == THRUST ? 2.4 : now.kind == STOMP ? 0.8 : 1.3);
      double yaw = Math.toRadians(boss.yBodyRot), ax = -Math.sin(yaw), az = Math.cos(yaw);
      landing = true;
      try {
         for (net.minecraft.world.entity.LivingEntity one : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, boss.getBoundingBox().inflate(far, 1.5, far),
            entity -> entity.isAlive() && (entity == boss.getTarget() || entity instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()))) {
            double x = one.getX() - boss.getX(), z = one.getZ() - boss.getZ(), away = Math.sqrt(x * x + z * z), ahead = x * ax + z * az;
            boolean hit = away <= far + one.getBbWidth() * 0.5 && switch (now.kind) {
               case STOMP -> one.getY() < boss.getY() + 1.4;
               case THRUST -> ahead > 0 && Math.abs(x * az - z * ax) < wide + 0.6;
               default -> away < wide || ahead > away * -0.15;
            };
            if (hit && boss.hasLineOfSight(one)) {
               boss.doHurtTarget(level, one);
            }
         }
      } finally {
         landing = false;
      }
      if (now.kind == STOMP) {
         level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.1, boss.getZ(), 26, wide + 0.7, 0.05, wide + 0.7, 0.03);
         level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 0.6F, 0.6F);
      }
   }

   /** Harm that comes from standing somewhere, not from an enemy. */
   public static boolean shrugs(Entity entity, net.minecraft.world.damagesource.DamageSource source) {
      return (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING) || source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)
         || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS) || source.is(net.minecraft.world.damagesource.DamageTypes.FALL)) && number(entity) >= 0;
   }

   private static double sq(double v) {
      return v * v;
   }

   /** Which boss a mob is, from the tag its spawn function gave it; -1 for everything else. */
   static int number(Entity entity) {
      Set<String> tags = entity.entityTags();
      if (tags.contains("afBoss")) {
         for (int i = 0; i < ALL.length; i++) {
            if (tags.contains("afB" + i)) {
               return i;
            }
         }
      }
      return -1;
   }

   /** Whether a boss is awake close by. */
   static boolean near(Entity entity, double far) {
      return !entity.level().getEntitiesOfClass(Mob.class, entity.getBoundingBox().inflate(far), mob -> mob.isAlive() && mob.entityTags().contains("afBoss")).isEmpty();
   }

   static void tick(MinecraftServer server) {
      Scoreboard board = server.getScoreboard();
      Objective clock = board.getObjective("af_bt");
      if (clock == null) {
         return;
      }
      long time = server.getTickCount();
      Set<UUID> present = new HashSet<>();
      Set<UUID> laid = new HashSet<>();
      for (ServerLevel level : server.getAllLevels()) {
         if (level.players().isEmpty()) {
            continue;
         }
         for (Mob boss : level.getEntities(EntityTypeTest.forClass(Mob.class), mob -> mob.isAlive() && mob.entityTags().contains("afBoss"))) {
            int number = number(boss);
            if (number < 0) {
               continue;
            }
            present.add(boss.getUUID());
            Live now = live.get(boss.getUUID());
            var score = board.getOrCreatePlayerScore(boss, clock);
            if (now == null) {
               now = new Live();
               now.number = number;
               now.rage = boss.entityTags().contains("afP2");
               live.put(boss.getUUID(), now);
               // blows can be seen coming and avoided now, so the ones that land weigh more
               net.minecraft.world.entity.ai.attributes.AttributeInstance force = boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
               if (force != null) {
                  force.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(Aetherfall.at("heavy_blow"), 0.35, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
               }
               if (boss.addTag("afMet") && !now.rage) {
                  score.set(-ENTRANCE);
                  boss.setNoAi(true);
                  boss.setInvulnerable(true);
                  boss.addTag("afWake");
                  face(level, boss);
                  now.seen = 3;
               }
            }
            int at = score.get();
            // the entrance is sent once the mob itself has reached the clients
            if (now.seen > 0 && --now.seen == 0) {
               play(boss, RISE, now.rage);
            }
            if (at >= -4 && boss.entityTags().contains("afWake")) {
               boss.removeTag("afWake");
               boss.setNoAi(false);
               boss.setInvulnerable(false);
            }
            if (!now.rage && boss.entityTags().contains("afP2")) {
               now.rage = true;
               score.set(-ANGER);
               now.held = 40;
               play(boss, ROAR, true);
            }
            for (int k = 0; k < TICKS[number].length; k++) {
               if (TICKS[number][k] == at && (now.rage || !RAGE[number][k])) {
                  int move = PLAY[number][k];
                  play(boss, move, now.rage);
                  now.blow = 0;
                  now.held = move == SLAM || move == CAST || move == LINE ? 30 : move == NOVA ? 42 : move == SHOOT ? 14 : now.held;
               }
            }
            if (now.rest > 0) {
               now.rest--;
            }
            if (now.blow > 0 && --now.blow == 0) {
               land(level, boss, now);
            }
            // a giant keeps its feet in front of its prey instead of standing on it
            net.minecraft.world.entity.LivingEntity prey = boss.getTarget();
            if (prey != null && sq(prey.getX() - boss.getX()) + sq(prey.getZ() - boss.getZ()) < sq(boss.getBbWidth() * 0.5 + 1.5)) {
               boss.getNavigation().stop();
            }
            if (now.held > 0) {
               now.held--;
               boss.getNavigation().stop();
               Vec3 speed = boss.getDeltaMovement();
               boss.setDeltaMovement(speed.x * 0.2, speed.y, speed.z * 0.2);
            }
            if ((time + boss.getId()) % 20 == 0) {
               play(boss, KEEP, now.rage);
            }
         }
         for (Marker mark : level.getEntities(EntityTypeTest.forClass(Marker.class), entity -> !entity.entityTags().isEmpty())) {
            Set<String> tags = mark.entityTags();
            int kind = tags.contains("afBlast") ? 0 : tags.contains("afNova") ? 1 : tags.contains("afOrb") ? 2 : -1;
            if (kind < 0) {
               continue;
            }
            laid.add(mark.getUUID());
            if (marks.add(mark.getUUID())) {
               lay(level, mark, kind, tags);
            } else if (kind == 2) {
               continue;
            }
         }
      }
      live.keySet().retainAll(present);
      marks.retainAll(laid);
   }

   /** A waking boss looks at whoever woke it. */
   private static void face(ServerLevel level, Mob boss) {
      net.minecraft.world.entity.player.Player near = level.getNearestPlayer(boss, 48);
      if (near != null) {
         float yaw = (float)Math.toDegrees(Math.atan2(boss.getX() - near.getX(), near.getZ() - boss.getZ()));
         boss.setYRot(yaw);
         boss.setYBodyRot(yaw);
         boss.setYHeadRot(yaw);
      }
   }

   private static void lay(ServerLevel level, Marker mark, int kind, Set<String> tags) {
      int boss = 0;
      int size = 3;
      for (String tag : tags) {
         if (tag.startsWith("af_")) {
            String[] parts = tag.substring(3).split("_");
            if (kind == 0) {
               size = Integer.parseInt(parts[0].substring(1));
               boss = Integer.parseInt(parts[1]);
            } else {
               boss = Integer.parseInt(parts[0].substring(1));
            }
         }
      }
      Sign sign = new Sign(kind, boss, size, mark.position(), mark.getYRot(), mark.getXRot());
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(mark) < 4096.0) {
            Aetherfall.send(player, sign);
         }
      }
   }

   private static void play(Mob boss, int move, boolean rage) {
      Aetherfall.around(boss, new Act(boss.getId(), move, rage));
   }

   static void clear() {
      live.clear();
      marks.clear();
   }

   /** A boss starts a move; KEEP only repeats whether it rages, for players who came later. */
   record Act(int entity, int move, boolean rage) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Act> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("act"));
      static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeVarInt(m.entity);
         buf.writeByte(m.move);
         buf.writeBoolean(m.rage);
      }, buf -> new Act(buf.readVarInt(), buf.readByte(), buf.readBoolean()));

      @Override
      public CustomPacketPayload.Type<Act> type() {
         return TYPE;
      }
   }

   /** A warning on the ground or a shot in the air. kind: 0 circle, 1 ring that is safe inside, 2 orb. */
   record Sign(int kind, int boss, int size, Vec3 at, float yaw, float pitch) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Sign> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("sign"));
      static final StreamCodec<FriendlyByteBuf, Sign> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.kind);
         buf.writeByte(m.boss);
         buf.writeByte(m.size);
         buf.writeDouble(m.at.x);
         buf.writeDouble(m.at.y);
         buf.writeDouble(m.at.z);
         buf.writeFloat(m.yaw);
         buf.writeFloat(m.pitch);
      }, buf -> new Sign(buf.readByte(), buf.readByte(), buf.readByte(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat()));

      @Override
      public CustomPacketPayload.Type<Sign> type() {
         return TYPE;
      }
   }

   /** For the checks: the attacks as (tick, move, only in rage). */
   static List<int[]> plan(int number) {
      List<int[]> out = new ArrayList<>();
      for (String step : ALL[number].plan.split(" ")) {
         out.add(new int[] {Integer.parseInt(step.replaceAll("\\D", "")), step.charAt(0), step.endsWith("+") ? 1 : 0});
      }
      return out;
   }
}
