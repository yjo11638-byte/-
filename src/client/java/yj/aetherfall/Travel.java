package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The summoning stones as the player sees them, and the page on which the next town is chosen. */
final class Travel extends Leaf {
   private static final Identifier BACK = gui("travel");
   private static Waystone.Road[] roads = {};
   private static Object level;
   private static int inside = -1;
   private static int leg = 2;
   private static int legAt = -1000;
   private static int bound;
   private static int pick = -1;
   private final int openedAt = Motion.clock;

   private Travel() {
      super("텔레포트 소환석");
      if (pick < 0 || pick == here()) {
         for (Waystone.Road road : roads) {
            if (road.town() != here() && (pick < 0 || pick == here() || known(road.town()) && !known(pick))) {
               pick = road.town();
            }
         }
      }
   }

   static void accept(Waystone.Roads message) {
      roads = message.all();
   }

   /** The town the player stands in, or -1. */
   static int inside() {
      return inside;
   }

   /** True while the way to another town is shown at the top of the screen. */
   static boolean pointing() {
      Waystone.Road to = road(Guide.page.getIntOr("goal", 0) - 1);
      return to != null && to.town() != inside && (Street.tracked() < 0 || Lore.ALL[Street.tracked()].town() != inside);
   }

   /** Whether the stone of this town knows the player. */
   private static boolean known(int town) {
      return (Waystone.known(Guide.page) >> town & 1) != 0;
   }

   static void accept(Waystone.Leg message) {
      if (message.phase() == 3) {
         Guide.card("소환석 저장  ·  " + Towns.NAMES[message.town()], "이제 어느 소환석에서든 이 마을로 올 수 있습니다");
         return;
      }
      leg = message.phase();
      legAt = Motion.clock;
      bound = message.town();
   }

   private static Vec3 foot(Waystone.Road road) {
      return Vec3.atBottomCenterOf(road.stone());
   }

   private static boolean abroad(Minecraft minecraft) {
      return minecraft.level == null || minecraft.level.dimension() != Level.OVERWORLD;
   }

   /** The stone in front of the player, or null. */
   private static Waystone.Road near() {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || abroad(minecraft)) {
         return null;
      }
      for (Waystone.Road road : roads) {
         Vec3 to = foot(road).add(0, 3, 0).subtract(player.getEyePosition());
         double flat = Math.sqrt(to.x * to.x + to.z * to.z);
         if (flat < Waystone.REACH - 1.5 && Math.abs(to.y) < 7) {
            Vec3 look = player.getLookAngle();
            double wide = Math.sqrt(look.x * look.x + look.z * look.z);
            if (flat < 2.5 || wide > 0.05 && (look.x * to.x + look.z * to.z) / (wide * flat) > 0.80) {
               return road;
            }
         }
      }
      return null;
   }

   private static int here() {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player != null && !abroad(minecraft)) {
         for (Waystone.Road road : roads) {
            if (foot(road).distanceToSqr(player.position()) < Waystone.REACH * Waystone.REACH) {
               return road.town();
            }
         }
      }
      return -1;
   }

   /** The right mouse button; true when it was meant for a stone. */
   static boolean use(LocalPlayer player) {
      boolean pocket = player.getMainHandItem().is(Waystone.HOME) || player.getMainHandItem().isEmpty() && player.getOffhandItem().is(Waystone.HOME);
      if (!pocket && near() == null || roads.length == 0) {
         return false;
      }
      if (leg != 0) {
         Waystone.Road stone = near();
         if (!pocket && !known(stone.town())) {
            Chronicle.ask(15, stone.town());
         } else {
            open();
         }
      }
      return true;
   }

   static void open() {
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.gui.setScreen(new Travel());
      if (minecraft.player != null) {
         minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.7F);
      }
   }

   static void pulse() {
      Minecraft minecraft = Minecraft.getInstance();
      if (level != minecraft.level) {
         // only when a world is left: the first message of a new one may come before the first tick in it
         if (minecraft.level == null) {
            roads = new Waystone.Road[0];
            leg = 2;
            legAt = -1000;
         }
         level = minecraft.level;
         inside = -1;
      }
      LocalPlayer player = minecraft.player;
      if (player == null) {
         return;
      }
      if (leg == 0 && Motion.clock - legAt > 700) {
         leg = 2;
      }
      int now = -1;
      if (!abroad(minecraft)) {
         for (Waystone.Road road : roads) {
            if (road.holds(player.getX(), player.getY(), player.getZ())) {
               now = road.town();
            }
         }
      }
      if (now != inside) {
         inside = now;
         if (now >= 0) {
            Guide.card(Towns.NAMES[now], known(now) ? Towns.AREAS[now] : "광장의 소환석을 우클릭해 저장하세요");
         }
      }
   }

   // ---- in the world ----------------------------------------------------------------------------------------------

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (roads.length == 0 || abroad(minecraft)) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      double time = Motion.clock + Motion.partial();
      Skyline.look(roads, camera);
      PoseStack pose = context.poseStack();
      SubmitNodeCollector out = context.submitNodeCollector();
      for (Waystone.Road road : roads) {
         Vec3 at = foot(road);
         double far = at.distanceTo(camera);
         int color = Towns.COLORS[road.town()];
         if (road.low() > -100 && camera.y < road.low() + 40 && Math.hypot(at.x - camera.x, at.z - camera.z) < 600) {
            lift(pose, out, at, road.low(), time, color, camera);
         }
         if (far > 420) {
            continue;
         }
         boolean hums = leg == 0 && road.town() == here();
         double push = hums ? Math.min(1, (time - legAt) / Waystone.HUM) : 0;
         if (far < 140) {
            stone(pose, out, at.subtract(camera), time, push, color, LightCoordsUtil.getLightCoords(minecraft.level, road.stone().above(3)));
         }
         Late.shape(out, pose, WorldFX.glow(), (p, buffer) -> {
            FoeView.Paint paint = FoeView.paint(p, buffer, camera);
            double beat = 0.8 + 0.2 * Math.sin(time * 0.07), near = Math.min(1, far / 60);
            Guide.column(paint, at.add(0, 4, 0), 0.8 + push, 60, color, (0.10 + 0.22 * near + 0.3 * push) * beat, camera);
            FoeView.glow(paint, at.x, at.y + 4.1, at.z, 1.9 + 0.2 * beat + push * 2, color, 0.34 + 0.3 * push, camera);
            if (far < 90) {
               for (int i = 0; i < 16; i++) {
                  double s = (time * (0.006 + push * 0.02) + i * 0.137) % 1, a = i * 2.4 + time * 0.014, r = 2.6 - s * 1.9;
                  FoeView.glow(paint, at.x + Math.cos(a) * r, at.y + 1.2 + s * 6, at.z + Math.sin(a) * r, 0.07 * (1 - s) + 0.02, i % 3 == 0 ? 0xFFFFFF : color, 0.9 * Math.sin(Math.PI * s), camera);
               }
               Guide.ring(paint, at, 3.6 + 0.1 * beat, 0.5, color, 0.35 * beat + 0.5 * push);
            }
         });
      }
      // whoever travels stands in a pillar of light
      LocalPlayer player = minecraft.player;
      double age = time - legAt;
      if (player != null && (leg == 0 || leg == 1 && age < 26)) {
         int color = Towns.COLORS[bound];
         double a = leg == 0 ? Math.min(1, age / Waystone.HUM) : 1 - age / 26;
         Vec3 at = player.getPosition(Motion.partial());
         Late.shape(out, pose, WorldFX.glow(), (p, buffer) -> {
            FoeView.Paint paint = FoeView.paint(p, buffer, camera);
            Guide.column(paint, at, 0.9, 40, color, 0.6 * a, camera);
            Guide.column(paint, at, 0.3, 40, 0xFFFFFF, 0.6 * a, camera);
            for (int i = 0; i < 3; i++) {
               Guide.ring(paint, at, 0.8 + ((age * 0.05 + i / 3.0) % 1) * 2.2, 0.16, color, a * (1 - (age * 0.05 + i / 3.0) % 1));
            }
         });
      }
   }

   /** The pillar of light below a town in the sky: seen from far away, and whoever steps into it is carried up. */
   private static void lift(PoseStack pose, SubmitNodeCollector out, Vec3 top, double high, double time, int color, Vec3 camera) {
      double low = Minecraft.getInstance().level.getMinY() + 40, tall = high - low;
      double near = Math.hypot(top.x - camera.x, top.z - camera.z), ground = camera.y - 1.6;
      Late.shape(out, pose, WorldFX.glow(), (p, buffer) -> {
         FoeView.Paint paint = FoeView.paint(p, buffer, camera);
         double beat = 0.85 + 0.15 * Math.sin(time * 0.05);
         Vec3 side = near < 0.01 ? new Vec3(1, 0, 0) : new Vec3(top.z - camera.z, 0, camera.x - top.x).scale(1 / near);
         for (int layer = 0; layer < 2; layer++) {
            // as bright at the ground as below the town, so that it can be found from far away
            double wide = layer == 0 ? Waystone.LIFT : 1.3 + near * 0.004, strong = (layer == 0 ? 0.34 : 0.5) * beat;
            int tint = layer == 0 ? color : 0xFFFFFF;
            for (int s = -1; s <= 1; s += 2) {
               paint.dot(top.x, low, top.z, tint, strong);
               paint.dot(top.x + side.x * wide * s, low, top.z + side.z * wide * s, tint, 0);
               paint.dot(top.x + side.x * wide * s, low + tall, top.z + side.z * wide * s, tint, 0);
               paint.dot(top.x, low + tall, top.z, tint, strong);
            }
         }
         if (near < 90) {
            Guide.ring(paint, new Vec3(top.x, ground + 0.05, top.z), Waystone.LIFT, 0.5, color, 0.6 * beat);
            for (int i = 0; i < 40; i++) {
               double s = (time * 0.004 + i * 0.137) % 1, a = i * 2.4 + time * 0.01, r = 1 + i % 5 * 0.6;
               FoeView.glow(paint, top.x + Math.cos(a) * r, ground - 12 + s * 60, top.z + Math.sin(a) * r, 0.09, i % 3 == 0 ? 0xFFFFFF : color, 0.8 * Math.sin(Math.PI * s), camera);
            }
         }
      });
   }

   private static void stone(PoseStack pose, SubmitNodeCollector out, Vec3 at, double time, double push, int color, int light) {
      FoeModel model = FoeModel.get("waystone");
      int n = model.bones.length;
      float[] turn = new float[n * 4], shift = new float[n * 3], bone = new float[n * 12], skin = new float[model.corners() * 6];
      for (int i = 0; i < n; i++) {
         turn[i * 4 + 3] = 1;
      }
      double fast = time + push * push * 60;
      int core = model.bone("core"), one = model.bone("ring1"), two = model.bone("ring2"), shard = model.bone("shard");
      FoeModel.twist(turn, core, 1, (float)(fast * 0.022), false);
      FoeModel.twist(turn, one, 0, (float)(0.55 + 0.25 * Math.sin(time * 0.013) + push * 3), false);
      FoeModel.twist(turn, one, 1, (float)(fast * 0.05), false);
      FoeModel.twist(turn, two, 2, (float)(0.42 + 0.22 * Math.cos(time * 0.011) - push * 3), false);
      FoeModel.twist(turn, two, 1, (float)(fast * -0.034), false);
      FoeModel.twist(turn, shard, 1, (float)(fast * 0.012), false);
      shift[core * 3 + 1] = (float)Math.sin(time * 0.05) * 0.16F;
      shift[shard * 3 + 1] = (float)Math.sin(time * 0.033) * 0.22F;
      model.solve(turn, shift, bone);
      model.skin(bone, skin);
      pose.pushPose();
      pose.translate(at.x, at.y, at.z);
      int tint = 0xFF000000 | FoeHud.mix(color, 0xFFFFFF, 0.25 + 0.4 * push), soft = 0xFF000000 | FoeHud.mix(color, 0, 0.35);
      out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (p, buffer) -> {
         model.draw(p, buffer, skin, light, OverlayTexture.NO_OVERLAY, -1, false);
         model.draw(p, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, tint, true);
      });
      out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (p, buffer) -> model.draw(p, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, soft, true));
      pose.popPose();
   }

   // ---- on the screen ---------------------------------------------------------------------------------------------

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null) {
         return;
      }
      int w = g.guiWidth(), h = g.guiHeight();
      double age = Motion.clock + delta.getGameTimeDeltaPartialTick(false) - legAt;
      if (leg == 0 || leg == 1 && age < 24) {
         double a = leg == 0 ? Math.pow(Math.min(1, age / Waystone.HUM), 2) * 0.86 : Math.pow(1 - age / 24, 1.5);
         int color = FoeHud.mix(Towns.COLORS[bound], leg == 0 ? 0x060A1C : 0xFFFFFF, 0.72);
         g.fill(0, 0, w, h, (int)(255 * a) << 24 | color);
         if (leg == 0 && age > 8) {
            int see = (int)(255 * Math.min(1, (age - 8) / 12)) << 24;
            FoeHud.scaled(g, Component.literal(Towns.NAMES[bound]), w / 2F, h * 0.42F, 2, see | 0xFFE3A0, true);
            FoeHud.scaled(g, Component.literal(age > 90 ? "먼 땅을 깨우는 중입니다…" : Towns.AREAS[bound]), w / 2F, h * 0.42F + 24, 1, see | 0xE6ECFA, true);
         }
      } else if (minecraft.gui.screen() == null && near() != null) {
         String text = known(near().town()) ? "[우클릭]  텔레포트 소환석" : "[우클릭]  이 마을의 소환석 저장하기";
         int wide = minecraft.font.width(text);
         g.fill(w / 2 - wide / 2 - 8, h / 2 + 24, w / 2 + wide / 2 + 8, h / 2 + 40, 0xA80A1026);
         g.fill(w / 2 - wide / 2 - 8, h / 2 + 39, w / 2 + wide / 2 + 8, h / 2 + 40, 0xFFE8C36A);
         g.text(minecraft.font, text, w / 2 - wide / 2, h / 2 + 28, 0xFFFFE3A0);
      }
      Waystone.Road to = road(Guide.page.getIntOr("goal", 0) - 1);
      if (to != null && pointing() && leg != 0 && !abroad(minecraft) && minecraft.gui.screen() == null && !FoeHud.fighting() && !minecraft.gui.hud.getDebugOverlay().showDebugScreen()) {
         pointer(g, minecraft, to, w);
      }
   }

   /** The way to a town nobody has shown the player yet. */
   private static void pointer(GuiGraphicsExtractor g, Minecraft minecraft, Waystone.Road road, int w) {
      Vec3 to = foot(road).subtract(minecraft.player.position());
      double far = Math.sqrt(to.x * to.x + to.z * to.z);
      double turn = ((Math.toDegrees(Math.atan2(-to.x, to.z)) - minecraft.gameRenderer.mainCamera().yRot()) % 360 + 540) % 360 - 180;
      int half = Math.max(50, Math.min(110, w / 2 - 150)), y = 22, x = w / 2 + (int)(Math.max(-1, Math.min(1, turn / 70)) * (half - 8)), color = 0xFF000000 | Towns.COLORS[road.town()];
      FoeHud.band(g, w / 2, y + 4, half, 1, 0xA0E8C36A);
      for (int i = 0; i < 5; i++) {
         g.fill(x - i, y + 4 - 4 + i, x + i + 1, y + 5 - 4 + i, color);
         g.fill(x - i, y + 8 - i, x + i + 1, y + 9 - i, color);
      }
      String side = Math.abs(turn) < 70 ? "" : turn < 0 ? "◀ " : "▶ ";
      boolean below = road.low() > -100 && minecraft.player.getY() < road.low() && far < 60;
      g.centeredText(minecraft.font, below ? Towns.NAMES[road.town()] + "  ·  빛기둥 안에 서 있으면 올라갑니다" : side + Towns.NAMES[road.town()] + "  ·  " + (int)far + "m", w / 2, y + 13, 0xFFFFE9B8);
   }

   /** Eight winds, for those who want to walk there. */
   private static String wind(Vec3 to) {
      return new String[] {"남쪽", "남서쪽", "서쪽", "북서쪽", "북쪽", "북동쪽", "동쪽", "남동쪽"}[Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(-to.x, to.z)) / 45), 8)];
   }

   private static Waystone.Road road(int town) {
      for (Waystone.Road road : roads) {
         if (road.town() == town) {
            return road;
         }
      }
      return null;
   }

   private void go() {
      Chronicle.ask(12, pick);
      onClose();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
      super.extractRenderState(g, mouseX, mouseY, partial);
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null) {
         return;
      }
      spots.clear();
      mx = ux(mouseX);
      my = uy(mouseY);
      float s = size();
      int here = here(), seen = Guide.page.getIntOr("towns", 0);
      g.pose().pushMatrix();
      g.pose().translate(width * 0.5F, height * 0.5F);
      g.pose().scale(s, s);
      g.pose().translate(-W * 0.5F, -H * 0.5F);
      pic(g, BACK, 0, 0, W, H, 0, 0, W * 2, H * 2, W * 2, H * 2, -1);
      mid(g, "텔레포트 소환석", W / 2, 15, GOLD);
      for (int i = 0; i < roads.length; i++) {
         int town = roads[i].town(), y = 38 + i * 28;
         boolean on = town == pick, near = over(20, y, 118, 26), at = town == here;
         g.fill(20, y, 138, y + 26, on ? 0xD02A3E78 : near ? 0xA0223262 : 0x800C1430);
         g.fill(20, y, 22, y + 26, 0xFF000000 | Towns.COLORS[town]);
         if (on) {
            edge(g, 20, y, 118, 26, 0xFFE8C36A);
         }
         boolean open = known(town), led = Guide.page.getIntOr("goal", 0) == town + 1;
         txt(g, Towns.NAMES[town], 29, y + 4, on ? GOLD : open ? TEXT : DIM);
         fit(g, open ? Towns.AREAS[town] : "아직 저장하지 않은 마을", 29, y + 15, 100, open ? SOFT : DIM, 0.85F);
         String mark = at ? "현재" : led ? "안내 중" : "";
         if (!mark.isEmpty()) {
            fit(g, mark, 136 - (int)(font.width(mark) * 0.8F), y + 5, 40, at ? BLUE : GREEN, 0.8F);
         }
         spots.add(new Spot(20, y, 118, 26, () -> pick = town));
      }
      Waystone.Road to = road(pick);
      if (to != null) {
         int town = to.town();
         pic(g, gui("town_" + Towns.KEYS[town]), 148, 38, 264, 132, 0, 0, 528, 264, 528, 264, -1);
         boolean open = known(town), led = Guide.page.getIntOr("goal", 0) == town + 1;
         if (!open) {
            g.fill(148, 38, 412, 170, 0x9A060A1C);
         }
         g.fillGradient(148, 126, 412, 170, 0x00060A1C, 0xE0060A1C);
         edge(g, 147, 37, 266, 134, 0xFFB08A48);
         fit(g, Towns.NAMES[town], 156, 138, 180, GOLD, 1.6F);
         txt(g, Towns.AREAS[town], 156, 156, TEXT);
         Vec3 way = foot(to).subtract(player.position());
         String far = abroad(Minecraft.getInstance()) ? "다른 세계" : (open ? "" : wind(way) + " ") + (int)Math.sqrt(way.x * way.x + way.z * way.z) + "m";
         txt(g, far, 406 - font.width(far), 156, BLUE);
         wrap(g, Towns.TELLS[town], 150, 178, 260, SOFT, 3);
         if ((seen >> town & 1) == 0 && town > 0) {
            fit(g, "첫 방문 선물이 기다립니다", 150, 217, 156, GREEN, 1);
         }
         if (open || town == here) {
            button(g, town == here ? "지금 있는 마을" : "이동하기", 312, 212, 98, town != here, this::go);
         } else {
            mid(g, "직접 찾아가 소환석을", 280, 84, TEXT);
            mid(g, "저장해야 이동할 수 있습니다", 280, 96, TEXT);
            button(g, led ? "안내 끄기" : "길 안내", 312, 212, 98, true, () -> Chronicle.ask(16, town));
         }
      }
      int fresh = Motion.clock - openedAt;
      if (fresh < 5) {
         g.fill(14, 32, 418, 238, (int)(170 * (1 - (fresh + partial) / 6)) << 24 | 0x060A1C);
      }
      g.pose().popMatrix();
   }
}
