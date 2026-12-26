effect give @s minecraft:slow_falling 5 0 true
scoreboard players operation #tx af_tp = #wx4 af_tp
scoreboard players operation #ty af_tp = #wy4 af_tp
scoreboard players operation #tz af_tp = #wz4 af_tp
scoreboard players add #ty af_tp 1
execute in aetherfall:skyfall positioned 0.5 0 0.5 run function aetherfall:tp/go
playsound minecraft:entity.enderman.teleport player @s ~ ~ ~ 0.7 1.2
