package yj.aetherfall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;

/**
 * Where the giants are fought. In every lair stands a gate of fog; behind it lies a field of its own for each boss, drawn like
 * the towns and big enough for something that is taller than a house.
 */
public final class Arena {
   public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, Aetherfall.at("arena"));
   /** Every field has a square of this many blocks to itself; the biomes of the dimension follow the same squares. */
   static final int APART = 2048;
   /** Plans with this number and above are fields, the ones below are towns. */
   static final int FIRST = 100;
   /** How near a gate has to be to let somebody through, and how near it is shown. */
   static final double REACH = 3.4, SEEN = 72;
   /** A boss wakes when somebody comes this close, or after this many ticks. */
   private static final int WAKE = 34, PATIENCE = 160;
   /** Ticks without anybody left before a boss lies down again. */
   private static final int ALONE = 160;
   private static final int GIVE_UP = 20 * 40, HUM = 24;
   /** What a gate says: open, asleep after a victory, somebody fights behind it, the way back, sealed. */
   static final int OPEN = 0, ASLEEP = 1, FOUGHT = 2, BACK = 3, SEALED = 4;

   private static final Towns.Plan[] PLANS = new Towns.Plan[Foes.ALL.length];
   private static final Map<Integer, Fight> fights = new HashMap<>();
   private static final Map<UUID, Trip> trips = new HashMap<>();
   private static final Map<UUID, Integer> shown = new HashMap<>();
   private static final Map<UUID, Integer> fresh = new HashMap<>();

   private Arena() {
   }

   /** One battle. from is the marker of the lair whose gate was used, or null. */
   private static final class Fight {
      final int number, since;
      UUID boss, from;
      /** Who died in this battle; their friends win it for them too. */
      final Set<UUID> fallen = new HashSet<>();
      int alone;
      boolean over;

      Fight(int number, int since, UUID from) {
         this.number = number;
         this.since = since;
         this.from = from;
      }
   }

   /** number is -1 on the way back. */
   private record Trip(int number, int since, Vec3 from, ResourceKey<Level> to, Vec3 at, float yaw, UUID lair, boolean wakes, CompletableFuture<?> land) {
   }

   private record Gate(int number, Vec3 at, int state, int left, UUID lair) {
   }

   // ---- the fields themselves --------------------------------------------------------------------------------------

   static synchronized Towns.Plan plan(int number) {
      if (PLANS[number] == null) {
         try {
            PLANS[number] = new Towns.Plan("arena/" + Foes.ALL[number].model());
         } catch (java.io.IOException e) {
            throw new IllegalStateException("[aetherfall] cannot read the field of " + Foes.ALL[number].model(), e);
         }
      }
      return PLANS[number];
   }

   static Towns.Site site(int number) {
      Towns.Plan plan = plan(number);
      return new Towns.Site(FIRST + number, number * APART + APART / 2 - plan.sx / 2, APART / 2 - plan.sz / 2, 0, 0);
   }

   /** Whose square this is, or -1. */
   static int number(double x, double z) {
      int n = Mth.floor(x / APART);
      return n >= 0 && n < Foes.ALL.length && z >= 0 && z < APART ? n : -1;
   }

   /** Called for every new chunk of the dimension. */
   public static void shape(ChunkAccess chunk) {
      int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ(), n = number(x, z);
      if (n >= 0 && Math.abs(x - n * APART - APART / 2) < 160 && Math.abs(z - APART / 2) < 160) {
         Towns.Site site = site(n);
         if (site.outside(x, z) <= 0) {
            Towns.stamp(site, chunk);
         }
      }
   }

   static Vec3 spot(int number, String what) {
      int[] at = plan(number).ints(what);
      Towns.Site site = site(number);
      return new Vec3(site.x() + at[0] + 0.5, at[1], site.z() + at[2] + 0.5);
   }

   /** Blocks from the middle to the edge of the open floor. */
   static int reach(int number) {
      return plan(number).ints("reach")[0];
   }

   /** Nobody digs in the fields; what lies there belongs to the giants. */
   static boolean forbids(Player player, Level level) {
      return level.dimension() == DIM && !player.hasInfiniteMaterials();
   }

   // ---- from tick to tick -----------------------------------------------------------------------------------------

   static void tick(MinecraftServer server) {
      ServerLevel land = server.getLevel(DIM);
      if (land == null) {
         return;
      }
      int now = server.getTickCount();
      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
         travel(player, now);
         called(player, now);
         if (player.level() == land && player.getY() < 60 && !player.isSpectator() && !player.getAbilities().flying) {
            int n = number(player.getX(), player.getZ());
            if (n >= 0) {
               put(player, land, spot(n, "spawn"), 180);
            }
         }
      }
      if (now % 5 == 0) {
         gates(server, now);
      }
      if (!land.players().isEmpty() || !fights.isEmpty()) {
         watch(land, now);
      }
   }

   /** The battles: a giant wakes, stays on its field, and is gone when nobody is left. */
   private static void watch(ServerLevel land, int now) {
      if (now % 10 == 0) {
         // somebody came back to a battle that was going on when the world was closed
         for (Mob boss : land.getEntities(EntityTypeTest.forClass(Mob.class), mob -> mob.isAlive() && mob.entityTags().contains("afBoss"))) {
            int n = Foes.number(boss);
            Fight fight = fights.get(n);
            if (n < 0 || n != number(boss.getX(), boss.getZ())) {
               continue;
            }
            if (fight == null) {
               fight = new Fight(n, now, null);
               for (String tag : boss.entityTags()) {
                  if (tag.startsWith("afFrom")) {
                     fight.from = UUID.fromString(tag.substring(6));
                  }
               }
               fight.boss = boss.getUUID();
               fights.put(n, fight);
            } else if (fight.boss != null && !fight.boss.equals(boss.getUUID())) {
               boss.discard();
            }
         }
      }
      for (Fight fight : new ArrayList<>(fights.values())) {
         int n = fight.number;
         Vec3 middle = spot(n, "middle");
         if (now % 100 == 0 || now == fight.since) {
            land.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(middle)), 6);
         }
         List<ServerPlayer> here = land.players().stream().filter(one -> number(one.getX(), one.getZ()) == n && !one.isSpectator()).toList();
         boolean living = here.stream().anyMatch(ServerPlayer::isAlive);
         fight.alone = living || trips.values().stream().anyMatch(trip -> trip.number == n) ? 0 : fight.alone + 1;
         if (fight.boss == null) {
            if (fight.alone > ALONE) {
               fights.remove(n);
            } else if (living && (now - fight.since > PATIENCE || here.stream().anyMatch(one -> flat(one.position(), middle) < WAKE))) {
               wake(land, fight, middle);
            }
            continue;
         }
         Entity boss = land.getEntity(fight.boss);
         if (boss instanceof Mob mob && mob.isAlive()) {
            for (ServerPlayer one : here) {
               if (!one.isAlive() && fight.fallen.add(one.getUUID())) {
                  Saga.page(one).putInt("lost", n + 1);
                  Saga.touch(one);
               }
            }
            if (fight.alone > ALONE) {
               vanish(land, mob);
               fights.remove(n);
            } else if (flat(mob.position(), middle) > reach(n) + 5 || mob.getY() < middle.y - 7) {
               mob.teleportTo(middle.x, middle.y, middle.z);
            }
         } else if (boss != null || living) {
            // it fell
            fights.remove(n);
            rest(land, fight);
            for (ServerPlayer one : here) {
               one.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, false));
            }
         } else if (fight.alone > ALONE) {
            fights.remove(n);
         }
      }
   }

   private static double flat(Vec3 a, Vec3 b) {
      return Math.hypot(a.x - b.x, a.z - b.z);
   }

   private static void wake(ServerLevel land, Fight fight, Vec3 middle) {
      land.getServer().getCommands().performPrefixedCommand(land.getServer().createCommandSourceStack().withLevel(land).withPosition(middle).withSuppressedOutput(),
         "function aetherfall:boss/spawn" + fight.number);
      for (Mob boss : land.getEntities(EntityTypeTest.forClass(Mob.class), mob -> mob.isAlive() && mob.entityTags().contains("afB" + fight.number) && number(mob.getX(), mob.getZ()) == fight.number)) {
         if (fight.from != null) {
            boss.addTag("afFrom" + fight.from);
         }
         fight.boss = boss.getUUID();
      }
   }

   private static void vanish(ServerLevel land, Mob boss) {
      boss.ejectPassengers();
      land.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY() + 2, boss.getZ(), 60, 1, 2, 1, 0.05);
      for (Mob add : land.getEntities(EntityTypeTest.forClass(Mob.class), mob -> (mob.entityTags().contains("afAdd") || mob.entityTags().contains("afMinion")) && mob.distanceToSqr(boss) < 128 * 128)) {
         add.discard();
      }
      boss.discard();
   }

   /** After a victory the lair sleeps for a day of the game. */
   private static void rest(ServerLevel land, Fight fight) {
      Objective wait = land.getScoreboard().getObjective("af_wait");
      if (fight.from != null && wait != null) {
         land.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(fight.from.toString()), wait).set((int)land.getServer().overworld().getGameTime() + 24000);
      }
   }

   /** The altar of the sky and the journal call a boss without a lair. */
   private static void called(ServerPlayer player, int now) {
      if (player.entityTags().contains("afCall0")) {
         player.removeTag("afCall0");
         begin(player, 0, null, now);
      }
   }

   // ---- the gates ------------------------------------------------------------------------------------------------

   private static void gates(MinecraftServer server, int now) {
      Objective wait = server.getScoreboard().getObjective("af_wait");
      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
         ServerLevel level = player.level();
         List<Gate> near = new ArrayList<>();
         if (level.dimension() == DIM) {
            int n = number(player.getX(), player.getZ());
            if (n >= 0) {
               near.add(new Gate(n, spot(n, "gate"), BACK, 0, null));
               if (!fights.containsKey(n)) {
                  near.add(new Gate(n, spot(n, "middle").add(0, 0, -8), BACK, 0, null));
               }
            }
         } else {
            for (Marker mark : level.getEntities(EntityTypeTest.forClass(Marker.class), player.getBoundingBox().inflate(SEEN), mark -> mark.entityTags().contains("afLair") || mark.entityTags().contains("afAltar"))) {
               Set<String> tags = mark.entityTags();
               if (tags.contains("afAltar")) {
                  int keys = 0;
                  for (int i = 13; i <= 17; i++) {
                     keys += player.entityTags().contains("afKey" + i) ? 1 : 0;
                  }
                  near.add(new Gate(18, mark.position(), fights.containsKey(18) ? FOUGHT : keys == 5 ? OPEN : Saga.page(player).getIntOr("lost", 0) == 19 ? ASLEEP : SEALED, keys == 5 ? 0 : keys, null));
                  continue;
               }
               int n = lair(tags);
               if (n < 0 || tags.contains("afBusy")) {
                  continue;
               }
               var score = wait == null ? null : server.getScoreboard().getPlayerScoreInfo(mark, wait);
               int left = score == null ? 0 : score.value() - (int)server.overworld().getGameTime();
               near.add(new Gate(n, mark.position(), fights.containsKey(n) ? FOUGHT : left > 0 ? ASLEEP : OPEN, Math.max(0, left), mark.getUUID()));
            }
         }
         if (!near.isEmpty() || shown.getOrDefault(player.getUUID(), 0) > 0) {
            if (now % 10 == 0 || near.size() != shown.getOrDefault(player.getUUID(), 0)) {
               Aetherfall.send(player, new Gates(near.stream().map(gate -> new Mist(gate.number, gate.at, gate.state)).toArray(Mist[]::new)));
            }
            shown.put(player.getUUID(), near.size());
         }
         if (!player.isAlive() || player.isSpectator() || trips.containsKey(player.getUUID())) {
            continue;
         }
         for (Gate gate : near) {
            if (flat(player.position(), gate.at) < REACH && Math.abs(player.getY() - gate.at.y) < 4) {
               stand(player, gate, now);
               break;
            }
         }
      }
   }

   private static void stand(ServerPlayer player, Gate gate, int now) {
      if (now < fresh.getOrDefault(player.getUUID(), 0)) {
         return;
      }
      Foes.Kind kind = Foes.ALL[gate.number];
      boolean goes = gate.state != SEALED;
      if (now % 10 == 0 && !(gate.number == 18 && gate.state == SEALED)) {
         String line = switch (gate.state) {
            case OPEN -> kind.name() + "  ·  웅크리면 안개 너머로 들어갑니다 (권장 Lv." + kind.level() + ")";
            case ASLEEP -> gate.number == 18 ? "웅크리면 두고 온 물건을 찾으러 들어갑니다" : kind.name() + "  ·  " + (gate.left / 1200 + 1) + "분 뒤 다시 깨어납니다";
            case FOUGHT -> kind.name() + "  ·  싸움이 벌어지고 있습니다. 웅크리면 함께 싸웁니다";
            default -> "웅크리면 들어온 곳으로 돌아갑니다";
         };
         player.sendOverlayMessage(Component.literal(line).withColor(gate.state == ASLEEP ? 0xB0B0B8 : kind.color()));
      }
      if (goes && player.isShiftKeyDown()) {
         if (gate.state == BACK) {
            back(player, now);
         } else {
            begin(player, gate.number, gate, now);
         }
      }
   }

   private static int lair(Set<String> tags) {
      for (int i = 1; i < Saga.LAIR.length; i++) {
         if (Saga.LAIR[i] != null && tags.contains("af_" + Saga.LAIR[i])) {
            return i;
         }
      }
      return -1;
   }

   // ---- through the fog ------------------------------------------------------------------------------------------

   static void begin(ServerPlayer player, int number, Gate gate, int now) {
      ServerLevel land = player.level().getServer().getLevel(DIM);
      if (land == null || trips.containsKey(player.getUUID()) || player.level() == land) {
         return;
      }
      remember(player);
      Vec3 at = spot(number, "spawn");
      go(player, new Trip(number, now, player.position(), DIM, at, 180, gate == null || gate.state != OPEN ? null : gate.lair, gate == null || gate.state == OPEN, load(land, spot(number, "middle"), 6)), gate == null || gate.state != ASLEEP);
   }

   /** Where the way back leads. */
   private static void remember(ServerPlayer player) {
      CompoundTag page = Saga.page(player), door = new CompoundTag();
      door.putString("in", player.level().dimension().identifier().toString());
      door.putDouble("x", player.getX());
      door.putDouble("y", player.getY());
      door.putDouble("z", player.getZ());
      door.putFloat("yaw", player.getYRot());
      page.put("door", door);
      Saga.touch(player);
   }

   static void back(ServerPlayer player, int now) {
      CompoundTag door = Saga.page(player).getCompoundOrEmpty("door");
      MinecraftServer server = player.level().getServer();
      ServerLevel to = door.isEmpty() ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(door.getStringOr("in", "minecraft:overworld"))));
      Vec3 at;
      if (to == null || to.dimension() == DIM) {
         // somebody who came another way goes to the port, or to where the world begins
         to = server.overworld();
         at = Vec3.atBottomCenterOf(Towns.site(0) != null ? Towns.site(0).door() : to.getLevelData().getRespawnData().pos());
      } else {
         at = new Vec3(door.getDoubleOr("x", 0), door.getDoubleOr("y", 100), door.getDoubleOr("z", 0));
      }
      go(player, new Trip(-1, now, player.position(), to.dimension(), at, door.getFloatOr("yaw", 0) + 180, null, false, load(to, at, 4)), true);
   }

   private static CompletableFuture<?> load(ServerLevel level, Vec3 at, int far) {
      return level.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(at)), far);
   }

   private static void go(ServerPlayer player, Trip trip, boolean loud) {
      trips.put(player.getUUID(), trip);
      Aetherfall.send(player, new Veil(0, Math.max(0, trip.number)));
      player.level().playSound(null, player.blockPosition(), loud ? SoundEvents.PORTAL_TRIGGER : SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 0.5F, 0.7F);
   }

   private static void travel(ServerPlayer player, int now) {
      Trip trip = trips.get(player.getUUID());
      if (trip == null) {
         return;
      }
      int age = now - trip.since;
      if (!player.isAlive() || age > GIVE_UP || flat(player.position(), trip.from) > 8) {
         trips.remove(player.getUUID());
         Aetherfall.send(player, new Veil(2, 0));
         return;
      }
      if (age < HUM || !trip.land.isDone()) {
         return;
      }
      trips.remove(player.getUUID());
      ServerLevel to = player.level().getServer().getLevel(trip.to);
      if (to == null) {
         return;
      }
      if (trip.number >= 0) {
         Fight fight = fights.get(trip.number);
         // a sleeping lair may still be visited, for whatever was left behind there
         if (fight == null && trip.wakes) {
            fights.put(trip.number, new Fight(trip.number, now, trip.lair));
         }
         if (trip.number == 0) {
            Combat.score(player, "raid", 1200);
         }
      }
      put(player, to, trip.at, trip.yaw);
      if (trip.number < 0) {
         Saga.page(player).remove("door");
         if (Saga.page(player).getIntOr("lost", 0) == number(trip.from.x, trip.from.z) + 1) {
            Saga.page(player).remove("lost");
         }
         Saga.touch(player);
      }
      player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 4, true, false));
      fresh.put(player.getUUID(), now + 50);
      Aetherfall.send(player, new Veil(1, Math.max(0, trip.number)));
      to.playSound(null, BlockPos.containing(trip.at), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.2F, 1.4F);
   }

   private static void put(ServerPlayer player, ServerLevel to, Vec3 at, float yaw) {
      player.stopRiding();
      Vec3 free = Waystone.aside(player, to, at, yaw);
      player.teleportTo(to, free.x, free.y, free.z, Set.of(), Mth.wrapDegrees(yaw), 0, true);
      player.setDeltaMovement(Vec3.ZERO);
      player.resetFallDistance();
   }

   /** The administrator's way: straight to a field, as if through its gate. */
   static void visit(ServerPlayer player, int number) {
      ServerLevel land = player.level().getServer().getLevel(DIM);
      Vec3 at = spot(number, "spawn");
      trips.remove(player.getUUID());
      if (player.level() != land) {
         remember(player);
      }
      fights.computeIfAbsent(number, n -> new Fight(n, player.level().getServer().getTickCount(), null));
      load(land, spot(number, "middle"), 6);
      put(player, land, at, 180);
   }

   /** Whether somebody stands on the same field as this giant, however wide that is. */
   static boolean shares(ServerPlayer player, Entity boss) {
      return player.level() == boss.level() && boss.level().dimension() == DIM && number(player.getX(), player.getZ()) == number(boss.getX(), boss.getZ());
   }

   /** Those who died fighting this giant and have not come back yet. */
   static List<ServerPlayer> fallen(Entity boss) {
      List<ServerPlayer> out = new ArrayList<>();
      for (Fight fight : fights.values()) {
         if (boss.getUUID().equals(fight.boss)) {
            for (UUID id : fight.fallen) {
               ServerPlayer one = boss.level().getServer().getPlayerList().getPlayer(id);
               if (one != null && !shares(one, boss)) {
                  out.add(one);
               }
            }
         }
      }
      return out;
   }

   static boolean travels(UUID player) {
      return trips.containsKey(player);
   }

   static String state() {
      List<String> out = new ArrayList<>();
      fights.values().forEach(fight -> out.add(fight.number + (fight.boss == null ? " waits" : " fights") + " alone " + fight.alone));
      return out + " trips " + trips.size() + " gates " + shown.values();
   }

   static void forget(UUID player) {
      trips.remove(player);
      shown.remove(player);
      fresh.remove(player);
   }

   public static void close() {
      Tales.close();
      fights.clear();
      trips.clear();
      shown.clear();
      fresh.clear();
   }

   // ---- messages -------------------------------------------------------------------------------------------------

   /** A gate close enough to be seen. */
   record Mist(int number, Vec3 at, int state) {
   }

   record Gates(Mist[] all) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Gates> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("gates"));
      static final StreamCodec<FriendlyByteBuf, Gates> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.all.length);
         for (Mist mist : m.all) {
            buf.writeByte(mist.number);
            buf.writeDouble(mist.at.x);
            buf.writeDouble(mist.at.y);
            buf.writeDouble(mist.at.z);
            buf.writeByte(mist.state);
         }
      }, buf -> {
         Mist[] all = new Mist[buf.readUnsignedByte()];
         for (int i = 0; i < all.length; i++) {
            all[i] = new Mist(Math.min(Foes.ALL.length - 1, buf.readUnsignedByte()), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readByte());
         }
         return new Gates(all);
      });

      @Override
      public CustomPacketPayload.Type<Gates> type() {
         return TYPE;
      }

      @Override
      public String toString() {
         return Arrays.toString(this.all);
      }
   }

   /** The fog closes around somebody (0), opens again on the other side (1) or lets go (2). */
   record Veil(int phase, int number) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Veil> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("veil"));
      static final StreamCodec<FriendlyByteBuf, Veil> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.phase);
         buf.writeByte(m.number);
      }, buf -> new Veil(buf.readByte(), Math.min(Foes.ALL.length - 1, buf.readUnsignedByte())));

      @Override
      public CustomPacketPayload.Type<Veil> type() {
         return TYPE;
      }
   }
}
