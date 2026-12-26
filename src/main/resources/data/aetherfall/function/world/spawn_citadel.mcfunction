scoreboard players set @s af_roll 0
execute if predicate aetherfall:p50 run scoreboard players set @s af_roll 1
execute if predicate aetherfall:p33 run scoreboard players set @s af_roll 2
execute if score @s af_roll matches 0 run summon minecraft:stray ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"균열 추적자",color:"light_purple"},equipment:{mainhand:{id:"minecraft:bow",count:1},chest:{id:"minecraft:leather_chestplate",count:1,components:{"minecraft:dyed_color":9055202}},head:{id:"minecraft:leather_helmet",count:1,components:{"minecraft:dyed_color":9055202}}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
execute if score @s af_roll matches 1 run summon minecraft:wither_skeleton ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"균열 파수꾼",color:"light_purple"},equipment:{mainhand:{id:"minecraft:golden_sword",count:1},head:{id:"minecraft:golden_helmet",count:1}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
execute if score @s af_roll matches 2 run summon minecraft:enderman ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"뒤틀린 방랑자",color:"light_purple"}}
