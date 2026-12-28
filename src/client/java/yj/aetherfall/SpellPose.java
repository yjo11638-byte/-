package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

/** One local performance per server-approved gesture, shared by first and third person. */
public final class SpellPose {
  private static final Map<Integer, Beat> active = new HashMap<>();

  private record Beat(int skill, long start, double duration) {
    float phase() {
      return (float) Math.clamp((System.nanoTime() - start) * 1.e-9 / duration, 0., 1.);
    }

    float shape(float u) {
      float peak = skill == 6 || skill == 2 ? .28f : .16f;
      float x = u < peak ? u / peak : (1 - u) / (1 - peak);
      return x * x * (3 - 2 * x);
    }
  }

  static void begin(MageNet.Glyph g) {
    if (g.flags() >= 1 && g.flags() <= 6)
      active.put(
          g.id(),
          new Beat(
              g.flags(),
              System.nanoTime(),
              (g.flags() == 6 ? .71 : g.flags() == 4 ? .39 : .52) + g.stage() * .038));
  }

  static void tick(boolean reset) {
    if (reset) active.clear();
    else if (!active.isEmpty()) active.values().removeIf(b -> b.phase() >= 1);
  }

  private static Beat find(LivingEntity p) {
    if (active.isEmpty()
        || p == null
        || !p.isAlive()
        || p.isSleeping()
        || p.isSwimming()
        || p.isFallFlying()) return null;
    Beat b = active.get(p.getId());
    return b != null && Aetherfall.id(p.getMainHandItem()) == 2 ? b : null;
  }

  public static void hand(PoseStack stack, LivingEntity p) {
    Beat b = find(p);
    if (b == null) return;
    float u = b.phase(), v = b.shape(u), s = p.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
    int kind = b.skill;
    float thrust =
        switch (kind) {
          case 1 -> .15f;
          case 4 -> -.07f;
          case 5 -> .20f;
          default -> .095f;
        };
    float raise =
        switch (kind) {
          case 6 -> .115f;
          case 2, 3 -> .081f;
          case 4 -> -.083f;
          default -> .03f;
        };
    float roll =
        switch (kind) {
          case 1 -> .47f - u;
          case 2 -> -.21f;
          case 4 -> -.29f;
          case 6 -> .21f;
          default -> .125f;
        };
    float gain = Spells.soft ? .45f : 1;
    v *= gain;
    // A shorter impulse and slower release keep chained gestures legible.
    float echo = v * (float)Math.sin(Math.PI * Math.min(1., u*1.31));
    float sweep = switch (kind) {
      case 1 -> .26f * (u * 2.34f - .92f);
      case 2 -> -.089f * (1 - u);
      case 4 -> .11f;
      case 5 -> .20f * (u-.23f);
      case 6 -> -.058f;
      default -> .032f;
    };
    stack.translate((-.076+sweep)*s*v, raise*v + (kind==3?.064f:kind==4?-.062f:0)*echo, -thrust*v);
    stack.translate(.51 * s, -.43, -.71);
    stack.mulPose(
        new Quaternionf()
            .rotateZ(s * roll * v)
            .rotateX((kind == 3 ? .29f : -.16f) * v)
            .rotateY(s * (.17f * v + (kind==5?-.23f:kind==2?.18f:0)*echo)));
    stack.translate(-.51 * s, .43, .71);
  }

  public static void body(PlayerModel model, LivingEntity p) {
    Beat b = find(p);
    if (b == null) return;
    float u = b.phase(), v = b.shape(u);
    int k = b.skill;
    boolean right = p.getMainArm() == HumanoidArm.RIGHT;
    var arm = right ? model.rightArm : model.leftArm;
    var other = right ? model.leftArm : model.rightArm;
    float s = right ? 1 : -1;
    arm.xRot +=
        (switch (k) {
                  case 4 -> .47f;
                  case 3, 6 -> -1.98f;
                  default -> -1.51f;
                }
                - arm.xRot)
            * v;
    other.xRot += (-.87f - other.xRot) * v;
    arm.yRot += s * (k == 1 ? (-.84f + 2.08f * u) : -.20f) * v;
    arm.zRot += s * (k == 4 ? .67f : .24f) * v;
    other.zRot -= s * (k == 6 || k == 5 ? .81f : .31f) * v;
    model.body.xRot += (k == 4 ? .23f : -.06f) * v;
    float follow=(float)Math.sin(Math.min(1.,u*1.18)*Math.PI)*v;
    switch(k){
      case 1 -> {
        float turn=s*(2.6f*u-.81f)*v;
        model.body.yRot+=.56f*turn;
        arm.yRot+=.72f*turn;
        other.yRot-=.42f*turn;
      }
      case 2 -> {
        other.xRot-=.55f*follow;
        other.yRot+=s*(.57f*v-.39f*follow);
        arm.zRot+=s*(.36f*v-.58f*follow);
      }
      case 3 -> {
        other.xRot-=.69f*follow;
        other.zRot-=.52f*s*follow;
        model.head.xRot-=.19f*v;
      }
      case 4 -> {
        other.xRot+=1.41f*v;
        other.zRot-=s*.36f*v;
        model.body.yRot+=s*.23f*v;
      }
      case 5 -> {
        arm.zRot+=s*.85f*follow;
        other.yRot-=s*.43f*follow;
      }
      case 6 -> {
        arm.yRot-=s*.26f*follow;
        other.xRot-=.47f*follow;
        model.head.xRot+=.12f*follow;
      }
    }
  }
}
