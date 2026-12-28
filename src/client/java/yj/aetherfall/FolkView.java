package yj.aetherfall;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Draws the people of the towns as the little round figures they are, and lets them blink, wave, chatter and sleep. */
public final class FolkView {
   private static final int SLOT = 100;
   private static final Map<Integer, String> told = new HashMap<>();
   private static final Map<Integer, Actor> actors = new HashMap<>();
   private static Object level;

   private FolkView() {
   }

   /** Someone the client can see. */
   static final class Actor {
      final Folk.One one;
      final FoeModel model;
      final Map<String, Bones.Clip> moves;
      final int id;
      private final float[] turn;
      private final float[] shift;
      private final float[] sideTurn;
      private final float[] sideShift;
      private final float[] bone;
      private final int head;
      private final int hand;
      private final int[] lids;
      private final int[] arm;
      private float walk;
      private float chat;
      private double last;
      private String act = "";
      private int begun = -1000;
      private int greeted = -10000;
      private int chatting = -1000;

      Actor(int id, Folk.One one) {
         this.id = id;
         this.one = one;
         model = FoeModel.get("folk/" + one.id());
         moves = FoeModel.moves("folk/folk");
         int n = model.bones.length;
         turn = new float[n * 4];
         shift = new float[n * 3];
         sideTurn = new float[n * 4];
         sideShift = new float[n * 3];
         bone = new float[n * 12];
         head = model.bone("head");
         hand = model.bone("held.R");
         lids = new int[] {model.bone("lid.L"), model.bone("lid.R")};
         arm = new int[] {model.bone("armU.R"), model.bone("armL.R"), model.bone("hand.R")};
      }

      private void start(String name) {
         act = name;
         begun = Motion.clock;
      }

      private void blend(float w) {
         if (w <= 0) {
            return;
         }
         for (int i = 0; i < model.bones.length; i++) {
            FoeModel.mix(turn, i * 4, sideTurn, i * 4, w, turn, i * 4);
         }
         for (int i = 0; i < shift.length; i++) {
            shift[i] += (sideShift[i] - shift[i]) * w;
         }
      }

      private Bones.Clip habit(long slot) {
         return moves.get(switch ((int)Math.floorMod(slot * 7919 + id * 31L, 6L)) {
            case 3, 4 -> "sway";
            case 5 -> "look";
            default -> "idle";
         });
      }

      private void eyes(boolean shut) {
         for (int lid : lids) {
            if (lid >= 0) {
               // the closed eyes wait in front of the face; see LID in art/folk.py
               shift[lid * 3 + 2] = -model.rest[lid * 3 + 2] * 0.7507F - (shut ? 0 : 0.14F);
            }
         }
      }

      private void solve(boolean empty) {
         model.solve(turn, shift, bone);
         if (empty && hand >= 0) {
            for (int row = 0; row < 3; row++) {
               int k = hand * 12 + row * 4;
               bone[k + 3] += bone[k] * model.rest[hand * 3] + bone[k + 1] * model.rest[hand * 3 + 1] + bone[k + 2] * model.rest[hand * 3 + 2];
               bone[k] = bone[k + 1] = bone[k + 2] = 0;
            }
         }
      }

      private void pose(LivingEntityRenderState state, float partial, boolean speaking) {
         double clock = Motion.clock + partial, now = clock + id % 97 * 11.3;
         if (state.hasPose(Pose.SLEEPING)) {
            moves.get("sleep").sample(model.bones, now, turn, shift);
            eyes(true);
            solve(true);
            last = clock;
            return;
         }
         float step = (float)Math.min(1, Math.max(0, clock - last));
         last = clock;
         long slot = (long)Math.floor(now / SLOT);
         double in = now - slot * SLOT;
         habit(slot).sample(model.bones, in, turn, shift);
         if (in > SLOT - 12) {
            habit(slot + 1).sample(model.bones, in - SLOT, sideTurn, sideShift);
            float f = (float)(in - SLOT + 12) / 12;
            blend(f * f * (3 - 2 * f));
         }
         walk += (Math.min(1, state.walkAnimationSpeed * 3) - walk) * step * 0.35F;
         if (walk > 0.02F) {
            moves.get("walk").sample(model.bones, state.walkAnimationPos * 3.6, sideTurn, sideShift);
            blend(walk);
         }
         chat += ((speaking || Motion.clock < chatting ? 1 : 0) - chat) * step * 0.2F;
         if (chat > 0.02F) {
            moves.get("talk").sample(model.bones, now, sideTurn, sideShift);
            blend(chat * (1 - walk * 0.7F));
         }
         boolean merry = false;
         Bones.Clip clip = moves.get(act);
         if (clip != null) {
            double t = clock - begun;
            if (t >= clip.length()) {
               act = "";
            } else {
               clip.sample(model.bones, t, sideTurn, sideShift);
               blend((float)Math.max(0, Math.min(1, Math.min(t / 4, (clip.length() - t) / 5))) * (1 - walk * 0.8F));
               merry = t > 5 && t < clip.length() - 7;
            }
         }
         Bones.Clip held = moves.get(one.hold());
         if (held != null) {
            held.sample(model.bones, 0, sideTurn, sideShift);
            for (int i : arm) {
               FoeModel.mix(turn, i * 4, sideTurn, i * 4, 0.94F - walk * 0.12F, turn, i * 4);
            }
         }
         FoeModel.twist(turn, head, 1, (float)Math.toRadians(-Math.max(-55, Math.min(55, state.yRot))) * 0.85F, true);
         FoeModel.twist(turn, head, 0, (float)Math.toRadians(Math.max(-30, Math.min(30, state.xRot))) * 0.7F, true);
         for (int i = 1; i <= 3; i++) {
            FoeModel.twist(turn, model.bone("cape" + i), 0, walk * (i == 1 ? 0.35F : 0.12F) + (float)Math.sin(now * 0.08 - i) * 0.03F * i, false);
         }
         int wait = 66 + id % 43;
         double blink = now % wait;
         eyes(merry || blink < 3.2 || id % 3 == 0 && blink > 9 && blink < 12 || chat > 0.5F && now % 90 > 72);
         solve(false);
      }
   }

   private static void reset() {
      Object now = Minecraft.getInstance().level;
      if (level != now) {
         level = now;
         told.clear();
         actors.clear();
      }
   }

   static void accept(Folk.Face message) {
      reset();
      told.put(message.entity(), message.look());
   }

   static void tick() {
      reset();
      ClientLevel world = Minecraft.getInstance().level;
      if (world != null && Motion.clock % 40 == 0) {
         actors.keySet().removeIf(id -> world.getEntity(id) == null);
      }
   }

   /** Someone spoke a line without a window: the one the player is looking at. */
   static void said() {
      if (Minecraft.getInstance().hitResult instanceof EntityHitResult hit) {
         Actor actor = actors.get(hit.getEntity().getId());
         if (actor != null) {
            actor.chatting = Motion.clock + 70;
            actor.greeted = Motion.clock;
         }
      }
   }

   private static Folk.One look(AbstractVillager who) {
      Folk.One one = Folk.named(who);
      if (one == null && told.containsKey(who.getId())) {
         one = Folk.ALL.get(told.get(who.getId()));
      }
      return one == null ? Folk.stranger(who) : one;
   }

   /** Called while a living entity is prepared for drawing. Returns null for everyone who is drawn as usual. */
   public static Object prepare(LivingEntity entity, LivingEntityRenderState state, float partial) {
      if (!(entity instanceof AbstractVillager who)) {
         return null;
      }
      reset();
      Folk.One one = look(who);
      Actor actor = actors.get(entity.getId());
      if (actor == null || actor.one != one) {
         actor = new Actor(entity.getId(), one);
         actors.put(entity.getId(), actor);
      }
      Minecraft minecraft = Minecraft.getInstance();
      String speaker = Talk.speaker();
      boolean speaking = speaker != null && speaker.equals(one.name());
      // whoever comes close is greeted, but not every time
      if (minecraft.player != null && !speaking && actor.walk < 0.3F && !state.hasPose(Pose.SLEEPING) && Motion.clock - actor.greeted > 1500 && minecraft.player.distanceToSqr(entity) < 30 && who.hasLineOfSight(minecraft.player)) {
         actor.greeted = Motion.clock;
         if (Math.floorMod(entity.getId() * 7 + Motion.clock / 1500, 3) > 0) {
            actor.start(one.sex() == 'g' || one.sex() == 'b' ? "hop" : "wave");
         }
      }
      actor.pose(state, partial, speaking);
      if (state.nameTag != null) {
         state.nameTagAttachment = new Vec3(0, actor.model.height * size(state) - 0.24, 0);
      }
      return actor;
   }

   public static boolean is(Object folk) {
      return folk instanceof Actor;
   }

   private static float size(LivingEntityRenderState state) {
      return state.scale * (state.isBaby ? 0.62F : 1);
   }

   /** Draws the figure instead of the villager; false where the villager still serves, as for the shadows of a shader pack. */
   public static boolean submit(Object folk, LivingEntityRenderState state, PoseStack pose) {
      if (Late.shadow()) {
         return false;
      }
      if (state.isInvisible || RenderSystem.outputColorTextureOverride != null) {
         return true;
      }
      Actor actor = (Actor)folk;
      float size = size(state);
      pose.pushPose();
      Direction bed = state.hasPose(Pose.SLEEPING) ? state.bedOrientation : null;
      if (bed != null) {
         // on the back, the head on the pillow and the face up
         float x = bed.getStepX(), z = bed.getStepZ();
         pose.translate(-x * size, 0.07F, -z * size);
         pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(-z, 0, x, x, 0, z, 0, 1, 0)));
      } else {
         pose.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
         if (state.deathTime > 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(90 * (float)Math.min(1, Math.sqrt(Math.max(0, state.deathTime - 1) / 20 * 1.6))));
         }
      }
      pose.scale(size, size, size);
      double far = Math.sqrt(state.distanceToCameraSq) / size;
      FoeMesh.folk(actor.model, actor.bone, pose.last().pose(), size, state.lightCoords, state.hasRedOverlay, far > 44 ? 2 : far > 20 ? 1 : 0);
      pose.popPose();
      return true;
   }

   /** Reads everyone and everything they can do, for the tests. */
   static String check() throws java.io.IOException {
      Map<String, Bones.Clip> moves = FoeModel.moves("folk/folk");
      for (String need : new String[] {"idle", "sway", "look", "walk", "talk", "wave", "hop", "sleep", "carry", "staff", "hang"}) {
         if (!moves.containsKey(need)) {
            return "no move " + need;
         }
      }
      for (Folk.One one : Folk.ALL.values()) {
         Actor actor = new Actor(1, one);
         String wrong = FoeMesh.check("folk/" + one.id(), actor.model.bones.length);
         if (wrong == null && (actor.head < 0 || actor.lids[0] < 0 && !one.id().equals("hanabi_c") && !one.id().equals("luminar_d"))) {
            wrong = "no head or eyelids";
         }
         if (wrong == null && !one.hold().equals("-") && (!moves.containsKey(one.hold()) || actor.hand < 0)) {
            wrong = "cannot " + one.hold();
         }
         if (wrong == null && (actor.model.height < 0.9F || actor.model.height > 2.3F)) {
            wrong = "is " + actor.model.height + " tall";
         }
         if (wrong != null) {
            return one.id() + ": " + wrong;
         }
      }
      return null;
   }
}
