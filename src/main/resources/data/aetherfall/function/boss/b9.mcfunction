execute if score @s af_bt matches 35 run function aetherfall:boss/b9_0
execute if score @s af_bt matches 70 run function aetherfall:boss/b9_1
execute if score @s af_bt matches 110 run function aetherfall:boss/b9_2
execute if score @s af_bt matches 140 if entity @s[tag=afP2] run function aetherfall:boss/b9_3
execute if score @s af_bt matches 170 if entity @s[tag=afP2] run function aetherfall:boss/b9_4
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
