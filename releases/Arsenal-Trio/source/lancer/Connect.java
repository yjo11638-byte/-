package trio;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.*;
public final class Connect implements IMixinConfigPlugin {
 public void onLoad(String p){}
 public String getRefMapperConfig(){return null;}
 public boolean shouldApplyMixin(String t,String m){return true;}
 public void acceptTargets(Set<String>a,Set<String>b){}
 public List<String> getMixins(){return null;}
 public void postApply(String t,ClassNode n,String m,IMixinInfo i){}
 public void preApply(String t,ClassNode n,String m,IMixinInfo i){
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);
  byte[] b=new lancer.Weave().transform(null,n.name,null,null,w.toByteArray());
  b=new swordmaster.Weave().transform(null,n.name,null,null,Objects.requireNonNull(b));
  ClassNode out=new ClassNode();
  new ClassReader(Objects.requireNonNull(b)).accept(out,ClassReader.EXPAND_FRAMES);
  for(int k=0;k<n.methods.size();k++){
   MethodNode orig=n.methods.get(k);
   MethodNode replacement=out.methods.get(k);
   if(!orig.name.equals(replacement.name)||!orig.desc.equals(replacement.desc)) throw new IllegalStateException(t);
   for(AbstractInsnNode ins:replacement.instructions) if(ins instanceof MethodInsnNode call && (call.owner.startsWith("lancer/")||call.owner.startsWith("swordmaster/"))){
    orig.instructions=replacement.instructions;
    orig.tryCatchBlocks=replacement.tryCatchBlocks;
    orig.localVariables=replacement.localVariables;
    orig.visibleLocalVariableAnnotations=replacement.visibleLocalVariableAnnotations;
    orig.invisibleLocalVariableAnnotations=replacement.invisibleLocalVariableAnnotations;
    orig.maxStack=replacement.maxStack;orig.maxLocals=replacement.maxLocals;break;
   }
  }
 }
}