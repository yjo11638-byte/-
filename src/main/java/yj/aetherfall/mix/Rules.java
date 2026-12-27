package yj.aetherfall.mix;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Rule;

@Mixin(Commands.class)
abstract class Rules {
   @Shadow
   @Final
   private CommandDispatcher<CommandSourceStack> dispatcher;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void aetherfall$rules(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo info) {
      Rule.register(this.dispatcher);
   }
}