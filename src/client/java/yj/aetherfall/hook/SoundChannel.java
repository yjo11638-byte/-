package yj.aetherfall.hook;

import com.mojang.blaze3d.audio.Channel;
import genesis.SoundVeil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Catch new streams and category/option changes even during complete silence.
@Mixin(Channel.class)
abstract class SoundChannel {
    @Shadow @Final private int source;

    @Redirect(method="setVolume",at=@At(value="INVOKE",target="Lorg/lwjgl/openal/AL10;alSourcef(IIF)V"))
    private void aetherfall$gain(int id,int parameter,float level){
        SoundVeil.gain(this,id,parameter,level);
    }
    @Inject(method="play",at=@At("HEAD"))
    private void aetherfall$start(CallbackInfo ci){SoundVeil.playing(this,source);}
    @Inject(method="destroy",at=@At("HEAD"))
    private void aetherfall$release(CallbackInfo ci){SoundVeil.release(this);}
}
