/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.MageNet;
import yj.aetherfall.Spells;

public final class SpellPose {
    private static final Map<Integer, Beat> active = new HashMap<Integer, Beat>();

    static void begin(MageNet.Glyph g) {
        if (g.flags() >= 1 && g.flags() <= 6) {
            active.put(g.id(), new Beat(g.flags(), System.nanoTime(), (g.flags() == 6 ? 0.71 : (g.flags() == 4 ? 0.39 : 0.52)) + (double)g.stage() * 0.038));
        }
    }

    static void tick(boolean reset) {
        if (reset) {
            active.clear();
        } else if (!active.isEmpty()) {
            active.values().removeIf(b -> b.phase() >= 1.0f);
        }
    }

    private static Beat find(LivingEntity p) {
        if (active.isEmpty() || p == null || !p.isAlive() || p.isSleeping() || p.isSwimming() || p.isFallFlying()) {
            return null;
        }
        Beat b = active.get(p.getId());
        return b != null && Aetherfall.id(p.getMainHandItem()) == 2 ? b : null;
    }

    public static void hand(PoseStack stack, LivingEntity p) {
        Beat b = SpellPose.find(p);
        if (b == null) {
            return;
        }
        float u = b.phase();
        float v = b.shape(u);
        float s = p.getMainArm() == HumanoidArm.LEFT ? -1.0f : 1.0f;
        int kind = b.skill;
        float thrust = switch (kind) {
            case 1 -> 0.15f;
            case 4 -> -0.07f;
            case 5 -> 0.2f;
            default -> 0.095f;
        };
        float raise = switch (kind) {
            case 6 -> 0.115f;
            case 2, 3 -> 0.081f;
            case 4 -> -0.083f;
            default -> 0.03f;
        };
        float roll = switch (kind) {
            case 1 -> 0.47f - u;
            case 2 -> -0.21f;
            case 4 -> -0.29f;
            case 6 -> 0.21f;
            default -> 0.125f;
        };
        float gain = Spells.soft ? 0.45f : 1.0f;
        float echo = (v *= gain) * (float)Math.sin(Math.PI * Math.min(1.0, (double)u * 1.31));
        float sweep = switch (kind) {
            case 1 -> 0.26f * (u * 2.34f - 0.92f);
            case 2 -> -0.089f * (1.0f - u);
            case 4 -> 0.11f;
            case 5 -> 0.2f * (u - 0.23f);
            case 6 -> -0.058f;
            default -> 0.032f;
        };
        stack.translate((-0.076 + (double)sweep) * (double)s * (double)v, (double)(raise * v + (kind == 3 ? 0.064f : (kind == 4 ? -0.062f : 0.0f)) * echo), (double)(-thrust * v));
        stack.translate(0.51 * (double)s, -0.43, -0.71);
        stack.mulPose((Quaternionfc)new Quaternionf().rotateZ(s * roll * v).rotateX((kind == 3 ? 0.29f : -0.16f) * v).rotateY(s * (0.17f * v + (kind == 5 ? -0.23f : (kind == 2 ? 0.18f : 0.0f)) * echo)));
        stack.translate(-0.51 * (double)s, 0.43, 0.71);
    }

    public static void body(PlayerModel model, LivingEntity p) {
        Beat b = SpellPose.find(p);
        if (b == null) {
            return;
        }
        float u = b.phase();
        float v = b.shape(u);
        int k = b.skill;
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart other = right ? model.leftArm : model.rightArm;
        float s = right ? 1.0f : -1.0f;
        float f = arm.xRot;
        arm.xRot = f + ((switch (k) {
            case 4 -> 0.47f;
            case 3, 6 -> -1.98f;
            default -> -1.51f;
        }) - arm.xRot) * v;
        other.xRot += (-0.87f - other.xRot) * v;
        arm.yRot = arm.yRot + s * (k == 1 ? -0.84f + 2.08f * u : -0.2f) * v;
        arm.zRot = arm.zRot + s * (k == 4 ? 0.67f : 0.24f) * v;
        other.zRot = other.zRot - s * (k == 6 || k == 5 ? 0.81f : 0.31f) * v;
        model.body.xRot = model.body.xRot + (k == 4 ? 0.23f : -0.06f) * v;
        float follow = (float)Math.sin(Math.min(1.0, (double)u * 1.18) * Math.PI) * v;
        switch (k) {
            case 1: {
                float turn = s * (2.6f * u - 0.81f) * v;
                model.body.yRot += 0.56f * turn;
                arm.yRot += 0.72f * turn;
                other.yRot -= 0.42f * turn;
                break;
            }
            case 2: {
                other.xRot -= 0.55f * follow;
                other.yRot += s * (0.57f * v - 0.39f * follow);
                arm.zRot += s * (0.36f * v - 0.58f * follow);
                break;
            }
            case 3: {
                other.xRot -= 0.69f * follow;
                other.zRot -= 0.52f * s * follow;
                model.head.xRot -= 0.19f * v;
                break;
            }
            case 4: {
                other.xRot += 1.41f * v;
                other.zRot -= s * 0.36f * v;
                model.body.yRot += s * 0.23f * v;
                break;
            }
            case 5: {
                arm.zRot += s * 0.85f * follow;
                other.yRot -= s * 0.43f * follow;
                break;
            }
            case 6: {
                arm.yRot -= s * 0.26f * follow;
                other.xRot -= 0.47f * follow;
                model.head.xRot += 0.12f * follow;
            }
        }
    }

    private record Beat(int skill, long start, double duration) {
        float phase() {
            return (float)Math.clamp((double)(System.nanoTime() - this.start) * 1.0E-9 / this.duration, 0.0, 1.0);
        }

        float shape(float u) {
            float peak = this.skill == 6 || this.skill == 2 ? 0.28f : 0.16f;
            float x = u < peak ? u / peak : (1.0f - u) / (1.0f - peak);
            return x * x * (3.0f - 2.0f * x);
        }
    }
}

