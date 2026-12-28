package yj.lab;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Probe;

/** Lab only: the picture from a place of our own, with the caster in it. */
@Mixin(Camera.class)
abstract class Eye {
  @Shadow private boolean detached;
  @Shadow protected abstract void setRotation(float yaw, float pitch);
  @Shadow protected abstract void setPosition(Vec3 at);
  @Inject(method="alignWithEntity",at=@At("TAIL"))
  private void mageLab$eye(float part, CallbackInfo ci) {
    double[] e=Probe.eye;
    if(e==null)return;
    setRotation((float)e[3],(float)e[4]);
    setPosition(new Vec3(e[0],e[1],e[2]));
    detached=true;
  }
}
