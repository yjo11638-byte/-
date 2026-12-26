execute if score @s af_bt matches 25 run function aetherfall:boss/b6_0
execute if score @s af_bt matches 60 run function aetherfall:boss/b6_1
execute if score @s af_bt matches 100 run function aetherfall:boss/b6_2
execute if score @s af_bt matches 135 run function aetherfall:boss/b6_3
execute if score @s af_bt matches 160 if entity @s[tag=afP2] run function aetherfall:boss/b6_4
execute if score @s af_bt matches 180 if entity @s[tag=afP2] run function aetherfall:boss/b6_5
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
