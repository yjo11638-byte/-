package yj.aetherfall;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;

public final class AetherfallClient implements ClientModInitializer {
   static final KeyMapping FINISH = new KeyMapping("key.aetherfall.finish", 82, KeyMapping.Category.register(Aetherfall.at("combat")));

   static final KeyMapping BOOK = new KeyMapping("key.aetherfall.journal", 74, FINISH.getCategory());

   @Override
   public void onInitializeClient() {
      KeyMappingHelper.registerKeyMapping(FINISH);
      KeyMappingHelper.registerKeyMapping(BOOK);
      KeyMappingHelper.registerKeyMapping(Zoom.KEY);
      ClientLifecycleEvents.CLIENT_STARTED.register(First::start);
      connect();
   }

   /** Everything that works without a running game, so the checks can call it. */
   static void connect() {
      Body.sight = FoeView.SIGHT;
      WorldFX.prepare();
      FoeMesh.prepare();
      Skyline.prepare();
      ClientPlayNetworking.registerGlobalReceiver(Cue.TYPE, (message, context) -> Motion.receive(message));
      ClientPlayNetworking.registerGlobalReceiver(Panel.TYPE, (message, context) -> {
         if (message.v().length == Panel.SIZE) {
            Journal.accept(message);
         }
      });
      ClientPlayNetworking.registerGlobalReceiver(Panel.FloatText.TYPE, (message, context) -> Readout.add(message));
      ClientPlayNetworking.registerGlobalReceiver(Foes.Act.TYPE, (message, context) -> FoeView.act(message));
      ClientPlayNetworking.registerGlobalReceiver(Foes.Sign.TYPE, (message, context) -> FoeView.sign(message));
      ClientPlayNetworking.registerGlobalReceiver(Arts.Mark.TYPE, (message, context) -> ArtView.mark(message));
      ClientPlayNetworking.registerGlobalReceiver(Arts.Change.TYPE, (message, context) -> ArtView.change(message));
      ClientPlayNetworking.registerGlobalReceiver(Arts.Call.TYPE, (message, context) -> FoeHud.call(message));
      ClientPlayNetworking.registerGlobalReceiver(Arts.Poise.TYPE, (message, context) -> FoeHud.poise(message));
      ClientPlayNetworking.registerGlobalReceiver(Flaws.Stage.TYPE, (message, context) -> Weak.stage(message));
      ClientPlayNetworking.registerGlobalReceiver(Flaws.Burst.TYPE, (message, context) -> Weak.burst(message));
      ClientPlayNetworking.registerGlobalReceiver(Saga.Page.TYPE, (message, context) -> Guide.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Saga.Word.TYPE, (message, context) -> Guide.word(message));
      ClientPlayNetworking.registerGlobalReceiver(Omen.Sky.TYPE, (message, context) -> Guide.sky(message));
      ClientPlayNetworking.registerGlobalReceiver(Waystone.Roads.TYPE, (message, context) -> Travel.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Waystone.Leg.TYPE, (message, context) -> Travel.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Folk.Face.TYPE, (message, context) -> FolkView.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Waystone.Say.TYPE, (message, context) -> Guide.say(message));
      ClientPlayNetworking.registerGlobalReceiver(Tales.Scene.TYPE, (message, context) -> Street.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Arena.Gates.TYPE, (message, context) -> Mists.accept(message));
      ClientPlayNetworking.registerGlobalReceiver(Arena.Veil.TYPE, (message, context) -> Mists.accept(message));
      Gear.worn = set -> {
         net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
         int n = 0;
         for (net.minecraft.world.entity.EquipmentSlot slot : Gear.SLOTS) {
            n += player != null && player.getItemBySlot(slot).getItem() instanceof Gear.Piece piece && piece.set == set ? 1 : 0;
         }
         return n;
      };
      ClientTickEvents.END_CLIENT_TICK.register(Hands::tick);
      ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
         Guide.tick();
         Travel.pulse();
         Street.tick();
         while (BOOK.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
               minecraft.gui.setScreen(new Chronicle());
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
         FoeView.tick();
         FolkView.tick();
         Weak.tick();
      });
      ClientPreAttackCallback.EVENT.register((minecraft, player, clicks) -> Hands.attack(player));
      LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
         WorldFX.draw(context);
         FoeView.world(context);
         Weak.world(context);
         Guide.world(context);
         Travel.world(context);
         Street.world(context);
         Mists.world(context);
         Readout.labels(context);
      });
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("readout"), Readout::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("foes"), FoeHud::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("guide"), Guide::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("travel"), Travel::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("street"), Street::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("mists"), Mists::hud);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Aetherfall.at("zoom"), Zoom::hud);
   }

   static void ask(int action) {
      if (ClientPlayNetworking.canSend(Panel.Request.TYPE)) {
         ClientPlayNetworking.send(new Panel.Request(action));
      }
   }
}
