package yj.lab;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Monitor{
    @Inject(method="tick",at=@At("RETURN"))
    private void lab$step(CallbackInfo ci){yj.aetherfall.Probe.step((Minecraft)(Object)this);}
}
