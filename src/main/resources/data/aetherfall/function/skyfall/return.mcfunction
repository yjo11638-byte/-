effect give @s minecraft:resistance 5 4 true
execute unless score @s af_rx matches -524000..524000 run function aetherfall:skyfall/spawn
execute unless score @s af_rz matches -524000..524000 run function aetherfall:skyfall/spawn
scoreboard players operation #tx af_tp = @s af_rx
scoreboard players operation #ty af_tp = @s af_ry
scoreboard players operation #tz af_tp = @s af_rz
execute in minecraft:overworld positioned 0.5 0 0.5 run function aetherfall:tp/go
playsound minecraft:block.portal.travel player @s ~ ~ ~ 0.3 1.4
