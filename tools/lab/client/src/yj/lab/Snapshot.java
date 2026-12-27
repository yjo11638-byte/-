package yj.lab;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class Snapshot{
    @Inject(method="render",at=@At("RETURN"))
    private void lab$frame(CallbackInfo ci){yj.aetherfall.Probe.frame((GameRenderer)(Object)this);}
}
