tag @s add afElite
scoreboard players set @s af_aff 1
execute if predicate aetherfall:p50 run scoreboard players set @s af_aff 2
execute if predicate aetherfall:p33 run scoreboard players set @s af_aff 3
execute if predicate aetherfall:p25 run scoreboard players set @s af_aff 4
execute if predicate aetherfall:p20 run scoreboard players set @s af_aff 5
attribute @s minecraft:max_health modifier add 67e2a970-4aac-4e47-bd07-075772ff0101 afElite 1.5 multiply_base
attribute @s minecraft:attack_damage modifier add 67e2a970-4aac-4e47-bd07-075772ff0102 afElite 0.35 multiply_base
execute store result entity @s Health float 1 run attribute @s minecraft:max_health get
execute if score @s af_aff matches 1 run function aetherfall:elite/a1
execute if score @s af_aff matches 2 run function aetherfall:elite/a2
execute if score @s af_aff matches 3 run function aetherfall:elite/a3
execute if score @s af_aff matches 4 run function aetherfall:elite/a4
execute if score @s af_aff matches 5 run function aetherfall:elite/a5
