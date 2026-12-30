package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

final class Journal extends Screen {
   static int[] state = new int[23];
   static Object world;
   int job;
   boolean guide;
   int mx;
   int my;
   static final int W = 404;
   static final int H = 236;
   static final int INK = -13622223;
   static final int FAINT = -10006464;
   static final int RED = -7520723;
   static final int GOLD = -10885;
   final List<Journal.Area> buttons = new ArrayList<>();

   Journal() {
      super(Component.literal("별빛의 서약"));
      this.job = Math.max(1, state[0]);
      this.guide = state[0] > 0;
   }

   static void reset() {
      ClientLevel var0 = Minecraft.getInstance().level;
      if (world != var0) {
         state = new int[23];
         world = var0;
         Readout.numbers.clear();
      }
   }

   static void accept(Panel var0) {
      Minecraft var1 = Minecraft.getInstance();
      reset();
      state = var0.v();
      if (var0.open() && var1.player != null && var1.level != null) {
         var1.gui.setScreen(new Journal());
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   float size() {
      return Math.min(1.35F, Math.min((this.width - 8.0F) / 404.0F, (this.height - 8.0F) / 236.0F));
   }

   double ux(double var1) {
      return (var1 - this.width * 0.5) / this.size() + 202.0;
   }

   double uy(double var1) {
      return (var1 - this.height * 0.5) / this.size() + 118.0;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
      if (event.button() == 0) {
         for (Journal.Area var6 : this.buttons) {
            if (var6.inside(this.ux(event.x()), this.uy(event.y()))) {
               var6.act.run();
               return true;
            }
         }
      }

      return false;
   }

   void rect(GuiGraphicsExtractor var1, int var2, int var3, int var4, int var5, int var6) {
      var1.fill(var2, var3, var2 + var4, var3 + var5, var6);
   }

   void txt(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5) {
      var1.text(this.font, var2, var3, var4, var5, false);
   }

   void mid(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5) {
      this.txt(var1, var2, var3 - this.font.width(var2) / 2, var4, var5);
   }

   void fit(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, int var6) {
      float var7 = Math.min(1.0F, (float)var5 / Math.max(1, this.font.width(var2)));
      Matrix3x2fStack var8 = var1.pose();
      var8.pushMatrix();
      var8.translate(var3, var4);
      var8.scale(var7, var7);
      this.txt(var1, var2, 0, 0, var6);
      var8.popMatrix();
   }

   void icon(GuiGraphicsExtractor var1, int var2, int var3, int var4, int var5, int var6) {
      Matrix3x2fStack var7 = var1.pose();
      var7.pushMatrix();
      var7.translate(var4, var5);
      var7.scale(var6 / 16.0F, var6 / 16.0F);
      var1.item(new ItemStack(Armory.weapon(var2, var3)), 0, 0);
      var7.popMatrix();
   }

   void button(GuiGraphicsExtractor var1, int var2, int var3, int var4, String var5, boolean var6, Runnable var7) {
      Journal.Area var8 = new Journal.Area(var2, var3, var4, 19, var7);
      if (var6) {
         this.buttons.add(var8);
      }

      this.rect(var1, var2, var3, var4, 19, var6 ? -12440799 : -5005706);
      this.rect(var1, var2 + 1, var3 + 1, var4 - 2, 17, !var6 ? -3294832 : (var8.inside(this.mx, this.my) ? -15243681 : -15319997));
      this.mid(var1, var5, var2 + var4 / 2, var3 + 6, var6 ? -6741 : -10269128);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float partial) {
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
      this.buttons.clear();
      this.mx = (int)this.ux(var2);
      this.my = (int)this.uy(var3);
      var1.fillGradient(0, 0, this.width, this.height, -1375467496, -1006105833);
      Matrix3x2fStack var5 = var1.pose();
      var5.pushMatrix();
      var5.translate((this.width - this.size() * 404.0F) / 2.0F, (this.height - this.size() * 236.0F) / 2.0F);
      var5.scale(this.size(), this.size());
      this.rect(var1, 0, 3, 404, 233, -15462626);
      this.rect(var1, 1, 0, 402, 233, -10995661);
      this.rect(var1, 3, 2, 398, 229, -2643626);
      this.rect(var1, 4, 3, 396, 227, -13294790);

      for (int var6 = 0; var6 < 2; var6++) {
         int var7 = var6 == 0 ? 8 : 204;
         var1.fillGradient(var7, 7, var7 + 192, 226, -4151, -1651817);
         this.rect(var1, var7 + 4, 11, 184, 1, -3892388);
         this.rect(var1, var7 + 4, 221, 184, 1, -4353968);
      }

      for (int var8 = 0; var8 < 12; var8++) {
         int var10 = (12 - var8) * 8 << 24 | 6042900;
         this.rect(var1, 199 - var8, 7, 1, 219, var10);
         this.rect(var1, 204 + var8, 7, 1, 219, var10);
      }

      Journal.Area var9 = new Journal.Area(376, 12, 18, 16, this::onClose);
      this.buttons.add(var9);
      this.mid(var1, "X", 385, 16, var9.inside(this.mx, this.my) ? -7520723 : -10006464);
      if (this.guide && state[0] > 0) {
         this.job = state[0];
         this.drawGuide(var1);
      } else {
         this.drawList(var1);
      }

      this.description(var1);
      var5.popMatrix();
   }

   int rank() {
      return Math.max(1, state[12 + this.job]);
   }

   void drawList(GuiGraphicsExtractor var1) {
      this.mid(var1, "직업 선택", 103, 20, -7520723);
      this.mid(var1, "무기를 눌러 설명을 살펴보세요", 103, 35, -10006464);

      for (int var2 = 1; var2 <= 10; var2++) {
         int var3 = var2;
         int var4 = 16 + (var2 - 1) % 2 * 87;
         int var5 = 51 + (var2 - 1) / 2 * 28;
         Journal.Area var6 = new Journal.Area(var4, var5, 84, 25, () -> this.job = var3);
         this.buttons.add(var6);
         boolean var7 = this.job == var2;
         this.rect(var1, var4, var5, 84, 25, var7 ? -15254714 : (var6.inside(this.mx, this.my) ? -2707084 : 609433638));
         if (var7) {
            this.rect(var1, var4, var5, 2, 25, 0xFF000000 | Combat.COLOR[var3]);
         }

         this.icon(var1, var2, Math.max(1, state[12 + var2]), var4 + 3, var5 + 2, 21);
         this.fit(var1, Paths.job(var2, 1), var4 + 27, var5 + 9, 54, var7 ? -10885 : -13622223);
      }

      if (state[0] > 0) {
         this.button(var1, 18, 196, 169, "내 전직 가이드로 돌아가기", true, () -> this.guide = true);
      } else {
         this.mid(var1, "선택하면 첫 무기를 받습니다", 103, 201, -7520723);
      }
   }

   void drawGuide(GuiGraphicsExtractor var1) {
      int var2 = this.rank();
      this.mid(var1, "전직 가이드  /  Lv." + state[1], 103, 20, -7520723);

      for (int var3 = 1; var3 <= 3; var3++) {
         int var4 = 37 + (var3 - 1) * 40;
         boolean var5 = var2 == var3;
         int var6 = var5 ? -10885 : -13622223;
         this.rect(var1, 17, var4, 171, 37, var5 ? -15189177 : 576010279);
         this.icon(var1, this.job, var3, 19, var4 + 2, 32);
         this.fit(var1, var3 + "차  " + Paths.job(this.job, var3), 54, var4 + 5, 91, var6);
         this.fit(var1, this.job==2? Paths.item(2,var3) + "  " + Grimoire.rank(var3) + " 주문력": Paths.item(this.job, var3) + "  +" + Paths.BONUS[var3] + " 피해", 54, var4 + 21, 131, var5 ? -918785 : -10006464);
         this.txt(var1, var2 > var3 ? "완료" : (var5 ? "현재" : "Lv." + Paths.LEVEL[var3]), 151, var4 + 5, var5 ? -7733282 : -7520723);
      }

      boolean var7 = Paths.eligible(var2, state[1]);
      String var8 = var2 == 3
         ? "최종 전직 완료"
         : (
            var7
               ? var2 + 1 + "차 전직  ·  " + Paths.job(this.job, var2 + 1)
               : "Lv." + Paths.LEVEL[var2 + 1] + "에 전직  ·  " + (Paths.LEVEL[var2 + 1] - state[1]) + "레벨 남음"
         );
      this.button(var1, 17, 163, 171, var8, var7, () -> AetherfallClient.ask(11));
      this.button(var1, 17, 190, 83, "직업 변경", true, () -> this.guide = false);
      this.button(var1, 104, 190, 84, "무기 재지급", true, () -> AetherfallClient.ask(12));
   }

   void description(GuiGraphicsExtractor var1) {
      int var2 = this.rank();
      this.icon(var1, this.job, var2, 216, 15, 35);
      this.fit(var1, Paths.job(this.job, var2) + "   /   " + var2 + "차", 254, 20, 120, -7520723);
      this.fit(var1, Paths.ROLE[this.job] + "   ·   " + Paths.STAT[this.job], 254, 36, 134, -10006464);
      this.rect(var1, 216, 54, 168, 1, -5011632);
      int var3 = 61;

      for (FormattedCharSequence var4 : this.font.split(Component.literal(Paths.INFO[this.job][0]), 167)) {
         var1.text(this.font, var4, 217, var3, -13622223, false);
         var3 += 11;
      }

      if(this.job==2){
         String[] line={Paths.INFO[2][1],Grimoire.shown.collapse(),Paths.INFO[2][2],Paths.INFO[2][3],Grimoire.shown.rewind(),Grimoire.shown.weakness()};
         for(int j=0,y=106;j<line.length;j++) if(!line[j].isEmpty()){
            boolean name=j==0||j==2||j==3;
            this.fit(var1,line[j],217,y,166,name?INK:FAINT);
            y+=j==0||j==3?10:12;
         }
         this.fit(var1,"7  창세 이전    /    50점",217,174,165,-7520723);
         this.fit(var1,"끝난 뒤 "+Math.round(Grimoire.shown.d("surge.seconds"))+"초  "+Grimoire.shown.surge(),217,184,166,-10006464);
      } else for (int var8 = 1; var8 <= 3; var8++) {
         var3 = 100 + (var8 - 1) * 30;
         String var9 = var8 == 1 ? "우클릭" : (var8 == 2 ? "Shift + 우" : AetherfallClient.FINISH.getTranslatedKeyMessage().getString());
         String var6 = Component.translatable("skill.aetherfall." + Armory.NAMES[this.job] + "." + var8).getString();
         this.fit(var1, var9 + "    " + var6, 217, var3, 124, -7520723);
         this.txt(var1, Combat.COST[var8] + " MP", 351, var3, -10006464);
         this.fit(var1, Paths.INFO[this.job][var8], 217, var3 + 12, 165, -13622223);
      }

      if (!this.guide) {
         this.button(var1, 217, 195, 166, this.job == state[0] ? "가이드 보기" : Paths.job(this.job, 1) + " 선택", true, () -> {
            if (this.job == state[0]) {
               this.guide = true;
            } else {
               AetherfallClient.ask(this.job);
            }
         });
      } else {
         this.fit(var1, this.job==2?"개별 쿨타임  ·  최대 4단": "평타 " + (Combat.BASE[this.job] + Paths.BONUS[var2]) + " 피해    /    " + Combat.SPEED[this.job] / 20.0F + "초", 217, 194, 166, -13622223);
         this.fit(
            var1,
            state[11] != 0 ? "가방 한 칸을 비워 주세요" : (state[1] >= 13 ? "최고 레벨 도달" : "다음 레벨까지 " + (state[3] - state[2]) + "마리  ·  스탯 " + state[4] + "점"),
            217,
            207,
            166,
            -7520723
         );
      }
   }

   record Area(int x, int y, int w, int h, Runnable act) {
      boolean inside(double var1, double var3) {
         return var1 >= this.x && var1 < this.x + this.w && var3 >= this.y && var3 < this.y + this.h;
      }
   }
}
