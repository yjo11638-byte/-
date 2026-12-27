package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Some nights a star falls. Whoever beats its guards shares what is inside. */
final class Omen {
   static final int FALL = 110, FADE = 200, LIFE = 9600;
   private static final String[] GUARDS = {
      "husk ~2 ~ ~2 {Tags:[\"afOmen\",\"afSeen\"],PersistenceRequired:1b,CustomName:{text:\"별에 홀린 자\",color:\"aqua\"},equipment:{mainhand:{id:\"minecraft:iron_sword\",count:1}},drop_chances:{mainhand:0f}}",
      "stray ~-2 ~ ~2 {Tags:[\"afOmen\",\"afSeen\"],PersistenceRequired:1b,CustomName:{text:\"별빛 궁수\",color:\"aqua\"},equipment:{mainhand:{id:\"minecraft:bow\",count:1}},drop_chances:{mainhand:0f}}",
      "vindicator ~2 ~ ~-2 {Tags:[\"afOmen\",\"afSeen\"],PersistenceRequired:1b,CustomName:{text:\"별 사냥꾼\",color:\"aqua\"},equipment:{mainhand:{id:\"minecraft:iron_axe\",count:1}},drop_chances:{mainhand:0f}}",
      "husk ~-2 ~ ~-2 {Tags:[\"afOmen\",\"afSeen\"],PersistenceRequired:1b,CustomName:{text:\"별에 홀린 자\",color:\"aqua\"},equipment:{mainhand:{id:\"minecraft:iron_sword\",count:1}},drop_chances:{mainhand:0f}}",
   };

   private static MinecraftServer host;
   private static ServerLevel level;
   private static Vec3 at;
   private static int age;
   /** 0 none, 1 falling, 2 guarded, 3 opened. */
   private static int phase;
   private static int opened;
   private static long night = -1;

   private Omen() {
   }

   static void clear() {
      phase = 0;
      level = null;
      night = -1;
   }

   static void tick(MinecraftServer server) {
      if (host != server) {
         clear();
         host = server;
      }
      if (phase == 0) {
         ServerLevel over = server.overworld();
         long time = over.getOverworldClockTime(), day = time / 24000, hour = time % 24000;
         if (server.getTickCount() % 100 == 0 && hour > 13500 && hour < 20000 && day != night) {
            RandomSource random = over.getRandom();
            night = day;
            List<ServerPlayer> outside = new ArrayList<>();
            for (ServerPlayer player : over.players()) {
               if (!player.isSpectator() && Combat.score(player, "lv") >= 2 && player.getY() > over.getSeaLevel() - 8) {
                  outside.add(player);
               }
            }
            if (!outside.isEmpty() && random.nextInt(100) < 60) {
               fall(over, outside.get(random.nextInt(outside.size())), 34 + random.nextInt(26));
            }
         }
         return;
      }
      age++;
      if (phase == 1 && age >= FALL) {
         land();
      } else if (phase == 2) {
         if (age % 10 == 0) {
            boolean guarded = !level.getEntities(EntityTypeTest.forClass(LivingEntity.class), e -> e.isAlive() && e.entityTags().contains("afOmen")).isEmpty();
            boolean near = level.players().stream().anyMatch(player -> player.distanceToSqr(at) < 96 * 96);
            if (!guarded && near && age > FALL + 40) {
               open();
            }
         }
         if (age > LIFE) {
            phase = 3;
            opened = age - FADE;
            tell();
         }
      } else if (phase == 3 && age > opened + FADE) {
         phase = 0;
         tell();
         return;
      }
      if (age % 40 == 0) {
         tell();
      }
   }

   static boolean fall(ServerLevel where, ServerPlayer near, int distance) {
      if (phase != 0) {
         return false;
      }
      RandomSource random = where.getRandom();
      for (int tries = 0; tries < 24; tries++) {
         double a = random.nextDouble() * Math.PI * 2;
         int x = (int)Math.floor(near.getX() + Math.cos(a) * distance), z = (int)Math.floor(near.getZ() + Math.sin(a) * distance);
         if (!where.hasChunk(x >> 4, z >> 4)) {
            continue;
         }
         int y = where.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
         BlockPos ground = new BlockPos(x, y - 1, z);
         if (y > where.getMinY() + 1 && where.getFluidState(ground).isEmpty() && where.getBlockState(ground).isSolid() && where.getBlockState(ground.above()).getCollisionShape(where, ground.above()).isEmpty()) {
            level = where;
            at = new Vec3(x + 0.5, y, z + 0.5);
            age = 0;
            phase = 1;
            tell();
            return true;
         }
      }
      return false;
   }

   private static void land() {
      phase = 2;
      MinecraftServer server = level.getServer();
      var source = server.createCommandSourceStack().withLevel(level).withPosition(at).withSuppressedOutput();
      for (String guard : GUARDS) {
         server.getCommands().performPrefixedCommand(source, "summon minecraft:" + guard);
      }
      server.getCommands().performPrefixedCommand(source, "execute as @e[tag=afOmen,distance=..8,limit=2] at @s run function aetherfall:elite/make");
      level.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 6, 0.6F);
      for (ServerPlayer player : level.players()) {
         double distance = player.position().distanceTo(at);
         if (distance < 5) {
            player.push((player.getX() - at.x) * 0.3, 0.5, (player.getZ() - at.z) * 0.3);
            player.hurtMarked = true;
         }
      }
      tell();
   }

   private static void open() {
      phase = 3;
      opened = age;
      RandomSource random = level.getRandom();
      for (ServerPlayer player : level.players()) {
         if (!player.isSpectator() && player.distanceToSqr(at) < 32 * 32) {
            double find = Gear.sum(player).stat[Gear.FIND] + 25 * (Saga.tier(level) - 1);
            int lv = Combat.score(player, "lv");
            for (int i = 0; i < 2; i++) {
               Gear.drop(player, at.add(0, 0.8, 0), Gear.make(random, Saga.any(random, lv, level), random.nextInt(4), Gear.grade(random, find, i == 0 ? 2 : 1)));
            }
            Gear.drop(player, at.add(0, 0.8, 0), Gear.essence(5 + random.nextInt(4)));
            Gear.drop(player, at.add(0, 0.8, 0), Saga.shards(3 + random.nextInt(3)));
            Saga.light(player, 30);
            Saga.did(player, Saga.METEOR, 1);
            player.sendSystemMessage(Component.literal("✦  떨어진 별을 차지했습니다").withColor(0x9CE8FF));
         }
      }
      level.playSound(null, BlockPos.containing(at), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 3, 0.7F);
      level.playSound(null, BlockPos.containing(at), SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 2, 1.3F);
      tell();
   }

   private static void tell() {
      Sky sky = new Sky(phase, age, phase == 3 ? age - opened : 0, at);
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(at) < 256 * 256) {
            Aetherfall.send(player, sky);
         }
      }
   }

   /** Where the star is and how far it has come. */
   record Sky(int phase, int age, int since, Vec3 at) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Sky> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("sky"));
      static final StreamCodec<FriendlyByteBuf, Sky> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeByte(m.phase);
         buf.writeVarInt(m.age);
         buf.writeVarInt(m.since);
         buf.writeDouble(m.at.x);
         buf.writeDouble(m.at.y);
         buf.writeDouble(m.at.z);
      }, buf -> new Sky(buf.readByte(), buf.readVarInt(), buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())));

      @Override
      public CustomPacketPayload.Type<Sky> type() {
         return TYPE;
      }
   }
}
