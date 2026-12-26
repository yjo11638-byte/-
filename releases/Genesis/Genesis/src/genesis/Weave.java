package genesis;

import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import static java.lang.constant.ConstantDescs.*;

/** 26.2, Mojang names. Installs narrow method callbacks in memory, no jar edits. */
public final class Weave implements ClassFileTransformer {
    private static final String S="net/minecraft/", C=S+"client/";
    private static final Map<String,String> HOOKS=Map.of(
        S+"commands/Commands","<init>",
        S+"server/MinecraftServer","tickServer",
        C+"multiplayer/chat/ChatListener","handleOverlay",
        C+"Minecraft","tick",
        C+"renderer/GameRenderer","renderLevel",
        C+"renderer/LevelRenderer","addCloudsPass",
        C+"Camera","alignWithEntity",
        C+"model/player/PlayerModel","setupAnim",
        C+"renderer/ItemInHandRenderer","submitHandsWithItems");
    public static void premain(String args,Instrumentation instrumentation) {
        instrumentation.addTransformer(new Weave());
        System.out.println("[GENESIS] Pre-Genesis | Java 26.2");
    }
    private static ClassDesc type(String n){ return ClassDesc.of(n.replace('/','.')); }
    private static void call(CodeBuilder b,String name,ClassDesc... params){
        b.invokestatic(type("genesis."+(name.equals("register")||name.equals("tick")?"Authority":"Rite")),name,MethodTypeDesc.of(CD_void,params));
    }
    public byte[] transform(ClassLoader loader,String who,Class<?> cls,ProtectionDomain domain,byte[] bytes){
        if(who==null||!HOOKS.containsKey(who))return null;
        try {
            var cf=ClassFile.of();
            String key=HOOKS.get(who);
            var out=cf.transformClass(cf.parse(bytes),ClassTransform.transformingMethodBodies(
                m->m.methodName().equalsString(key) && (!key.equals("setupAnim")||m.methodType().stringValue().contains("AvatarRenderState")),
                new CodeTransform(){
                    public void atStart(CodeBuilder b) {
                        if(key.equals("handleOverlay")){
                            b.aload(1).invokestatic(type("genesis.Rite"),"accept",MethodTypeDesc.of(CD_boolean,type(S+"network/chat/Component")));
                            b.ifThen(x->x.return_());
                        }
                        if(key.equals("submitHandsWithItems") || key.equals("addCloudsPass")){
                            b.invokestatic(type("genesis.Rite"), key.equals("addCloudsPass")?"veil":"blind",MethodTypeDesc.of(CD_boolean));
                            b.ifThen(x->x.return_());
                        }
                        if(key.equals("submitHandsWithItems"))call(b.aload(2),"gesture",type("com/mojang/blaze3d/vertex/PoseStack"));
                    }
                    public void accept(CodeBuilder b,CodeElement e){
                        if(e instanceof ReturnInstruction){
                            switch(key){
                                case "<init>" -> call(b.aload(0),"register",type(who));
                                case "tickServer" -> call(b.aload(0),"tick",type(who));
                                case "tick" -> call(b.aload(0),"pulse",type(who));
                                case "alignWithEntity" -> call(b.aload(0),"dolly",type(who));
                                case "renderLevel" -> call(b.aload(0),"after",type(who));
                                case "setupAnim" -> call(b.aload(0).aload(1),"pose",type(who),type(C+"renderer/entity/state/AvatarRenderState"));
                            }
                        }
                        b.with(e);
                        if(key.equals("renderLevel") && e instanceof InvokeInstruction i && i.owner().asInternalName().equals(C+"renderer/LevelRenderer") && i.name().equalsString("render"))
                            call(b.aload(0).aload(10),"draw",type(who),type("org/joml/Matrix4f"));
                    }
                }));
            System.out.println("[GENESIS] attached "+who);
            return out;
        }catch(Throwable t){ t.printStackTrace();return null; }
    }
}
