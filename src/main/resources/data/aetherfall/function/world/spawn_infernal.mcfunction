scoreboard players set @s af_roll 0
execute if predicate aetherfall:p50 run scoreboard players set @s af_roll 1
execute if predicate aetherfall:p33 run scoreboard players set @s af_roll 2
execute if score @s af_roll matches 0 run summon minecraft:wither_skeleton ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"재앙의 기사",color:"dark_red"},equipment:{mainhand:{id:"minecraft:iron_sword",count:1},offhand:{id:"minecraft:shield",count:1},head:{id:"minecraft:netherite_helmet",count:1}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
execute if score @s af_roll matches 1 run summon minecraft:blaze ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"불씨 정령",color:"dark_red"}}
execute if score @s af_roll matches 2 run summon minecraft:wither_skeleton ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"불꽃 처형인",color:"dark_red"},equipment:{mainhand:{id:"minecraft:golden_axe",count:1},chest:{id:"minecraft:golden_chestplate",count:1},head:{id:"minecraft:golden_helmet",count:1}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
