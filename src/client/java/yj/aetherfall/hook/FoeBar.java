package yj.aetherfall.hook;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.FoeHud;

/** The bosses have a bar of their own; every other bar stays as it is, below it. */
@Mixin(BossHealthOverlay.class)
abstract class FoeBar {
   @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
   private Collection<LerpingBossEvent> aetherfall$bars(Map<UUID, LerpingBossEvent> events, GuiGraphicsExtractor graphics) {
      return FoeHud.bars(events.values(), graphics);
   }

   @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("RETURN"))
   private void aetherfall$done(GuiGraphicsExtractor graphics, CallbackInfo info) {
      FoeHud.done(graphics);
   }
}