execute if score @s af_bt matches 30 run function aetherfall:boss/b5_0
execute if score @s af_bt matches 70..79 run function aetherfall:boss/b5_1
execute if score @s af_bt matches 82 run function aetherfall:boss/b5_2
execute if score @s af_bt matches 120 run function aetherfall:boss/b5_3
execute if score @s af_bt matches 160 if entity @s[tag=afP2] run function aetherfall:boss/b5_4
execute if score @s af_bt matches 185 if entity @s[tag=afP2] run function aetherfall:boss/b5_5
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
