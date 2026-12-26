summon minecraft:wither_skeleton ~ ~ ~ {Tags:["afBoss","afB1","afSeen"],CustomName:{text:"강철맹세 발가르",color:"red",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/valgar",Health:220f,attributes:[{id:"minecraft:max_health",base:220d},{id:"minecraft:movement_speed",base:0.29d},{id:"minecraft:armor",base:8d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d},{id:"minecraft:attack_damage",base:8d}],equipment:{mainhand:{id:"aetherfall:berserk_2",count:1},chest:{id:"minecraft:iron_chestplate",count:1},head:{id:"minecraft:iron_helmet",count:1}},drop_chances:{mainhand:0f,offhand:0f,feet:0f,legs:0f,chest:0f,head:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"발가르의 산채  ·  권장 Lv.4","color":"gray"}
title @a[distance=..40] title {"text":"강철맹세 발가르","color":"red"}
