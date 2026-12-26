summon minecraft:wither_skeleton ~ ~ ~ {Tags:["afBoss","afB3","afSeen"],CustomName:{text:"망각의 군주 모르가스",color:"dark_aqua",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/morgas",Health:340f,attributes:[{id:"minecraft:max_health",base:340d},{id:"minecraft:movement_speed",base:0.28d},{id:"minecraft:armor",base:10d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d},{id:"minecraft:attack_damage",base:9d}],equipment:{mainhand:{id:"aetherfall:reaper_3",count:1},chest:{id:"minecraft:netherite_chestplate",count:1},head:{id:"minecraft:netherite_helmet",count:1}},drop_chances:{mainhand:0f,offhand:0f,feet:0f,legs:0f,chest:0f,head:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"거인의 묘지  ·  권장 Lv.7","color":"gray"}
title @a[distance=..40] title {"text":"망각의 군주 모르가스","color":"dark_aqua"}
