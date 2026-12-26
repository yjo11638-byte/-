execute if score @s af_bt matches 20 run function aetherfall:boss/b14_0
execute if score @s af_bt matches 60 run function aetherfall:boss/b14_1
execute if score @s af_bt matches 90 run function aetherfall:boss/b14_2
execute if score @s af_bt matches 115 run function aetherfall:boss/b14_3
execute if score @s af_bt matches 140 if entity @s[tag=afP2] run function aetherfall:boss/b14_4
execute if score @s af_bt matches 165 if entity @s[tag=afP2] run function aetherfall:boss/b14_5
execute if score @s af_bt matches 180.. run scoreboard players set @s af_bt 0
