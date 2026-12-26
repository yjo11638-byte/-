execute if score @s af_bt matches 20 run function aetherfall:boss/b18_0
execute if score @s af_bt matches 45..54 run function aetherfall:boss/b18_1
execute if score @s af_bt matches 56 run function aetherfall:boss/b18_2
execute if score @s af_bt matches 85 run function aetherfall:boss/b18_3
execute if score @s af_bt matches 115 run function aetherfall:boss/b18_4
execute if score @s af_bt matches 145 run function aetherfall:boss/b18_5
execute if score @s af_bt matches 170 if entity @s[tag=afP2] run function aetherfall:boss/b18_6
execute if score @s af_bt matches 195 if entity @s[tag=afP2] run function aetherfall:boss/b18_7
execute if score @s af_bt matches 220 if entity @s[tag=afP2] run function aetherfall:boss/b18_8
execute if score @s af_bt matches 245 if entity @s[tag=afP2] run function aetherfall:boss/b18_9
execute if score @s af_bt matches 260.. run scoreboard players set @s af_bt 0
