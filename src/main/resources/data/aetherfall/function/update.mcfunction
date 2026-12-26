scoreboard players set @s af_max 100
scoreboard players operation @s af_max += @s af_vit
scoreboard players operation @s af_max += @s af_vit
scoreboard players operation @s af_max += @s af_vit
scoreboard players operation @s af_max += @s af_vit
scoreboard players operation @s af_max += @s af_vit
execute if score @s af_mp > @s af_max run scoreboard players operation @s af_mp = @s af_max
attribute @s minecraft:max_health modifier remove aetherfall:vitality
execute if score @s af_vit matches 1 run attribute @s minecraft:max_health modifier add aetherfall:vitality 2 add_value
execute if score @s af_vit matches 2 run attribute @s minecraft:max_health modifier add aetherfall:vitality 4 add_value
execute if score @s af_vit matches 3 run attribute @s minecraft:max_health modifier add aetherfall:vitality 6 add_value
execute if score @s af_vit matches 4 run attribute @s minecraft:max_health modifier add aetherfall:vitality 8 add_value
execute if score @s af_vit matches 5 run attribute @s minecraft:max_health modifier add aetherfall:vitality 10 add_value
execute if score @s af_vit matches 6 run attribute @s minecraft:max_health modifier add aetherfall:vitality 12 add_value
execute if score @s af_vit matches 7 run attribute @s minecraft:max_health modifier add aetherfall:vitality 14 add_value
execute if score @s af_vit matches 8 run attribute @s minecraft:max_health modifier add aetherfall:vitality 16 add_value
execute if score @s af_vit matches 9 run attribute @s minecraft:max_health modifier add aetherfall:vitality 18 add_value
execute if score @s af_vit matches 10 run attribute @s minecraft:max_health modifier add aetherfall:vitality 20 add_value
