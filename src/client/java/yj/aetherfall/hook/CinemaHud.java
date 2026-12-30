package yj.aetherfall.hook;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import genesis.Rite;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide just the caster's instruments for the rail shot. No F1 changes and
 * no impact on screens, chat input, sound captions, or the debug interface. */
@Mixin(Hud.class)
abstract class CinemaHud {
    @Shadow private Component title;

    @Inject(method = {"extractCrosshair", "extractHotbarAndDecorations", "extractOverlayMessage",
                      "extractEffects", "extractScoreboardSidebar", "extractBossOverlay", "extractChat"},
            at = @At("HEAD"), cancellable = true)
    private void aetherfall$instruments(CallbackInfo ci) {
        if (Rite.inFrame()) ci.cancel();
    }

    @Inject(method = "extractTitle", at = @At("HEAD"), cancellable = true)
    private void aetherfall$award(CallbackInfo ci) {
        if (aetherfall$pendingLevel()) ci.cancel();
    }

    // Make the existing tick guard skip just the level-up countdown.
    // The original text, subtitle and times remain owned by Minecraft.
    @ModifyExpressionValue(method = "tick()V", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/Hud;titleTime:I", opcode = Opcodes.GETFIELD, ordinal = 0))
    private int aetherfall$holdAward(int left) {
        return left > 0 && aetherfall$pendingLevel() ? 0 : left;
    }

    private boolean aetherfall$pendingLevel() {
        return title != null && Rite.inFrame() && title.getString().contains("Lv.");
    }
}
