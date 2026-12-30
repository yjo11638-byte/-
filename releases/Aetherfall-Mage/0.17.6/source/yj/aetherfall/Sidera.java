package yj.aetherfall;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
public final class Sidera {
 static final Identifier MODEL=Identifier.fromNamespaceAndPath("lancer","sidera");
 public static boolean is(ItemStack s){return MODEL.equals(s.get(DataComponents.ITEM_MODEL))&&Aetherfall.id(s)==2;}
 public static boolean available(ServerPlayer p){int j=Combat.score(p,"job");return j==0||j==2;}
 public static int join(ServerPlayer p){
  if(p==null||p.isSpectator()||!p.isAlive())return 0;
  var inv=p.getInventory();boolean found=false;
  for(int i=0;i<inv.getContainerSize();i++)if(is(inv.getItem(i))){found=true;break;}
  if(!found){
   var s=new ItemStack(Armory.weapon(2,1));
   s.set(DataComponents.ITEM_MODEL,MODEL);
   s.set(DataComponents.CUSTOM_NAME,Component.literal("시데라 · 성환의 지팡이").withStyle(x->x.withColor(0xBEA4FF).withItalic(false)));
   if(!inv.add(s)){p.sendSystemMessage(Component.literal("지팡이를 받을 빈칸이 필요합니다."));return 0;}
  }
  
  p.sendSystemMessage(Component.literal("시데라  ·  허공 우클릭 또는 V 전투 모드  /  좌클릭 차원절개  /  B 주문 목록").withStyle(x->x.withColor(0xBCB2FF)));
  return 1;
 }
}