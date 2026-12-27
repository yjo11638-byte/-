package swordmaster;

import static java.lang.constant.ConstantDescs.*;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Connects the mod to Minecraft 26.2 while its classes load. Each hook is one static call at the start or the end of a
 * method; the game's files are never changed. On a dedicated server the client classes never load, so only Order runs.
 */
public final class Weave implements ClassFileTransformer {
    private static final String MC = "net/minecraft/", CL = MC + "client/";
    /** Emits code at the start of a method, before a return, or right after a call. */
    private interface Emit { void to(CodeBuilder b); }
    private record Hook(String method, String has, Emit start, Emit end, String after, Emit then) {}
    private static final Map<String, List<Hook>> HOOKS = new HashMap<>();

    private static ClassDesc c(String n) { return ClassDesc.ofInternalName(n); }
    private static void call(CodeBuilder b, String owner, String name, ClassDesc ret, ClassDesc... args) { b.invokestatic(c("swordmaster/" + owner), name, MethodTypeDesc.of(ret, args)); }
    private static Hook start(String m, String has, Emit e) { return new Hook(m, has, e, null, null, null); }
    private static Hook end(String m, String has, Emit e) { return new Hook(m, has, null, e, null, null); }

    static {
        String commands = MC + "commands/Commands", server = MC + "server/MinecraftServer", game = MC + "server/network/ServerGamePacketListenerImpl", sp = MC + "server/level/ServerPlayer";
        HOOKS.put(commands, List.of(end("<init>", "", b -> call(b.aload(0), "Order", "register", CD_void, c(commands)))));
        HOOKS.put(server, List.of(end("tickServer", "", b -> call(b.aload(0), "Order", "tick", CD_void, c(server))), start("stopServer", "()V", b -> call(b.aload(0), "Order", "stop", CD_void, c(server)))));
        HOOKS.put(game, List.of(start("handleCustomPayload", "ServerboundCustomPayloadPacket", b -> call(b.aload(0).aload(1), "Order", "inbound", CD_void, c(game), c(MC + "network/protocol/common/ServerboundCustomPayloadPacket")))));
        HOOKS.put(sp, List.of(start("hurtServer", "", b -> { call(b.aload(0).aload(1).aload(2).fload(3), "Order", "shield", CD_boolean, c(sp), c(MC + "server/level/ServerLevel"), c(MC + "world/damagesource/DamageSource"), CD_float); b.ifThen(x -> x.iconst_0().ireturn()); })));

        String mc = CL + "Minecraft", cam = CL + "Camera", gr = CL + "renderer/GameRenderer", lr = CL + "renderer/LevelRenderer", hud = CL + "gui/Hud", opt = CL + "Options", in = CL + "player/KeyboardInput", net = CL + "multiplayer/ClientCommonPacketListenerImpl";
        String ler = CL + "renderer/entity/LivingEntityRenderer", les = CL + "renderer/entity/state/LivingEntityRenderState", ers = CL + "renderer/entity/state/EntityRenderState", ps = "com/mojang/blaze3d/vertex/PoseStack", snc = CL + "renderer/SubmitNodeCollector", crs = CL + "renderer/state/level/CameraRenderState", rep = MC + "server/packs/repository/PackRepository", cpp = MC + "network/protocol/common/ClientboundCustomPayloadPacket", gge = CL + "gui/GuiGraphicsExtractor", dt = CL + "DeltaTracker";
        HOOKS.put(mc, List.of(
            start("startAttack", "()Z", b -> { call(b, "Client", "attack", CD_boolean); b.ifThen(x -> x.iconst_1().ireturn()); }),
            start("continueAttack", "(Z)V", b -> { call(b.iload(1), "Client", "holding", CD_boolean, CD_boolean); b.ifThen(x -> x.return_()); }),
            start("startUseItem", "()V", b -> { call(b, "Client", "use", CD_boolean); b.ifThen(x -> x.return_()); }),
            end("tick", "()V", b -> call(b, "Client", "tick", CD_void))));
        HOOKS.put(cam, List.of(end("alignWithEntity", "(F)V", b -> call(b.aload(0).fload(1), "Client", "camera", CD_void, c(cam), CD_float)), end("calculateFov", "(F)F", b -> call(b, "Client", "fov", CD_float, CD_float))));
        HOOKS.put(gr, List.of(
            new Hook("renderLevel", "", null, null, lr + ".render", b -> call(b.aload(0).aload(10), "Client", "draw", CD_void, c(gr), c("org/joml/Matrix4f"))),
            end("render", dt, b -> call(b.aload(0), "Client", "drawn", CD_void, c(gr)))));
        HOOKS.put(lr, List.of(start("addCloudsPass", "", b -> { call(b, "Client", "clouds", CD_boolean); b.ifThen(x -> x.return_()); })));
        HOOKS.put(CL + "renderer/ItemInHandRenderer", List.of(start("submitHandsWithItems", "", b -> { call(b, "Client", "hands", CD_boolean); b.ifThen(x -> x.return_()); })));
        HOOKS.put(ler, List.of(start("submit", "(L" + les + ";", b -> { call(b.aload(1), "Client", "masks", CD_boolean, c(les)); b.ifThen(x -> x.aload(0).aload(1).aload(2).aload(3).aload(4).invokespecial(c(CL + "renderer/entity/EntityRenderer"), "submit", MethodTypeDesc.of(CD_void, c(ers), c(ps), c(snc), c(crs))).return_()); })));
        HOOKS.put(hud, List.of(end("extractRenderState", gge, b -> call(b.aload(1), "Client", "hud", CD_void, c(gge)))));
        HOOKS.put(net, List.of(start("handleCustomPayload", "(L" + cpp + ";)V", b -> { call(b.aload(1), "Client", "inbound", CD_boolean, c(cpp)); b.ifThen(x -> x.return_()); })));
        HOOKS.put(CL + "player/AbstractClientPlayer", List.of(start("getFieldOfViewModifier", "(ZF)F", b -> { call(b.aload(0), "Client", "steady", CD_boolean, c(CL + "player/AbstractClientPlayer")); b.ifThen(x -> x.fconst_1().freturn()); })));
        HOOKS.put(opt, List.of(start("load", "()V", b -> call(b.aload(0), "Client", "keys", CD_void, c(opt)))));
        HOOKS.put(in, List.of(end("tick", "()V", b -> call(b.aload(0), "Client", "steer", CD_void, c(CL + "player/ClientInput")))));
        HOOKS.put(rep, List.of(end("<init>", "", b -> call(b.aload(0), "Shelf", "attach", CD_void, c(rep)))));
    }

    public static void premain(String args, Instrumentation in) {
        in.addTransformer(new Weave());
        System.out.println("[SwordMaster] Aetherfall Sword Master for Minecraft Java 26.2");
    }
    @Override public byte[] transform(ClassLoader loader, String who, Class<?> cls, ProtectionDomain domain, byte[] bytes) {
        List<Hook> hooks = who == null ? null : HOOKS.get(who);
        if (hooks == null || cls != null) return null;
        try {
            var cf = ClassFile.of(); byte[] out = bytes; int done = 0;
            for (Hook h : hooks) {
                int[] n = {0};
                out = cf.transformClass(cf.parse(out), ClassTransform.transformingMethodBodies(m -> m.methodName().equalsString(h.method) && m.methodType().stringValue().contains(h.has) && (m.flags().flagsMask() & ClassFile.ACC_BRIDGE) == 0, new CodeTransform() {
                    @Override public void atStart(CodeBuilder b) { if (h.start != null) { h.start.to(b); n[0]++; } }
                    @Override public void accept(CodeBuilder b, CodeElement e) {
                        if (h.end != null && e instanceof ReturnInstruction) { h.end.to(b); n[0]++; }
                        b.with(e);
                        if (h.after != null && e instanceof InvokeInstruction i && (i.owner().asInternalName() + "." + i.name().stringValue()).equals(h.after)) { h.then.to(b); n[0]++; }
                    }
                }));
                if (n[0] == 0) System.err.println("[SwordMaster] hook not found: " + who + "." + h.method); else done++;
            }
            System.out.println("[SwordMaster] attached " + who + " (" + done + "/" + hooks.size() + ")");
            return out;
        } catch (Throwable t) { System.err.println("[SwordMaster] could not attach " + who); t.printStackTrace(); return null; }
    }
}
