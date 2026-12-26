execute if score @s af_bt matches 40 run function aetherfall:boss/b3_0
execute if score @s af_bt matches 80 run function aetherfall:boss/b3_1
execute if score @s af_bt matches 120 run function aetherfall:boss/b3_2
execute if score @s af_bt matches 150 if entity @s[tag=afP2] run function aetherfall:boss/b3_3
execute if score @s af_bt matches 180 if entity @s[tag=afP2] run function aetherfall:boss/b3_4
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
