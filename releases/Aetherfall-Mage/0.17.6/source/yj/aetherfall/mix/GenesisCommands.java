/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall.mix;

import genesis.Authority;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={Commands.class})
abstract class GenesisCommands {
    GenesisCommands() {
    }

    @Inject(method={"<init>"}, at={@At(value="RETURN")})
    private void genesis$register(CallbackInfo ci) {
        Authority.register((Commands)this);
    }
}

