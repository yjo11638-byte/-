package yj.aetherfall.hook;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import yj.aetherfall.FoeState;

@Mixin(EntityRenderState.class)
abstract class FoeMark implements FoeState {
   @Unique
   private Object aetherfall$foe;

   @Override
   public Object aetherfall$foe() {
      return aetherfall$foe;
   }

   @Override
   public void aetherfall$foe(Object foe) {
      aetherfall$foe = foe;
   }
}