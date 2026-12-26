package yj.aetherfall;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

final class Scene {
   final Scene.Sink out;
   final Vec3 camera;
   static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
   static final Vec3 X = new Vec3(1.0, 0.0, 0.0);
   static final Vec3 Z = new Vec3(0.0, 0.0, 1.0);
   static final int W = 16775150;
   Vec3 forward;
   Vec3 right;
   int color;
   int vertices = 0;
   double gain;

   Scene(Vec3 var1, Scene.Sink var2) {
      this.camera = var1;
      this.out = var2;
   }

   static int life(Cue var0) {
      if (var0.key() == 4) {
         return 10;
      } else if (var0.key() == 5) {
         return 7;
      } else if (var0.key() == 6) {
         return 4;
      } else if (var0.key() == 0) {
         return Combat.SPEED[var0.job()] + 3;
      } else {
         return switch (var0.job() * 10 + var0.key()) {
            case 22 -> 50;
            case 32 -> 45;
            case 33, 83, 102 -> 32;
            case 62, 92 -> 43;
            case 63 -> 60;
            default -> 26;
         };
      }
   }

   void q(Vec3 var1, Vec3 var2, Vec3 var3, Vec3 var4, int var5, double var6, double var8, double var10, double var12) {
      if (this.vertices < 85000) {
         this.vertices += 4;
         this.out.put(var1, var5, var6 * this.gain);
         this.out.put(var2, var5, var8 * this.gain);
         this.out.put(var3, var5, var10 * this.gain);
         this.out.put(var4, var5, var12 * this.gain);
      }
   }

   Vec3 cross(Vec3 var1, Vec3 var2) {
      Vec3 var3 = var1.cross(var2);
      return var3.lengthSqr() < 1.0E-9 ? X : var3.normalize();
   }

   void bar(Vec3 var1, Vec3 var2, double var3, int var5, double var6) {
      if (!(var3 < 1.0E-4) && !(var6 < 0.002) && !(var1.distanceToSqr(var2) < 1.0E-7)) {
         Vec3 var8 = this.cross(var2.subtract(var1), this.camera.subtract(var1)).scale(var3);
         Vec3 var9 = var8.scale(3.4);
         this.q(var1.add(var9), var2.add(var9), var2, var1, var5, 0.0, 0.0, 0.28 * var6, 0.28 * var6);
         this.q(var1, var2, var2.subtract(var9), var1.subtract(var9), var5, 0.28 * var6, 0.28 * var6, 0.0, 0.0);
         this.q(var1.add(var8), var2.add(var8), var2.subtract(var8), var1.subtract(var8), var5, var6, var6, var6, var6);
      }
   }

   void taper(Vec3 var1, Vec3 var2, double var3, int var5, double var6) {
      Vec3 var8 = this.cross(var2.subtract(var1), this.camera.subtract(var1)).scale(var3);
      this.q(var1.add(var8), var2, var2, var1.subtract(var8), var5, var6, 0.0, 0.0, var6);
   }

   Vec3 circle(Vec3 var1, double var2, double var4) {
      return var1.add(var2 * Math.cos(var4), 0.0, var2 * Math.sin(var4));
   }

   void glow(Vec3 var1, double var2, int var4, double var5) {
      Vec3 var7 = this.camera.subtract(var1).normalize();
      Vec3 var8 = this.cross(var7, UP);
      Vec3 var9 = this.cross(var7, var8);

      for (int var10 = 0; var10 < 12; var10++) {
         double var11 = var10 * Math.PI / 6.0;
         Vec3 var13 = var8.scale(var2 * Math.cos(var11)).add(var9.scale(var2 * Math.sin(var11)));
         Vec3 var14 = var8.scale(var2 * Math.cos(var11 + (Math.PI / 6))).add(var9.scale(var2 * Math.sin(var11 + (Math.PI / 6))));
         this.q(var1, var1.add(var13), var1.add(var14), var1, var4, var5, 0.0, 0.0, var5);
      }
   }

   void spark(Vec3 var1, double var2, int var4, double var5) {
      this.glow(var1, var2 * 0.58, var4, 0.52 * var5);
      this.glow(var1, var2 * 0.23, 16775150, var5);

      for (int var7 = 0; var7 < 4; var7++) {
         double var8 = var7 * Math.PI * 0.5 + 0.18;
         Vec3 var10 = this.cross(this.camera.subtract(var1), UP);
         this.taper(var1, var1.add(var10.scale(var2 * Math.cos(var8))).add(0.0, var2 * 0.65 * Math.sin(var8), 0.0), var2 * 0.044, 16775150, var5);
      }
   }

   void ring(Vec3 var1, double var2, double var4, int var6, double var7, int var9) {
      for (int var10 = 0; var10 < var9; var10++) {
         double var11 = (Math.PI * 2) * var10 / var9;
         double var13 = var11 + (Math.PI * 2) / var9;
         Vec3 var15 = this.circle(var1, var2, var11);
         Vec3 var16 = this.circle(var1, var2, var13);
         this.q(var15, var16, this.circle(var1, var2 - var4, var13), this.circle(var1, var2 - var4, var11), var6, var7, var7, 0.0, 0.0);
         this.q(
            var15, var16, this.circle(var1, var2 + var4 * 0.23, var13), this.circle(var1, var2 + var4 * 0.23, var11), var6, var7 * 0.86, var7 * 0.86, 0.0, 0.0
         );
      }
   }

   void glyph(Vec3 var1, double var2, double var4, int var6) {
      this.ring(var1, var2, 0.12, this.color, 0.95, 52);
      this.ring(var1, var2 * 0.85, 0.042, 16775150, 0.72, 48);

      for (int var7 = 0; var7 < var6; var7++) {
         double var8 = var4 + var7 * 2 * Math.PI / var6;
         Vec3 var10 = this.circle(var1, var2 * 0.85, var8);
         this.bar(var10, this.circle(var1, 0.85 * var2, var8 + (Math.PI * 4) / var6), 0.013, this.color, 0.67);
         this.bar(this.circle(var1, var2 * 1.08, var8), this.circle(var1, var2 * 0.94, var8 - 0.08), 0.019, 16775150, 0.9);
         this.bar(this.circle(var1, var2 * 1.08, var8), this.circle(var1, var2 * 0.94, var8 + 0.08), 0.019, 16775150, 0.9);
         this.glow(var10, 0.23, this.color, 0.6);
      }
   }

   void shock(Vec3 var1, double var2, double var4) {
      if (!(var2 < 0.0) && !(var2 > 1.0)) {
         double var6 = 1.0 - Math.pow(1.0 - var2, 2.0);
         this.ring(var1, var4 * var6, 0.14 + 0.68 * var2, this.color, 1.0 - var2, 52);
         this.ring(var1, var4 * var6 * 0.88, 0.14, 16775150, 0.75 * (1.0 - var2), 44);

         for (int var8 = 0; var8 < 16; var8++) {
            double var9 = var8 * 2.39996;
            Vec3 var11 = this.circle(var1, var4 * var6, var9);
            this.taper(var11, this.circle(var1, var4 * var6 * 0.6, var9), 0.095, this.color, 0.77 * (1.0 - var2));
         }
      }
   }

   void rays(Vec3 var1, double var2, double var4, int var6) {
      if (!(var2 < 0.0) && !(var2 > 9.0)) {
         Random var7 = new Random(37L * var6 + 93L);
         double var8 = var2 / 9.0;
         this.spark(var1, var4 * (1.0 - var8) * Math.exp(-var8 * 4.0), this.color, 1.25);

         for (int var10 = 0; var10 < 19; var10++) {
            Vec3 var11 = new Vec3(var7.nextDouble() - 0.5, var7.nextDouble() - 0.3, var7.nextDouble() - 0.5)
               .normalize()
               .scale(var4 * (0.4 + var7.nextDouble()));
            Vec3 var12 = var1.add(var11.scale(1.0 - Math.pow(1.0 - var8, 3.0))).add(0.0, -var8 * var8 * 0.62, 0.0);
            this.taper(var12, var12.subtract(var11.scale(0.42 * (1.0 - var8))), 0.038 * (1.0 - var8), var10 % 3 == 0 ? 16775150 : this.color, 1.0 - var8);
         }
      }
   }

   void lightning(Vec3 var1, Vec3 var2, double var3) {
      if (!(var3 >= 1.0)) {
         Random var5 = new Random((long)(var1.x * 53.0 + var2.z * 27.0) + (int)(var3 * 4.0));
         Vec3 var6 = var1;

         for (int var7 = 1; var7 <= 19; var7++) {
            Vec3 var8 = var1.lerp(var2, var7 / 19.0);
            if (var7 < 19) {
               var8 = var8.add((var5.nextDouble() - 0.5) * 0.78, (var5.nextDouble() - 0.5) * 0.55, (var5.nextDouble() - 0.5) * 0.78);
            }

            this.bar(var6, var8, 0.082 * (1.0 - var3), this.color, 0.8);
            this.bar(var6, var8, 0.029 * (1.0 - var3), 16775150, 1.0);
            if (var7 % 4 == 1) {
               Vec3 var9 = var8.add(var5.nextDouble() * 2.0 - 1.0, -0.54, var5.nextDouble() - 0.5);
               this.bar(var8, var9, 0.021, this.color, 0.92 * (1.0 - var3));
               this.taper(var9, var9.add(0.0, -0.73, 0.42), 0.034, this.color, 0.8);
            }

            var6 = var8;
         }
      }
   }

   Vec3 arcPoint(Vec3 var1, double var2, double var4, double var6) {
      return var1.add(this.forward.scale(var2 * Math.cos(var4)))
         .add(this.right.scale(var2 * Math.sin(var4)))
         .add(0.0, var6 * Math.sin(var4), 0.0);
   }

   void slash(Vec3 var1, double var2, double var4, double var6, double var8, double var10, double var12) {
      if (!(var12 <= 0.005)) {
         for (int var14 = 0; var14 < 36; var14++) {
            double var15 = var14 / 36.0;
            double var17 = (var14 + 1) / 36.0;
            double var19 = var4 - var6 * var15;
            double var21 = var4 - var6 * var17;
            double var23 = Math.sin(Math.PI * Math.pow(var15, 0.69));
            double var25 = Math.sin(Math.PI * Math.pow(var17, 0.69));
            Vec3 var27 = this.arcPoint(var1, var2, var19, var8);
            Vec3 var28 = this.arcPoint(var1, var2, var21, var8);
            this.q(
               var27,
               var28,
               this.arcPoint(var1, var2 - var10 * var25, var21, var8),
               this.arcPoint(var1, var2 - var10 * var23, var19, var8),
               this.color,
               var12 * var23,
               var12 * var25,
               0.0,
               0.0
            );
            this.q(
               var27,
               var28,
               this.arcPoint(var1, var2 + 0.17 * var25, var21, var8),
               this.arcPoint(var1, var2 + 0.17 * var23, var19, var8),
               this.color,
               var12 * var23 * 0.74,
               var12 * var25 * 0.74,
               0.0,
               0.0
            );
            this.q(
               var27,
               var28,
               this.arcPoint(var1, var2 - 0.085 * var25, var21, var8),
               this.arcPoint(var1, var2 - 0.085 * var23, var19, var8),
               16775150,
               var12 * var23,
               var12 * var25,
               0.12,
               0.12
            );
            if (var14 < 29) {
               this.bar(
                  this.arcPoint(var1, var2 + 0.16, var19, var8 + 0.07), this.arcPoint(var1, var2 + 0.16, var21, var8 + 0.07), 0.011, this.color, var23 * var12
               );
            }
         }
      }
   }

   void bladePath(Cue var1, Vec3 var2, double var3) {
      double var5 = Moves.length(var1.job(), var1.key());
      double var7 = Moves.contact(var1.job(), var1.key()) * var5;
      if (!(var3 < var7 * 0.43) && !(var3 > var5)) {
         Vec3 var9 = null;
         Vec3 var10 = null;

         for (int var11 = 0; var11 <= 12; var11++) {
            double var12 = var11 / 12.0;
            double var14 = var3 - (1.0 - var12) * Math.min(4.0, var5 * 0.31);
            if (!(var14 < 0.0)) {
               Moves.Pose var16 = new Moves.Pose(var1.job(), var1.key(), var1.combo(), var14);
               float var17 = (float)var16.armX;
               float var18 = (float)(var16.armY - 0.37 * var16.turn);
               float var19 = (float)var16.armZ;
               Vec3 var20 = new Vec3(-0.31, 0.0, 0.0).yRot((float)(-var16.turn));
               Vec3 var21 = var20.add(new Vec3(0.0, 0.63, 0.0).xRot(-var17).yRot(var18).zRot(-var19));
               Vec3 var22 = var21.add(new Vec3(0.0, 0.0, -1.07).xRot(-var17).yRot(var18).zRot(-var19));
               Vec3 var23 = var2.add(this.right.scale(-var22.x))
                  .add(this.forward.scale(-var22.z))
                  .add(0.0, -var22.y, 0.0);
               Vec3 var24 = var2.add(this.right.scale(-var21.x))
                  .add(this.forward.scale(-var21.z))
                  .add(0.0, -var21.y, 0.0);
               if (var9 != null) {
                  double var25 = var12 * var16.weight * 0.72;
                  this.q(var9, var23, var24.lerp(var23, 0.25), var10.lerp(var9, 0.25), this.color, var25, var25, 0.0, 0.0);
                  this.bar(var9, var23, 0.018, 16775150, var25);
               }

               var9 = var23;
               var10 = var24;
            }
         }
      }
   }

   void frame(Cue var1, double var2, Vec3 var4, boolean var5) {
      int var6 = var1.job();
      int var7 = var1.key();
      if (!(var2 < 0.0) && !(var2 >= life(var1)) && this.vertices <= 84000) {
         this.color = Combat.COLOR[var6];
         this.gain = Math.min(1.0, (life(var1) - var2) / 3.0);
         this.forward = var1.dir().multiply(1.0, 0.0, 1.0).normalize();
         if (this.forward.lengthSqr() < 0.1) {
            this.forward = Z;
         }

         this.right = new Vec3(-this.forward.z, 0.0, this.forward.x);
         Vec3 var8 = var1.from();
         Vec3 var9 = var1.to();
         Vec3 var10 = var4.add(0.0, 1.0, 0.0);
         if (var7 == 4) {
            this.rays(var9, var2, 1.05 + var1.combo() * 0.42, var1.owner() + var6);
         } else if (var7 == 5) {
            this.lightning(var8, var9, var2 / 7.0);
         } else if (var7 == 6) {
            double var22 = var6 == 2 && var1.combo() == 1 ? 0.155 : 0.044;
            Vec3 var24 = var8.lerp(var9, Math.min(1.0, var2 + 0.25));
            this.bar(var8, var24, var22 * (1.0 - var2 / 4.0), this.color, 0.75);
            this.bar(var8, var24, var22 * 0.38, 16775150, 0.86);
            if (var2 < 1.25) {
               this.glow(var24, var22 * 5.0, this.color, 0.76);
            }
         } else {
            if (!var5 && (var6 == 1 || var6 == 4 || var6 == 5 || var6 == 6 || var6 == 7 || var6 == 8)) {
               this.bladePath(var1, var4.add(0.0, 1.38, 0.0), var2);
            }

            if (var7 == 0) {
               double var21 = var2 / Combat.SPEED[var6];
               double var23 = Moves.sat((var21 - 0.21) / 0.54);
               double var62 = Math.sin(var23 * Math.PI);
               if (var6 == 1 || var6 == 6 || var6 == 7) {
                  int var82 = var1.combo() == 1 ? -1 : 1;
                  double var88 = var6 == 7 ? -1.07 : (var6 == 6 ? 0.19 : (var1.combo() == 2 ? -1.18 : 0.6 * var82));
                  this.slash(
                     var10, var6 == 6 ? 2.92 : 2.46, var82 * (-1.2 + 3.76 * var23), var82 * (var6 == 6 ? 3.14 : 2.28), var88, var6 == 7 ? 1.1 : 0.75, var62
                  );
               } else if (var6 == 4 || var6 == 8) {
                  Vec3 var81 = var10.add(this.right.scale(0.36));
                  Vec3 var87 = var10.add(var1.dir().scale((var6 == 4 ? 3.0 : 4.8) * var23 + 0.35));
                  if (var62 > 0.01) {
                     this.taper(var87, var81, 0.17 * var62, this.color, var62);
                     this.bar(var81, var87, 0.025 * var62, 16775150, var62);
                     this.spark(var87, 0.37 * var62, this.color, var62);
                  }
               } else if (var6 == 5) {
                  Vec3 var79 = var8.add(this.forward.scale(2.25));
                  this.shock(var79.add(0.0, 0.13, 0.0), (var2 - 7.0) / 8.0, 2.2);
                  if (var62 > 0.01) {
                     this.taper(var79.add(0.0, 0.35, 0.0), var79.add(0.0, 3.3, 0.0), 0.32 * var62, this.color, var62);
                  }
               } else if (var2 < 4.0) {
                  Vec3 var80 = var10.add(this.forward.scale(1.2)).add(0.0, 0.56, 0.0);
                  if (var6 == 3) {
                     this.bar(var80.add(0.0, -0.43, 0.0), var80.add(0.0, 0.43, 0.0), 0.017, this.color, 0.48);
                  } else {
                     this.glow(var80, 0.46 * (1.0 - var2 / 4.0), this.color, 0.4);
                  }
               }
            } else {
               double var11 = Math.sin(Math.PI * var2 / life(var1));
               Vec3 var13 = var9.add(0.0, 0.13, 0.0);
               switch (var6) {
                  case 1:
                     if (var7 == 1) {
                        if (var2 < 10.0) {
                           this.slash(var10, 2.1, var2 * 0.49 - 1.15, 2.8, 0.53, 0.82, 1.0 - var2 / 10.0);
                           this.bar(var8.add(0.0, 0.8, 0.0), var10, 0.11, this.color, 1.0 - var2 / 10.0);
                        }
                     } else if (var7 == 2) {
                        for (int var44 = 0; var44 < 3; var44++) {
                           this.slash(var10, 2.5 + var44 * 0.52, var2 * 0.62 + var44 * 2.094, 2.84, 0.26 + var44 * 0.18, 0.72, var11);
                        }
                     } else {
                        for (int var45 = 0; var45 < 6; var45++) {
                           double var61 = var2 - var45 * 4;
                           if (!(var61 < 0.0) && !(var61 > 6.0)) {
                              Vec3 var78 = this.circle(var13, var45 * 2.4, 1.5);
                              this.bar(
                                 var78.add(0.0, 5.0, 0.0),
                                 var78.add(0.0, 5.0 * Moves.sat(1.0 - var61 / 4.0), 0.0),
                                 0.084,
                                 this.color,
                                 1.0 - var61 / 6.0
                              );
                              this.shock(var78, (var61 - 3.0) / 3.0, 1.38);
                           }
                        }
                     }
                     break;
                  case 2:
                     if (var7 == 1 && var2 < 6.0) {
                        this.glow(var10.add(var1.dir().scale(1.18)), 0.67 * (1.0 - var2 / 6.0), 16749850, 0.67);
                     }

                     if (var7 == 2) {
                        Vec3 var42 = var8.add(this.forward.scale(3.5));

                        for (int var59 = -13; var59 <= 13; var59++) {
                           Vec3 var66 = var42.add(this.right.scale(var59 * 0.3));
                           double var77 = 1.2 + 0.58 * Math.sin(var59 * 3.8 + var2 * 0.41) + 0.38 * Math.sin(var59 + var2 * 0.85);
                           this.taper(
                              var66,
                              var66.add(this.right.scale(0.25 * Math.sin(var2 * 0.41 + var59))).add(0.0, var77, 0.0),
                              0.22,
                              this.color,
                              0.85
                           );
                           this.taper(var66, var66.add(0.0, var77 * 0.61, 0.0), 0.14, 16767059, 0.73);
                        }
                     }

                     if (var7 == 3) {
                        if (var2 < 16.0) {
                           Vec3 var43 = var13.add(0.0, 10.0 * (1.0 - var2 / 16.0), 0.0);
                           this.glow(var43, 2.4, 16736544, 0.88);

                           for (int var60 = 0; var60 < 9; var60++) {
                              double var67 = var60 * 2.4 + var2 * 0.31;
                              this.taper(this.circle(var43, 1.0, var67), this.circle(var43, 0.5, var67 - 1.0).add(0.0, 3.2, 0.0), 0.42, 16730899, 0.56);
                           }

                           this.ring(var13, 4.9 - var2 * 0.12, 0.24, 16739876, 0.79, 48);
                        } else {
                           this.shock(var13, (var2 - 16.0) / 9.0, 6.0);
                           this.rays(var13, var2 - 16.0, 3.8, var6);
                        }
                     }
                     break;
                  case 3:
                     if (var7 == 1 && var2 < 11.0) {
                        for (int var39 = -2; var39 <= 2; var39++) {
                           Vec3 var56 = var8.add(0.0, 1.55, 0.0);
                           Vec3 var65 = var1.dir().add(this.right.scale(0.16 * var39)).normalize();
                           double var74 = Math.min(26.0, var2 * 2.6);
                           this.taper(
                              var56.add(var65.scale(var74)), var56.add(var65.scale(Math.max(0.0, var74 - 4.4))), 0.056, this.color, 0.96
                           );
                        }
                     }

                     if (var7 == 2) {
                        for (int var40 = 0; var40 < 6; var40++) {
                           double var57 = var40 * Math.PI / 3.0;
                           Vec3 var75 = this.circle(var13, 2.4, var57);

                           for (int var86 = 1; var86 <= 12; var86++) {
                              Vec3 var90 = this.circle(var13, 2.4 - 0.16 * var86, var57 + var86 * 0.16)
                                 .add(0.0, Math.sin(var86 * 0.46 + var2 * 0.27) * 0.22 + 0.2, 0.0);
                              this.bar(var75, var90, 0.026, this.color, 0.76);
                              var75 = var90;
                           }
                        }
                     }

                     if (var7 == 3) {
                        for (int var41 = 0; var41 < 22; var41++) {
                           double var58 = (var2 + var41 * 0.84) % 6.0;
                           Vec3 var76 = this.circle(var13, 1.0 + var41 % 5 * 0.8, var41 * 2.4).add(0.0, 9.0 - 1.5 * var58, 0.0);
                           this.taper(var76, var76.add(0.26, 2.5, 0.0), 0.054, var41 % 3 == 0 ? 16775150 : this.color, 0.95);
                        }
                     }
                     break;
                  case 4:
                     if (var7 == 1 && var2 < 9.0) {
                        for (int var36 = -1; var36 <= 1; var36++) {
                           this.bar(
                              var8.add(0.0, 1.0 + var36 * 0.24, 0.0),
                              var10.add(this.right.scale(0.32 * var36)),
                              0.08,
                              this.color,
                              1.0 - var2 / 9.0
                           );
                        }
                     }

                     if (var7 == 2) {
                        for (int var37 = 0; var37 < 4; var37++) {
                           this.slash(
                              var8.add(0.0, 0.31 + var37 * 0.24, 0.0), 1.4 + var37 * 0.53, var2 * 0.21 + var37 * 1.57, 1.8, 0.19, 0.33, var11 * 0.64
                           );
                        }
                     }

                     if (var7 == 3 && var2 < 21.0) {
                        for (int var38 = 0; var38 < 5; var38++) {
                           double var55 = var2 - 4 * var38;
                           if (!(var55 < 0.0) && !(var55 > 5.0)) {
                              Vec3 var73 = this.circle(var13, 2.4, var38 * 2.45).add(0.0, 2.0, 0.0);
                              Vec3 var85 = this.circle(var13, 2.4, var38 * 2.45 + Math.PI);
                              this.bar(var73, var85, 0.095, this.color, 1.0 - var55 / 5.0);
                              this.bar(var73, var85, 0.019, 16775150, 1.0 - var55 / 5.0);
                           }
                        }
                     }
                     break;
                  case 5:
                     if (var7 == 1 && var2 < 8.0) {
                        Vec3 var34 = var8.add(this.forward.scale(1.35 + var2 * 0.9)).add(0.0, 1.0, 0.0);
                        this.bar(var34.add(this.right), var34.subtract(this.right), 0.115, this.color, 0.9);
                        this.bar(var34.add(0.0, 1.0, 0.0), var34.add(0.0, -0.95, 0.0), 0.098, 16775150, 0.94);
                     }

                     if (var7 == 2) {
                        for (int var35 = 0; var35 < 8; var35++) {
                           double var54 = var35 * Math.PI / 4.0 + var2 * 0.056;
                           Vec3 var72 = this.circle(var4, 2.3, var54);
                           Vec3 var84 = this.circle(var4, 2.3, var54 + 0.72);
                           this.q(var72, var84, var84.add(0.0, 2.0, 0.0), var72.add(0.0, 2.0, 0.0), this.color, 0.32, 0.32, 0.04, 0.04);
                           this.bar(var72, var84, 0.027, this.color, 0.75);
                           this.bar(var72, var72.add(0.0, 2.0, 0.0), 0.023, this.color, 0.67);
                           this.bar(var72.add(0.0, 2.0, 0.0), var84.add(0.0, 2.0, 0.0), 0.021, 16775150, 0.74);
                        }
                     }

                     if (var7 == 3) {
                        this.glyph(var13, 4.1, var2 * 0.04, 8);
                        this.shock(var13, (var2 - 12.0) / 11.0, 5.2);
                        if (var2 >= 12.0) {
                           this.bar(var13, var13.add(0.0, 8.0, 0.0), 0.78 * (1.0 - fmin(var2 - 12.0, 13.0)), this.color, 0.34);
                        }
                     }
                     break;
                  case 6:
                     if (var7 == 1 && var2 < 8.0) {
                        for (int var31 = 0; var31 < 22; var31++) {
                           Vec3 var51 = var10.lerp(var13.add(0.0, 0.8, 0.0), var31 / 22.0);
                           Vec3 var63 = var10.lerp(var13.add(0.0, 0.8, 0.0), (var31 + 0.75) / 22.0);
                           this.bar(var51, var63, var31 % 2 == 0 ? 0.045 : 0.026, this.color, 0.87);
                        }
                     }

                     if (var7 == 2) {
                        for (int var32 = 0; var32 < 4; var32++) {
                           Vec3 var52 = null;

                           for (int var64 = 0; var64 <= 17; var64++) {
                              double var70 = (var64 + var2 * 1.4) % 18.0;
                              Vec3 var89 = this.circle(var10, 5.5 - 0.28 * var70, var70 * 0.14 + var32 * Math.PI / 2.0)
                                 .add(0.0, 0.51 * Math.sin(var70 * 0.45), 0.0);
                              if (var52 != null && var89.distanceToSqr(var52) < 2.0) {
                                 this.bar(var52, var89, 0.046, this.color, 0.84);
                              }

                              var52 = var89;
                           }
                        }
                     }

                     if (var7 == 3) {
                        for (int var33 = 0; var33 < 3; var33++) {
                           double var53 = var2 * 0.15 + var33 * 2.094;
                           Vec3 var71 = this.circle(var10, 2.1, var53).add(0.0, 1.0 + 0.3 * Math.sin(var33 + var2 * 0.24), 0.0);
                           this.glow(var71, 0.53, this.color, 0.89);
                           this.taper(var71, this.circle(var10, 2.1, var53 - 0.8).add(0.0, 0.79, 0.0), 0.18, this.color, 0.87);
                        }
                     }
                     break;
                  case 7:
                     if (var7 == 2) {
                        for (int var29 = 0; var29 < 9; var29++) {
                           Vec3 var49 = this.circle(var4, 0.73, var29 * 2.4 + var2 * 0.09);
                           this.taper(var49, var49.add(0.0, 1.45 + 0.46 * Math.sin(var29 + var2 * 0.53), 0.0), 0.14, this.color, 0.65 * var11);
                        }
                     } else {
                        Vec3 var30 = var7 == 1 ? var8 : var4;
                        double var50 = var7 == 1 ? var2 : var2 - 9.0;
                        if (var50 >= 0.0 && var50 < 13.0) {
                           for (int var69 = 0; var69 < (var7 == 1 ? 1 : 9); var69++) {
                              Vec3 var83 = var30.add(0.0, 0.11, 0.0);

                              for (int var19 = 1; var19 <= Math.min(11, (int)(var50 * 1.65) + 1); var19++) {
                                 Vec3 var20 = var7 == 1
                                    ? var30.add(this.forward.scale(var19 * 0.88)).add(this.right.scale(0.37 * Math.sin(var19 * 7.7)))
                                    : this.circle(var30, var19 * 0.61, var69 * 0.698 + 0.067 * Math.sin(var19 * 2.25));
                                 var20 = var20.add(0.0, 0.1, 0.0);
                                 this.bar(var83, var20, 0.093, this.color, 1.0 - var50 / 14.0);
                                 this.bar(var83, var20, 0.024, 16760905, 1.0 - var50 / 14.0);
                                 var83 = var20;
                              }
                           }
                        }

                        if (var7 == 3) {
                           this.shock(var30.add(0.0, 0.13, 0.0), var50 / 11.0, 6.4);
                        }
                     }
                     break;
                  case 8:
                     if (var7 == 3) {
                        this.ring(var13, 5.4, 0.09, this.color, var11, 48);

                        for (int var28 = 0; var28 < 5; var28++) {
                           this.taper(
                              this.circle(var13, 5.0, var28 * 1.257 + var2 * 0.11),
                              this.circle(var13, 4.5, var28 * 1.257 + var2 * 0.11).add(0.0, 2.0, 0.0),
                              0.098,
                              this.color,
                              var11
                           );
                        }
                     }
                     break;
                  case 9:
                     if (var7 == 1) {
                        this.shock(var4.add(0.0, 0.11, 0.0), var2 / 13.0, 7.1);
                     } else {
                        Vec3 var27 = var7 == 2 ? var8.add(0.0, 0.11, 0.0) : var10.add(0.0, 3.0, 0.0);
                        this.glyph(var27, 4.4, var2 * 0.037, 5);

                        for (int var48 = 0; var48 < 10; var48++) {
                           Vec3 var16 = this.circle(var27, 3.72, var48 * 0.628 + var2 * 0.037);
                           this.taper(var16, var16.add(0.0, var7 == 2 ? 2 : -4, 0.0), 0.15, this.color, var11 * 0.62);
                        }

                        if (var7 == 3) {
                           this.shock(var10, (var2 - 13.0) / 12.0, 8.0);
                        }
                     }
                     break;
                  case 10:
                     if (var7 == 1) {
                        for (int var14 = 0; var14 < 8; var14++) {
                           double var15 = var2 - var14;
                           if (!(var15 < 0.0) && !(var15 > 9.0)) {
                              Vec3 var17 = var8.add(this.forward.scale(1.2 + 1.48 * var14));
                              this.taper(var17, var17.add(0.0, (1.4 + var14 * 0.23) * Moves.sat(var15), 0.0), 0.43, this.color, 1.0 - var15 / 9.0);
                           }
                        }
                     }

                     if (var7 == 2) {
                        for (int var25 = 0; var25 < 8; var25++) {
                           double var46 = var25 * Math.PI / 4.0;
                           Vec3 var68 = this.circle(var13, 3.0, var46);
                           Vec3 var18 = this.circle(var13, 3.0, var46 + (Math.PI / 4));
                           this.q(var68, var18, var18.add(0.0, 2.0, 0.0), var68.add(0.0, 2.0, 0.0), this.color, 0.28, 0.28, 0.0, 0.0);
                           this.bar(var68, var18, 0.048, 16775150, 0.81);
                        }
                     }

                     if (var7 == 3) {
                        if (var2 < 16.0) {
                           for (int var26 = 0; var26 < 14; var26++) {
                              Vec3 var47 = this.circle(var13, 5.0 - var2 * 0.26, var26 * 2.4 + var2 * 0.23)
                                 .add(0.0, 1.0 + Math.sin(var2 * 0.4 + var26) * 0.9, 0.0);
                              this.taper(var47, var47.add(0.0, 1.2, 0.0), 0.14, this.color, 0.8);
                              this.glow(var47, 0.16, 16775150, 0.74);
                           }
                        } else {
                           this.rays(var13.add(0.0, 1.0, 0.0), var2 - 16.0, 4.1, var6);
                           this.shock(var13, (var2 - 16.0) / 9.0, 5.9);
                        }
                     }
               }
            }
         }
      }
   }

   static double fmin(double var0, double var2) {
      return Math.min(1.0, var0 / var2);
   }

   interface Sink {
      void put(Vec3 var1, int var2, double var3);
   }
}
