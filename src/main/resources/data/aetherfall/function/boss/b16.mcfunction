execute if score @s af_bt matches 20 run function aetherfall:boss/b16_0
execute if score @s af_bt matches 28 run function aetherfall:boss/b16_1
execute if score @s af_bt matches 36 run function aetherfall:boss/b16_2
execute if score @s af_bt matches 70 run function aetherfall:boss/b16_3
execute if score @s af_bt matches 110 run function aetherfall:boss/b16_4
execute if score @s af_bt matches 140 if entity @s[tag=afP2] run function aetherfall:boss/b16_5
execute if score @s af_bt matches 170 if entity @s[tag=afP2] run function aetherfall:boss/b16_6
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
