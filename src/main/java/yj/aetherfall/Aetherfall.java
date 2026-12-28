package yj.aetherfall;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class Aetherfall implements ModInitializer {
   static final String ID = "aetherfall";

   static Identifier at(String path) {
      return Identifier.fromNamespaceAndPath(ID, path);
   }

   @Override
   public void onInitialize() {
      Armory.install();
      Waystone.install();
      Tales.install();
      PayloadTypeRegistry.serverboundPlay().register(Stroke.TYPE, Stroke.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(Panel.Request.TYPE, Panel.Request.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Cue.TYPE, Cue.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Panel.TYPE, Panel.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Panel.FloatText.TYPE, Panel.FloatText.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Foes.Act.TYPE, Foes.Act.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Foes.Sign.TYPE, Foes.Sign.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Arts.Mark.TYPE, Arts.Mark.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Arts.Change.TYPE, Arts.Change.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Arts.Call.TYPE, Arts.Call.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Arts.Poise.TYPE, Arts.Poise.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Flaws.Stage.TYPE, Flaws.Stage.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Flaws.Burst.TYPE, Flaws.Burst.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(Saga.Wish.TYPE, Saga.Wish.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Saga.Page.TYPE, Saga.Page.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Saga.Word.TYPE, Saga.Word.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Omen.Sky.TYPE, Omen.Sky.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Waystone.Roads.TYPE, Waystone.Roads.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Waystone.Leg.TYPE, Waystone.Leg.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Waystone.Say.TYPE, Waystone.Say.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Folk.Face.TYPE, Folk.Face.CODEC);
      Folk.start();
      PayloadTypeRegistry.clientboundPlay().register(Arena.Gates.TYPE, Arena.Gates.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Arena.Veil.TYPE, Arena.Veil.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Tales.Scene.TYPE, Tales.Scene.CODEC);
      ServerPlayNetworking.registerGlobalReceiver(Saga.Wish.TYPE, (message, context) -> Saga.handle(context.player(), message.what(), message.a(), message.b()));
      ServerPlayNetworking.registerGlobalReceiver(Stroke.TYPE, (message, context) -> Combat.use(context.player(), message.key()));
      ServerPlayNetworking.registerGlobalReceiver(Panel.Request.TYPE, (message, context) -> Armory.handle(context.player(), message.action()));
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Armory.update(player);
            Combat.tick(player);
            Gear.tick(player);
            Saga.tick(player);
            Waystone.tick(player);
            Tales.tick(player);
         }
         Tales.pulse(server);
         Foes.tick(server);
         Omen.tick(server);
         Arena.tick(server);
      });
      ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
         send(handler.player, Waystone.map());
         Rebuild.greet(handler.player);
         Waystone.apart(handler.player);
         Tales.joined(handler.player);
      });
      net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((before, player, alive) -> Waystone.apart(player));
      ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
         Armory.previous.remove(handler.player.getUUID());
         Combat.clear(handler.player.getUUID());
         Gear.forget(handler.player.getUUID());
         Saga.forget(handler.player.getUUID());
         Waystone.forget(handler.player.getUUID());
         Arena.forget(handler.player.getUUID());
         Flaws.forget(handler.player.getUUID());
         Tales.forget(handler.player.getUUID());
      });
      AttackEntityCallback.EVENT.register((player, level, hand, target, hit) ->
         id(player.getMainHandItem()) > 0 ? InteractionResult.FAIL : InteractionResult.PASS);
   }

   static CompoundTag data(ItemStack stack) {
      return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
   }

   /** Job number (1-10) of the weapon in this stack, 0 for anything else. */
   static int id(ItemStack stack) {
      if (stack.getItem() instanceof Armory.Relic relic) {
         return relic.number;
      }
      if (stack.is(Items.CARROT_ON_A_STICK)) {
         int number = data(stack).getIntOr("afWeapon", 0);
         return number >= 1 && number <= 10 ? number : 0;
      }
      return 0;
   }

   static net.minecraft.sounds.SoundEvent sound(String name) {
      return net.minecraft.sounds.SoundEvent.createVariableRangeEvent(at(name));
   }

   static void send(ServerPlayer player, CustomPacketPayload message) {
      if (ServerPlayNetworking.canSend(player, message.type())) {
         ServerPlayNetworking.send(player, message);
      }
   }

   /** Everyone who can see the entity, and the entity itself when it is a player. */
   static void around(Entity entity, CustomPacketPayload message) {
      for (ServerPlayer player : PlayerLookup.tracking(entity)) {
         if (player != entity) {
            send(player, message);
         }
      }
      if (entity instanceof ServerPlayer self) {
         send(self, message);
      }
   }

   record Stroke(int key) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Stroke> TYPE = new CustomPacketPayload.Type<>(at("stroke"));
      static final StreamCodec<FriendlyByteBuf, Stroke> CODEC = StreamCodec.of(
         (buf, message) -> buf.writeByte(message.key), buf -> new Stroke(buf.readByte()));

      @Override
      public CustomPacketPayload.Type<Stroke> type() {
         return TYPE;
      }
   }
}
