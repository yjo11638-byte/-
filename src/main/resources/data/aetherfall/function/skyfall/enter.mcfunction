execute store result score @s af_rx run data get entity @s Pos[0]
execute store result score @s af_ry run data get entity @s Pos[1]
execute store result score @s af_rz run data get entity @s Pos[2]
tag @s add afTravel
execute if score #hub af_bt matches 1 run function aetherfall:skyfall/arrive
execute unless score #hub af_bt matches 1 run function aetherfall:skyfall/prep
