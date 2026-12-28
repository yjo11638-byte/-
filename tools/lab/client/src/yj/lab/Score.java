package yj.lab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.*;

@Mixin(Spells.class)
abstract class Score {
  @Inject(method="frame",at=@At("HEAD"))
  private static void mageLab$cue(MageNet.Frame frame, CallbackInfo ci) {
    Probe.cues(frame);
  }
}
