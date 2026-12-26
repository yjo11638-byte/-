execute unless score @s af_lv matches 1.. run function aetherfall:init
execute if score @s af_death matches 1.. unless entity @s[nbt={Health:0.0f}] run function aetherfall:respawn
execute if score @s af matches 1.. run function aetherfall:input
scoreboard players set @s af 0
scoreboard players enable @s af
execute if score @s af_cd matches 1.. run scoreboard players remove @s af_cd 1
execute if score @s af_alt matches 1.. run scoreboard players remove @s af_alt 1
execute if score @s af_raid matches 1.. run scoreboard players remove @s af_raid 1
scoreboard players add @s af_clock 1
execute if score @s af_clock matches 20.. run function aetherfall:regen
execute if score @s af_normal matches 1.. run scoreboard players remove @s af_normal 1
execute if score @s af_ult matches 1.. run scoreboard players remove @s af_ult 1
