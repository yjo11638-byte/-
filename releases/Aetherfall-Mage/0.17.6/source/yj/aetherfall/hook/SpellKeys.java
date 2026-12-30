/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall.hook;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Spells;

@Mixin(value={KeyMapping.class})
abstract class SpellKeys {
    SpellKeys() {
    }

    @Inject(method={"set"}, at={@At(value="HEAD")}, cancellable=true)
    private static void aetherfall$set(InputConstants.Key key, boolean value, CallbackInfo ci) {
        if (Spells.edge(key, value) && value) {
            ci.cancel();
        }
    }

    @Inject(method={"click"}, at={@At(value="HEAD")}, cancellable=true)
    private static void aetherfall$click(InputConstants.Key key, CallbackInfo ci) {
        if (Spells.claim(key)) {
            ci.cancel();
        }
    }
}

