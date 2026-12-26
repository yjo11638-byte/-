execute if score @s af_bt matches 30 run function aetherfall:boss/b7_0
execute if score @s af_bt matches 65 run function aetherfall:boss/b7_1
execute if score @s af_bt matches 100 run function aetherfall:boss/b7_2
execute if score @s af_bt matches 130 if entity @s[tag=afP2] run function aetherfall:boss/b7_3
execute if score @s af_bt matches 165 if entity @s[tag=afP2] run function aetherfall:boss/b7_4
execute if score @s af_bt matches 190.. run scoreboard players set @s af_bt 0
