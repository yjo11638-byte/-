summon minecraft:marker ~ ~ ~ {Tags:["afOrb","afNew","af_o18"]}
execute as @e[type=minecraft:marker,tag=afNew,distance=..1,sort=nearest,limit=1] run tp @s ~ ~ ~ ~ ~
tag @e[type=minecraft:marker,tag=afNew,distance=..1] remove afNew
playsound minecraft:entity.blaze.shoot hostile @a[distance=..128] ~ ~ ~ 0.5 1.2
