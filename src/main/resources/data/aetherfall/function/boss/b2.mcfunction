execute if score @s af_bt matches 40 run function aetherfall:boss/b2_0
execute if score @s af_bt matches 95 run function aetherfall:boss/b2_1
execute if score @s af_bt matches 120 if entity @s[tag=afP2] run function aetherfall:boss/b2_2
execute if score @s af_bt matches 150 if entity @s[tag=afP2] run function aetherfall:boss/b2_3
execute if score @s af_bt matches 180.. run scoreboard players set @s af_bt 0
