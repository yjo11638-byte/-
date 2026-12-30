package trio.mix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.player.LocalPlayer;
@Mixin(targets="yj.aetherfall.Hands",remap=false)
abstract class StaffInput {
 @Inject(method="use",at=@At("HEAD"),cancellable=true)
 private static void sidera$use(CallbackInfoReturnable<Boolean> c){if(yj.aetherfall.TrioMage.useStaff()||yj.aetherfall.TrioMage.battle())c.setReturnValue(true);}
 @Inject(method="attack",at=@At("HEAD"),cancellable=true)
 private static void sidera$attack(LocalPlayer p,CallbackInfoReturnable<Boolean> c){if(yj.aetherfall.TrioMage.fire()||yj.aetherfall.TrioMage.battle())c.setReturnValue(true);}
}