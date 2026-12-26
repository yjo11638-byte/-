execute if score @s af_bt matches 20 run function aetherfall:boss/b17_0
execute if score @s af_bt matches 55 run function aetherfall:boss/b17_1
execute if score @s af_bt matches 85 run function aetherfall:boss/b17_2
execute if score @s af_bt matches 120 run function aetherfall:boss/b17_3
execute if score @s af_bt matches 150 if entity @s[tag=afP2] run function aetherfall:boss/b17_4
execute if score @s af_bt matches 180 if entity @s[tag=afP2] run function aetherfall:boss/b17_5
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
