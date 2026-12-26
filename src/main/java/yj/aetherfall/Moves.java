package yj.aetherfall;

final class Moves {
   static int length(int var0, int var1) {
      if (var1 == 0) {
         return Combat.SPEED[var0];
      } else if (var1 == 3) {
         return switch (var0) {
            case 1, 3, 8 -> 23;
            default -> 22;
            case 4 -> 18;
            case 7 -> 20;
         };
      } else if (var1 == 2 && var0 == 1) {
         return 21;
      } else {
         return var1 == 2 ? 15 : 11;
      }
   }

   static double sat(double var0) {
      return Math.max(0.0, Math.min(1.0, var0));
   }

   static double smooth(double var0) {
      var0 = sat(var0);
      return var0 * var0 * (3.0 - 2.0 * var0);
   }

   static double ramp(double var0, double var2, double var4) {
      return smooth((var4 - var0) / (var2 - var0));
   }

   static double contact(int var0, int var1) {
      if (var1 != 0) {
         if (var1 == 3) {
            return switch (var0) {
               case 2, 10 -> 0.71;
               default -> 0.27;
               case 5, 9 -> 0.56;
               case 7 -> 0.45;
            };
         } else {
            return var1 == 1 ? 0.19 : 0.31;
         }
      } else {
         return (var0 != 2 && var0 != 3 && var0 != 9 && var0 != 10 ? Math.floor(Combat.SPEED[var0] * 0.45) : 2.0) / Combat.SPEED[var0];
      }
   }

   static class Pose {
      double weight;
      double pre;
      double hit;
      double flow;
      double turn;
      double lean;
      double armX;
      double armY;
      double armZ;
      double otherX;
      double otherY;
      double otherZ;
      double step;
      double roll;
      double pitch;
      double yaw;
      double x;
      double y;
      double z;

      Pose(int var1, int var2, int var3, double var4) {
         double var6 = Moves.sat(var4 / Moves.length(var1, var2));
         double var8 = Moves.contact(var1, var2);
         double var10 = Moves.ramp(0.0, var8 * 0.73, var6);
         double var12 = Moves.ramp(var8 * 0.65, var8 + 0.065, var6);
         double var14 = 1.0 - Moves.ramp(Math.min(0.85, var8 + 0.17), 1.0, var6);
         this.weight = Moves.ramp(0.0, Math.min(var8 * 0.63, 0.13), var6) * var14;
         this.pre = var10 * (1.0 - var12);
         this.hit = var12 * var14;
         this.flow = Math.sin(Math.PI * var6);
         double var16 = Math.sin(Math.PI * Moves.sat((var6 - var8) / Math.max(0.15, 1.0 - var8))) * var14;
         double var18 = var3 == 1 ? -1 : 1;
         double var20 = this.hit - this.pre;
         this.step = 0.36 * this.hit + 0.14 * this.pre;
         this.lean = 0.18 * this.hit - 0.09 * this.pre;
         this.otherX = -0.42 * this.weight + 0.55 * var20;
         this.otherZ = -0.35 * this.weight;
         if (var1 == 3) {
            double var22 = this.weight * (1.0 - 0.55 * var12);
            this.turn = -0.81 * this.weight;
            this.armX = -1.56 * this.weight + 0.15 * var16;
            this.armY = -0.32 * this.weight;
            this.otherX = -1.52 * this.weight;
            this.otherY = 0.42 * this.weight + 0.83 * var22;
            this.otherZ = -0.3 * var22;
            this.x = -0.32 * this.weight;
            this.y = 0.19 * this.weight;
            this.z = 0.15 * this.pre - 0.23 * this.hit;
            this.roll = -32.0 * this.weight;
            this.yaw = 47.0 * this.weight;
            this.pitch = 11.0 * var16;
         } else if (var1 != 5 && var1 != 7 && (var1 != 1 || var3 != 2)) {
            if (var1 == 4 || var1 == 8) {
               double var26 = var1 == 8 ? 1.0 : 0.52;
               this.armX = -0.32 * this.pre - 1.55 * this.hit;
               this.armY = -0.36 * this.hit;
               this.armZ = 0.54 * this.pre - 0.15 * this.hit;
               this.lean = 0.39 * this.hit;
               this.turn = 0.62 * var20;
               this.step = 0.65 * this.hit;
               this.otherX = var1 == 8 ? -1.44 * this.hit : 0.85 * this.hit;
               this.otherY = 0.66 * this.hit;
               this.x = -0.29 * this.hit;
               this.y = 0.11 * this.pre - 0.07 * var16;
               this.z = 0.12 * this.pre - 0.54 * this.hit;
               this.roll = (1.0 - var26) * var18 * 85.0 * this.weight;
               this.pitch = -76.0 * this.weight;
               this.yaw = 19.0 * var20;
            } else if (var1 != 1 && var1 != 6) {
               double var25 = var2 == 3 ? 1.0 : 0.45;
               this.turn = 0.48 * var20;
               this.armX = -(1.5 + 1.4 * var25) * this.pre - 1.36 * this.hit;
               this.armZ = 0.58 * this.weight;
               this.otherX = -1.64 * this.weight;
               this.otherY = 0.31 * this.weight;
               this.otherZ = -var25 * this.weight;
               if (var1 == 9) {
                  this.armX = -2.4 * this.weight;
                  this.otherX = this.armX;
                  this.armZ = 0.91 * this.weight;
                  this.otherZ = -this.armZ;
               }

               if (var1 == 10) {
                  this.armX = -2.9 * this.pre - 0.85 * this.hit;
                  this.lean = 0.44 * this.hit;
               }

               this.x = -0.15 * this.weight + 0.13 * this.pre;
               this.y = 0.46 * this.pre - 0.09 * this.hit;
               this.z = -0.23 * this.hit;
               this.roll = (var1 == 10 ? -1 : 1) * (37.0 * this.pre - 22.0 * this.hit);
               this.pitch = 27.0 * this.pre - 56.0 * this.hit;
               this.yaw = 15.0 * var16;
            } else {
               this.turn = var18 * (0.94 * var20 + 0.16 * var16);
               this.armX = -1.52 * this.weight - 0.35 * this.pre + 0.31 * var16;
               this.armY = -var18 * 1.16 * var20;
               this.armZ = var18 * (0.61 * this.pre - 0.42 * this.hit);
               this.lean = 0.24 * this.hit;
               if (var1 == 6) {
                  this.armZ *= 0.4;
                  this.turn *= 1.25;
               }

               this.x = var18 * (0.16 * this.pre - 0.61 * this.hit);
               this.y = 0.15 * this.pre - 0.06 * this.hit;
               this.z = -0.15 * this.weight;
               this.roll = var18 * ((var1 == 6 ? 125 : 103) * this.hit - 51.0 * this.pre);
               this.pitch = -34.0 * this.weight;
               this.yaw = -22.0 * var20;
               if (var1 == 1 && var2 == 2) {
                  this.turn = (Math.PI * 4) * Moves.ramp(0.02, 0.97, var6);
                  this.armZ = 1.13 * this.weight;
                  this.armY = 0.0;
                  this.roll = 102.0 * Math.sin(var6 * Math.PI * 4.0) * this.weight;
               }
            }
         } else {
            double var24 = var1 == 7 ? 0.8 : 0.14;
            this.turn = var24 * var20;
            this.lean = 0.49 * this.hit - 0.29 * this.pre;
            this.armX = -2.97 * this.pre - 1.02 * this.hit + 0.24 * var16;
            this.armY = -var24 * var20;
            this.armZ = -0.17 * this.weight;
            this.otherX = this.armX * 0.89;
            this.otherY = 0.58 * this.weight;
            this.otherZ = -0.12 * this.weight;
            this.step = 0.61 * this.hit + 0.19 * this.pre;
            this.x = -0.21 * this.weight + var24 * (0.24 * this.pre - 0.42 * this.hit);
            this.y = 0.49 * this.pre - 0.24 * this.hit;
            this.z = -0.22 * this.hit;
            this.pitch = 64.0 * this.pre - 86.0 * this.hit + 12.0 * var16;
            this.roll = var24 * (72.0 * this.hit - 36.0 * this.pre);
         }

         if (var2 == 3) {
            this.y = this.y + 0.12 * this.flow;
            this.z = this.z - 0.1 * this.flow;
         }
      }
   }
}
