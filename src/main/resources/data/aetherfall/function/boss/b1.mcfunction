execute if score @s af_bt matches 90..99 run function aetherfall:boss/b1_0
execute if score @s af_bt matches 45 run function aetherfall:boss/b1_1
execute if score @s af_bt matches 102 run function aetherfall:boss/b1_2
execute if score @s af_bt matches 130 if entity @s[tag=afP2] run function aetherfall:boss/b1_3
execute if score @s af_bt matches 150 if entity @s[tag=afP2] run function aetherfall:boss/b1_4
execute if score @s af_bt matches 180.. run scoreboard players set @s af_bt 0
