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
   static Item HOME;

   private record Trip(int town, int since, Vec3 from, boolean pocket, CompletableFuture<?> land) {
   }

   private static final Map<UUID, Trip> trips = new HashMap<>();
   private static final Map<UUID, Integer> rested = new HashMap<>();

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
      listener.updateFocus(level.dimension(), ChunkPos.containing(port.door()));
      settle(level, data);
      listener.finish(LevelLoadListener.Stage.PREPARE_GLOBAL_SPAWN);
   }

   /** New players wake up here, and so do those without a bed. */
   static void settle(ServerLevel level, LevelData data) {
      Towns.Site port = Towns.sites()[0];
      ((net.minecraft.world.level.storage.WritableLevelData)data).setSpawn(LevelData.RespawnData.of(level.dimension(), port.door(), port.look(), 0));
      level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, level.getServer());
   }

   /** Puts someone at a spot of a town's own plan. */
   static void stand(ServerPlayer player, int town, int x, int y, int z, int yaw, int pitch) {
      Towns.Site site = Towns.site(town);
      if (site != null) {
         player.teleportTo(player.level().getServer().overworld(), site.worldX(x + .5, z + .5), y + site.lift(), site.worldZ(x + .5, z + .5), Set.of(), Mth.wrapDegrees(yaw + 90 * site.turn()), pitch, true);
      }
   }

   // ---- travelling ------------------------------------------------------------------------------------------------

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
      ServerLevel over = player.level().getServer().overworld();
      CompletableFuture<?> land = over.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(to.door()), 2);
      trips.put(player.getUUID(), new Trip(town, now, player.position(), pocket, land));
      Aetherfall.send(player, new Leg(0, town));
      player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.4F);
   }

   private static boolean holds(ServerPlayer player) {
      return player.getInventory().contains(stack -> stack.is(HOME));
   }

   static void forget(UUID player) {
      trips.remove(player);
   }

   static void tick(ServerPlayer player) {
      if (player.tickCount % 400 == 10) {
         Aetherfall.send(player, map());
      }
      if (player.tickCount % 20 == 3 && player.isAlive() && !player.isSpectator()) {
         watch(player);
      }
      Trip trip = trips.get(player.getUUID());
      if (trip == null) {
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
      player.teleportTo(over, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), to.look(), 0, true);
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
      return mob instanceof Enemy && !tags.contains("afBoss") && !tags.contains("afTown") && !tags.contains("afAdd") && (tags.contains("afSeen") || !mob.hasCustomName() && !mob.isPersistenceRequired());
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

   /** phase: 0 the stone hums, 1 arrived, 2 broken off. */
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
