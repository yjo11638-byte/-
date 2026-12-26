execute if score @s af_bt matches 100..108 run function aetherfall:boss/b0_0
execute if score @s af_bt matches 60 run function aetherfall:boss/b0_1
execute if score @s af_bt matches 112 run function aetherfall:boss/b0_2
execute if score @s af_bt matches 30 if entity @s[tag=afP2] run function aetherfall:boss/b0_3
execute if score @s af_bt matches 140 if entity @s[tag=afP2] run function aetherfall:boss/b0_4
execute if score @s af_bt matches 160.. run scoreboard players set @s af_bt 0
