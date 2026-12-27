scoreboard players set @s af_hit 1
scoreboard players set @s af_raid 1200
summon minecraft:husk ~ ~ ~ {Tags:["afSentinel","afBoss","afB0","afSeen"],CustomName:{text:"타락한 파수꾼",color:"gold"},CustomNameVisible:0b,IsBaby:0b,Health:100f,attributes:[{id:"minecraft:scale",base:3.09d},{id:"minecraft:step_height",base:1.6d},{id:"minecraft:max_health",base:100d},{id:"minecraft:movement_speed",base:0.32d},{id:"minecraft:attack_damage",base:7d}],PersistenceRequired:1b,CanPickUpLoot:0b,equipment:{mainhand:{id:"minecraft:iron_axe",count:1,components:{"minecraft:attack_range":{max_reach:1.81f}}},chest:{id:"minecraft:chainmail_chestplate",count:1},head:{id:"minecraft:golden_helmet",count:1}},drop_chances:{mainhand:0f,offhand:0f,feet:0f,legs:0f,chest:0f,head:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound minecraft:entity.wither.spawn hostile @a[distance=..24] ~ ~ ~ 0.5 0.8
playsound aetherfall:boss.wake hostile @a[distance=..32] ~ ~ ~ 1 1
