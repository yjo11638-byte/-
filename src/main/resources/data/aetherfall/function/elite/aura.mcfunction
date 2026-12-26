execute if score @s af_aff matches 1 run particle minecraft:flame ~ ~1 ~ 0.4 0.6 0.4 0.02 8
execute if score @s af_aff matches 1 run effect give @a[distance=..3,gamemode=!creative,gamemode=!spectator] minecraft:weakness 2 0
execute if score @s af_aff matches 2 run particle minecraft:snowflake ~ ~1 ~ 0.4 0.6 0.4 0.02 8
execute if score @s af_aff matches 2 run effect give @a[distance=..4,gamemode=!creative,gamemode=!spectator] minecraft:slowness 2 0
execute if score @s af_aff matches 3 run particle minecraft:spore_blossom_air ~ ~1 ~ 0.4 0.6 0.4 0.02 8
execute if score @s af_aff matches 3 run effect give @a[distance=..2.5,gamemode=!creative,gamemode=!spectator] minecraft:poison 2 0
execute if score @s af_aff matches 4 run particle minecraft:enchanted_hit ~ ~1 ~ 0.4 0.6 0.4 0.02 8
execute if score @s af_aff matches 4 run effect give @s minecraft:absorption 3 0 true
execute if score @s af_aff matches 5 run particle minecraft:cloud ~ ~1 ~ 0.4 0.6 0.4 0.02 8
execute if score @s af_aff matches 5 run effect give @s minecraft:jump_boost 2 1 true
