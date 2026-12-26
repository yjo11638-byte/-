package yj.aetherfall;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Everything the HUD and the job book show: 13 scores followed by the rank of each of the ten jobs. */
record Panel(int[] v, boolean open) implements CustomPacketPayload {
   static final int SIZE = 23;
   static final String[] KEYS = {"job", "lv", "xp", "goal", "pt", "mp", "max", "hud", "cd", "alt", "ult", "equip", "normal"};
   static final CustomPacketPayload.Type<Panel> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("panel"));
   static final StreamCodec<FriendlyByteBuf, Panel> CODEC = StreamCodec.of((buf, message) -> {
      buf.writeVarIntArray(message.v);
      buf.writeBoolean(message.open);
   }, buf -> new Panel(buf.readVarIntArray(SIZE), buf.readBoolean()));

   @Override
   public CustomPacketPayload.Type<Panel> type() {
      return TYPE;
   }

   static void send(ServerPlayer player, Panel panel) {
      Aetherfall.send(player, panel);
   }

   record Request(int action) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Request> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("request"));
      static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
         (buf, message) -> buf.writeByte(message.action), buf -> new Request(buf.readByte()));

      @Override
      public CustomPacketPayload.Type<Request> type() {
         return TYPE;
      }
   }

   /** style: 0 damage, 1 healing, 2 critical. */
   record FloatText(int target, double x, double y, double z, float amount, int style) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<FloatText> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("float"));
      static final StreamCodec<FriendlyByteBuf, FloatText> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeVarInt(m.target);
         buf.writeDouble(m.x);
         buf.writeDouble(m.y);
         buf.writeDouble(m.z);
         buf.writeFloat(m.amount);
         buf.writeByte(m.style);
      }, buf -> new FloatText(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readByte()));

      @Override
      public CustomPacketPayload.Type<FloatText> type() {
         return TYPE;
      }
   }
}
