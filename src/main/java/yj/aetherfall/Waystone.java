package yj.aetherfall;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;

/** The summoning stones that join the towns: who may travel, the wait while the far side wakes, and the arrival. */
public final class Waystone {
   /** How near one has to stand, how long the stone hums, and how long the pocket stone rests. */
   static final int REACH = 9, HUM = 40, REST = 20 * 180;
   private static final int GIVE_UP = 20 * 30;
   /** Chunks around the harbour square that are built before a new world opens. */
   private static final int FIRST_STREETS = 5;
   /** How far from the pillar of light below a town in the sky its lift works. */
   static final int LIFT = 4;
   static Item HOME;

   private record Trip(int town, int since, Vec3 from, boolean pocket, CompletableFuture<?> land) {
   }

   private static final Map<UUID, Trip> trips = new HashMap<>();
   private static final Map<UUID, Integer> rested = new HashMap<>();
   /** Where everybody stood a tick ago. */
   private static final Map<UUID, Stand> last = new HashMap<>();

   private record Stand(ServerLevel level, Vec3 at) {
   }

   private Waystone() {
   }

   static void install() {
      HOME = Armory.register("homestone", Rarity.EPIC, Item::new);
   }

   // ---- the first steps -------------------------------------------------------------------------------------------

   /** The first steps of every journey: the harbour square, with the city rising ahead. */
   public static void begin(ServerLevel level, ServerLevelData data, LevelLoadListener listener) {
      Towns.Site port = Towns.sites()[0];
      listener.start(LevelLoadListener.Stage.PREPARE_GLOBAL_SPAWN, 0);
      ChunkPos middle = ChunkPos.containing(port.door());
      listener.updateFocus(level.dimension(), middle);
      settle(level, data);
      // the streets around the square are ready before anybody wakes up in them
      long start = System.nanoTime();
      level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, middle, FIRST_STREETS);
      for (int ring = 0; ring <= FIRST_STREETS; ring++) {
         for (int i = -ring; i <= ring; i++) {
            for (int k = -ring; k <= ring; k += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
               level.getChunk(middle.x() + i, middle.z() + k);
            }
         }
      }
      System.out.printf("[aetherfall] the harbour square is ready after %d ms%n", (System.nanoTime() - start) / 1000000);
      listener.finish(LevelLoadListener.Stage.PREPARE_GLOBAL_SPAWN);
   }

   /** New players wake up here, and so do those without a bed. */
   static void settle(ServerLevel level, LevelData data) {
      Towns.Site port = Towns.sites()[0];
      ((net.minecraft.world.level.storage.WritableLevelData)data).setSpawn(LevelData.RespawnData.of(level.dimension(), port.door(), port.look(), 0));
      level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, level.getServer());
   }

   /** To the right and behind, in blocks, for everybody who comes to a spot that is taken. */
   private static final double[][] ASIDE = {{0, 0}, {1.7, 0}, {-1.7, 0}, {3.4, 0}, {-3.4, 0}, {0.9, 1.7}, {-0.9, 1.7}, {2.6, 1.7}, {-2.6, 1.7}, {0, 3.4}, {1.7, 3.4}, {-1.7, 3.4}};

   /** Friends who arrive at the same spot stand next to each other and not inside each other. */
   static Vec3 aside(ServerPlayer player, ServerLevel level, Vec3 at, float yaw) {
      double a = Math.toRadians(yaw), sin = Math.sin(a), cos = Math.cos(a);
      for (double[] step : ASIDE) {
         Vec3 to = at.add(-cos * step[0] + sin * step[1], 0, -sin * step[0] - cos * step[1]);
         if (level.players().stream().anyMatch(one -> one != player && !one.isSpectator() && Math.abs(one.getY() - to.y) < 2 && Math.hypot(one.getX() - to.x, one.getZ() - to.z) < 1.2)) {
            continue;
         }
         net.minecraft.world.phys.AABB body = player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(to).deflate(0.01);
         if (step[0] == 0 && step[1] == 0 || level.noCollision(player, body) && !level.noCollision(player, body.move(0, -0.6, 0))) {
            return to;
         }
      }
      return at;
   }

   /** After joining and after death everybody wakes at the same spot. */
   static void apart(ServerPlayer player) {
      Vec3 at = player.position(), to = aside(player, player.level(), at, player.getYRot());
      if (to.distanceToSqr(at) > 0.01) {
         player.teleportTo(player.level(), to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
      }
   }

   /** Puts someone at a spot of a town's own plan. */
   static void stand(ServerPlayer player, int town, int x, int y, int z, int yaw, int pitch) {
      Towns.Site site = Towns.site(town);
      if (site != null) {
         // there has to be something to stand on
         for (int i = 0; i < 9; i++) {
            player.level().getServer().overworld().getChunk(((int)site.worldX(x + .5, z + .5) >> 4) + i % 3 - 1, ((int)site.worldZ(x + .5, z + .5) >> 4) + i / 3 - 1);
         }
         ServerLevel over = player.level().getServer().overworld();
         float look = Mth.wrapDegrees(yaw + 90 * site.turn());
         Vec3 at = aside(player, over, new Vec3(site.worldX(x + .5, z + .5), y + site.lift(), site.worldZ(x + .5, z + .5)), look);
         player.teleportTo(over, at.x, at.y, at.z, Set.of(), look, pitch, true);
      }
   }

   /** Puts someone on the ground below a town in the sky, this far from the pillar of light. */
   static void under(ServerPlayer player, int town, int away) {
      BlockPos stone = Towns.site(town).stone();
      ServerLevel level = player.level().getServer().overworld();
      int x = stone.getX() + away, z = stone.getZ(), y = level.getChunk(x >> 4, z >> 4).getMinY();
      for (int i = Towns.site(town).plan().y0 + Towns.site(town).lift() - 9; i > y; i--) {
         BlockPos at = new BlockPos(x, i, z);
         if (level.getBlockState(at).blocksMotion() || !level.getFluidState(at).isEmpty()) {
            y = i;
         }
      }
      player.teleportTo(level, x + 0.5, y + 1, z + 0.5, Set.of(), 90, -35, true);
   }

   // ---- travelling ------------------------------------------------------------------------------------------------

   /** The towns whose stones know this player. The port knows everybody. */
   static int known(CompoundTag page) {
      return page.getIntOr("stones", 0) | 1;
   }

   /** A hand on the stone: from now on this town can be reached from every other stone. */
   static void touch(ServerPlayer player) {
      Towns.Site at = beside(player);
      CompoundTag page = Saga.page(player);
      if (at == null || !player.isAlive() || (known(page) & 1 << at.town()) != 0) {
         return;
      }
      page.putInt("stones", known(page) | 1 << at.town());
      if (page.getIntOr("goal", 0) == at.town() + 1) {
         page.putInt("goal", 0);
      }
      Saga.touch(player);
      Aetherfall.send(player, new Leg(3, at.town()));
      ServerLevel level = player.level();
      BlockPos stone = at.stone();
      level.sendParticles(ParticleTypes.END_ROD, stone.getX() + 0.5, stone.getY() + 4, stone.getZ() + 0.5, 70, 0.8, 1.6, 0.8, 0.1);
      level.playSound(null, stone, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 1.2F);
      level.playSound(null, stone, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.7F);
   }

   /** Which town the pointer at the top of the screen leads to; asking for the same one again turns it off. */
   static void lead(ServerPlayer player, int town) {
      CompoundTag page = Saga.page(player);
      page.putInt("goal", Towns.site(town) == null || page.getIntOr("goal", 0) == town + 1 ? 0 : town + 1);
      Saga.touch(player);
   }

   /** Below a town in the sky stands a pillar of light that carries people up, and nobody who slips off falls to death. */
   private static void rise(ServerPlayer player) {
      if (player.level().dimension() != Level.OVERWORLD || player.isSpectator() || player.getAbilities().flying) {
         return;
      }
      for (Towns.Site site : Towns.sites()) {
         if (!site.plan().floats) {
            continue;
         }
         BlockPos stone = site.stone();
         double dx = player.getX() - stone.getX() - 0.5, dz = player.getZ() - stone.getZ() - 0.5, low = site.plan().y0 + site.lift();
         if (player.getY() >= low - 8 || site.outside(player.getBlockX(), player.getBlockZ()) > 32) {
            continue;
         }
         if (player.fallDistance > 5 && !player.onGround()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, false));
         } else if (dx * dx + dz * dz < LIFT * LIFT && (player.onGround() || player.isInWater()) && !Foes.near(player, 64)) {
            go(player, site, false);
         }
      }
   }

   /** The stone this player could touch, or null. */
   static Towns.Site beside(ServerPlayer player) {
      if (player.level().dimension() == Level.OVERWORLD) {
         for (Towns.Site site : Towns.sites()) {
            if (Vec3.atBottomCenterOf(site.stone()).distanceToSqr(player.position()) < REACH * REACH) {
               return site;
            }
         }
      }
      return null;
   }

   private static void no(ServerPlayer player, String why) {
      player.sendOverlayMessage(Component.literal(why).withColor(0xFF8A7A));
      Aetherfall.send(player, new Leg(2, 0));
   }

   /** Asked from the travel screen. */
   static void wish(ServerPlayer player, int town) {
      Towns.Site to = Towns.site(town), at = beside(player);
      if (to == null || !player.isAlive() || trips.containsKey(player.getUUID())) {
         return;
      }
      boolean pocket = at == null;
      int now = player.level().getServer().getTickCount();
      if ((known(Saga.page(player)) & 1 << town) == 0) {
         no(player, "아직 가 보지 않은 마을입니다. 직접 찾아가 소환석을 저장하세요");
         return;
      }
      if (at != null && at.town() == town) {
         no(player, "이미 이 마을에 있습니다");
         return;
      }
      if (pocket) {
         if (!holds(player)) {
            no(player, "소환석 가까이에서만 이동할 수 있습니다");
            return;
         }
         int left = rested.getOrDefault(player.getUUID(), 0) - now;
         if (left > 0) {
            no(player, "귀환석이 아직 식지 않았습니다 (" + (left / 20 + 1) + "초)");
            return;
         }
      }
      if (Foes.near(player, 64)) {
         no(player, "보스와 싸우는 동안에는 이동할 수 없습니다");
         return;
      }
      go(player, to, pocket);
   }

   private static void go(ServerPlayer player, Towns.Site to, boolean pocket) {
      ServerLevel over = player.level().getServer().overworld();
      CompletableFuture<?> land = over.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(to.door()), 4);
      trips.put(player.getUUID(), new Trip(to.town(), player.level().getServer().getTickCount(), player.position(), pocket, land));
      Aetherfall.send(player, new Leg(0, to.town()));
      player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.4F);
   }

   private static boolean holds(ServerPlayer player) {
      return player.getInventory().contains(stack -> stack.is(HOME));
   }

   static void forget(UUID player) {
      last.remove(player);
      trips.remove(player);
   }

   static void tick(ServerPlayer player) {
      Stand before = last.put(player.getUUID(), new Stand(player.level(), player.position()));
      if (before != null && (before.level != player.level() || before.at.distanceToSqr(player.position()) > 64) && player.isAlive() && !player.isSpectator() && !player.isPassenger()) {
         // whichever way friends came here together, a gate, a stone or a command
         apart(player);
      }
      if (player.tickCount % 400 == 10) {
         Aetherfall.send(player, map());
      }
      if (player.tickCount % 20 == 3 && player.isAlive() && !player.isSpectator()) {
         watch(player);
      }
      Trip trip = trips.get(player.getUUID());
      if (trip == null) {
         if (player.tickCount % 10 == 7 && player.isAlive()) {
            rise(player);
         }
         if (player.tickCount % 40 == 21 && Towns.any() && player.isAlive() && Combat.score(player, "lv") >= 1 && !Saga.page(player).getBooleanOr("home", false)) {
            // everyone gets one, so that older worlds can reach the port too
            Saga.page(player).putBoolean("home", true);
            Saga.touch(player);
            Gear.give(player, new ItemStack(HOME));
         }
         return;
      }
      int age = player.level().getServer().getTickCount() - trip.since;
      if (!player.isAlive() || player.hurtTime > 0 || player.position().distanceToSqr(trip.from) > 36 || age > GIVE_UP) {
         trips.remove(player.getUUID());
         no(player, age > GIVE_UP ? "길이 열리지 않았습니다. 잠시 뒤 다시 시도하세요" : "이동이 끊어졌습니다");
         return;
      }
      ServerLevel here = player.level();
      double turn = age * 0.45;
      for (int i = 0; i < 3; i++) {
         double a = turn + i * Math.PI * 2 / 3, r = 2.4 - Math.min(1, age / (double)HUM) * 0.5;
         here.sendParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(a) * r, player.getY() + age % 24 * 0.1, player.getZ() + Math.sin(a) * r, 1, 0, 0.05, 0, 0.01);
      }
      if (age >= HUM && trip.land.isDone()) {
         trips.remove(player.getUUID());
         arrive(player, trip);
      }
   }

   private static void arrive(ServerPlayer player, Trip trip) {
      Towns.Site to = Towns.site(trip.town);
      if (to == null) {
         return;
      }
      player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
      player.stopRiding();
      BlockPos at = to.door();
      ServerLevel over = player.level().getServer().overworld();
      Vec3 spot = aside(player, over, Vec3.atBottomCenterOf(at), to.look());
      player.teleportTo(over, spot.x, spot.y, spot.z, Set.of(), to.look(), 0, true);
      player.setDeltaMovement(Vec3.ZERO);
      player.resetFallDistance();
      if (trip.pocket) {
         rested.put(player.getUUID(), player.level().getServer().getTickCount() + REST);
      }
      over.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 60, 0.4, 0.9, 0.4, 0.12);
      over.playSound(null, at, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1.2F);
      over.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.8F);
      Aetherfall.send(player, new Leg(1, trip.town));
      watch(player);
   }

   private static boolean intruder(Mob mob) {
      Set<String> tags = mob.entityTags();
      return mob instanceof Enemy && !tags.contains("afBoss") && !tags.contains("afTown") && !tags.contains("afAdd") && !tags.contains("afTale") && (tags.contains("afSeen") || !mob.hasCustomName() && !mob.isPersistenceRequired());
   }

   /** Remembers the towns someone has seen, and keeps the streets free of monsters. */
   private static void watch(ServerPlayer player) {
      Towns.Site site = Towns.within(player.level(), player.blockPosition());
      if (site == null) {
         return;
      }
      if (Towns.guarded) {
         for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(56, 40, 56), Waystone::intruder)) {
            if (Towns.within(mob.level(), mob.blockPosition()) != null) {
               player.level().sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
               mob.discard();
            }
         }
      }
      CompoundTag page = Saga.page(player);
      int seen = page.getIntOr("towns", 0);
      if ((seen & 1 << site.town()) == 0 && Combat.score(player, "lv") >= 1) {
         page.putInt("towns", seen | 1 << site.town());
         if (site.town() == 0) {
            Gear.give(player, new ItemStack(net.minecraft.world.item.Items.BREAD, 12));
            Gear.give(player, new ItemStack(net.minecraft.world.item.Items.EMERALD, 8));
         } else {
            Gear.give(player, Gear.essence(3));
            Gear.give(player, Saga.shards(4));
            Saga.light(player, 40);
         }
         player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.1F);
         Saga.touch(player);
      }
   }

   // ---- messages --------------------------------------------------------------------------------------------------

   static Roads map() {
      Towns.Site[] sites = Towns.sites();
      Road[] all = new Road[sites.length];
      for (int i = 0; i < all.length; i++) {
         Towns.Site site = sites[i];
         BlockPos stone = site.stone();
         all[i] = new Road(site.town(), stone, site.x(), site.z(), site.x() + site.wide(), site.z() + site.deep(), site.plan().floats ? site.plan().y0 + site.lift() - 8 : -100, site.turn(), site.lift());
      }
      java.util.Arrays.sort(all, java.util.Comparator.comparingInt(Road::town));
      return new Roads(all);
   }

   /** Where a town and its stone are. */
   record Road(int town, BlockPos stone, int x0, int z0, int x1, int z1, int low, int turn, int lift) {
      boolean holds(double x, double y, double z) {
         return x >= this.x0 && x < this.x1 && z >= this.z0 && z < this.z1 && y >= this.low;
      }
   }

   record Roads(Road[] all) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Roads> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("roads"));
      static final StreamCodec<FriendlyByteBuf, Roads> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.all.length);
         for (Road road : m.all) {
            buf.writeByte(road.town);
            buf.writeBlockPos(road.stone);
            buf.writeInt(road.x0);
            buf.writeInt(road.z0);
            buf.writeInt(road.x1);
            buf.writeInt(road.z1);
            buf.writeInt(road.low);
            buf.writeByte(road.turn);
            buf.writeInt(road.lift);
         }
      }, buf -> {
         Road[] all = new Road[Math.min(Towns.KEYS.length, buf.readUnsignedByte())];
         for (int i = 0; i < all.length; i++) {
            all[i] = new Road(Math.min(Towns.KEYS.length - 1, buf.readUnsignedByte()), buf.readBlockPos(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readByte() & 3, buf.readInt());
         }
         return new Roads(all);
      });

      @Override
      public CustomPacketPayload.Type<Roads> type() {
         return TYPE;
      }
   }

   /** phase: 0 the stone hums, 1 arrived, 2 broken off, 3 a stone now knows this player. */
   record Leg(int phase, int town) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Leg> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("leg"));
      static final StreamCodec<FriendlyByteBuf, Leg> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.phase);
         buf.writeByte(m.town);
      }, buf -> new Leg(buf.readByte(), Math.floorMod(buf.readByte(), Towns.KEYS.length)));

      @Override
      public CustomPacketPayload.Type<Leg> type() {
         return TYPE;
      }
   }

   /** Someone in a town speaks. */
   record Say(String who, String text) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Say> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("say"));
      static final StreamCodec<FriendlyByteBuf, Say> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeUtf(m.who, 64);
         buf.writeUtf(m.text, 256);
      }, buf -> new Say(buf.readUtf(64), buf.readUtf(256)));

      @Override
      public CustomPacketPayload.Type<Say> type() {
         return TYPE;
      }
   }
}
