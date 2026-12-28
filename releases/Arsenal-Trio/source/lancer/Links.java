package trio.mix;import org.spongepowered.asm.mixin.Mixin;
@Mixin(targets="net.minecraft.client.Camera",remap=false) abstract class LinkCamera {}
@Mixin(targets="net.minecraft.client.player.AbstractClientPlayer",remap=false) abstract class LinkAbstractClientPlayer {}
@Mixin(targets="net.minecraft.client.renderer.GameRenderer",remap=false) abstract class LinkGameRenderer {}
@Mixin(targets="net.minecraft.commands.Commands",remap=false) abstract class LinkCommands {}
@Mixin(targets="net.minecraft.server.level.ServerPlayer",remap=false) abstract class LinkServerPlayer {}
@Mixin(targets="net.minecraft.client.renderer.LevelRenderer",remap=false) abstract class LinkLevelRenderer {}
@Mixin(targets="net.minecraft.client.Options",remap=false) abstract class LinkOptions {}
@Mixin(targets="net.minecraft.client.player.KeyboardInput",remap=false) abstract class LinkKeyboardInput {}
@Mixin(targets="net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl",remap=false) abstract class LinkClientCommonPacketListenerImpl {}
@Mixin(targets="net.minecraft.server.MinecraftServer",remap=false) abstract class LinkMinecraftServer {}
@Mixin(targets="net.minecraft.server.network.ServerGamePacketListenerImpl",remap=false) abstract class LinkServerGamePacketListenerImpl {}
@Mixin(targets="net.minecraft.client.renderer.entity.LivingEntityRenderer",remap=false) abstract class LinkLivingEntityRenderer {}
@Mixin(targets="net.minecraft.server.packs.repository.PackRepository",remap=false) abstract class LinkPackRepository {}
@Mixin(targets="net.minecraft.client.Minecraft",remap=false) abstract class LinkMinecraft {}
@Mixin(targets="net.minecraft.client.gui.Hud",remap=false) abstract class LinkHud {}
@Mixin(targets="net.minecraft.client.renderer.ItemInHandRenderer",remap=false) abstract class LinkItemInHandRenderer {}
