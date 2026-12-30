package trio.mix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
@Mixin(targets="yj.aetherfall.AstralHud",remap=false)
abstract class MagePanelMixin {
    // Preserve weapon, debug and cutscene visibility checks in the original HUD.
    @Inject(method="hud",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiWidth()I",ordinal=0),cancellable=true,require=1)
    private static void trio$skills(GuiGraphicsExtractor g,DeltaTracker time,CallbackInfo ci){
        if(yj.aetherfall.TrioMage.draw(g))ci.cancel();
    }
}