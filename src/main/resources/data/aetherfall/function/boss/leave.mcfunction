execute on passengers run kill @s
execute if entity @s[tag=!afB0] as @e[type=minecraft:marker,tag=afLair,tag=afBusy,distance=..96,sort=nearest,limit=1] run function aetherfall:world/lair_reset
particle minecraft:poof ~ ~1 ~ 0.4 0.8 0.4 0.05 30
data modify entity @s DeathLootTable set value "minecraft:empty"
tp @s ~ -400 ~
kill @s
