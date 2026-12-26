package yj.aetherfall;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One visible beat of an attack. key: 0-3 the skill itself, 4 impact, 5 lightning, 6 projectile segment. */
record Cue(int owner, int job, int key, int combo, Vec3 from, Vec3 to, Vec3 dir) implements CustomPacketPayload {
   static final CustomPacketPayload.Type<Cue> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("cue"));
   static final StreamCodec<FriendlyByteBuf, Cue> CODEC = StreamCodec.of(Cue::write, Cue::read);

   private static void point(FriendlyByteBuf buf, Vec3 at) {
      buf.writeDouble(at.x);
      buf.writeDouble(at.y);
      buf.writeDouble(at.z);
   }

   private static Vec3 point(FriendlyByteBuf buf) {
      return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
   }

   private static void write(FriendlyByteBuf buf, Cue cue) {
      buf.writeVarInt(cue.owner);
      buf.writeByte(cue.job);
      buf.writeByte(cue.key);
      buf.writeByte(cue.combo);
      point(buf, cue.from);
      point(buf, cue.to);
      point(buf, cue.dir);
   }

   private static Cue read(FriendlyByteBuf buf) {
      return new Cue(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readByte(), point(buf), point(buf), point(buf));
   }

   @Override
   public CustomPacketPayload.Type<Cue> type() {
      return TYPE;
   }

   static void broadcast(ServerPlayer player, int job, int key, int combo, Vec3 from, Vec3 to, Vec3 dir) {
      Aetherfall.around(player, new Cue(player.getId(), job, key, combo, from, to, dir));
   }
}
