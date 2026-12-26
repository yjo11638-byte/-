summon minecraft:stray ~ ~ ~ {Tags:["afBoss","afB4","afSeen"],CustomName:{text:"균열의 사냥꾼 네리아",color:"light_purple",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/neria",Health:360f,attributes:[{id:"minecraft:max_health",base:360d},{id:"minecraft:movement_speed",base:0.32d},{id:"minecraft:armor",base:8d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d},{id:"minecraft:attack_damage",base:6d}],equipment:{mainhand:{id:"minecraft:bow",count:1,components:{"minecraft:enchantments":{"minecraft:power":2}}},chest:{id:"minecraft:leather_chestplate",count:1},head:{id:"minecraft:diamond_helmet",count:1}},drop_chances:{mainhand:0f,offhand:0f,feet:0f,legs:0f,chest:0f,head:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"균열의 성채  ·  권장 Lv.9","color":"gray"}
title @a[distance=..40] title {"text":"균열의 사냥꾼 네리아","color":"light_purple"}
