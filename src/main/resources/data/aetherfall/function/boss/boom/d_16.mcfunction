execute as @a[distance=4..13,gamemode=!creative,gamemode=!spectator] run damage @s 9 aetherfall:boss_skill
particle minecraft:dust{color:[0.2,0.9,0.75],scale:2.4} ~ ~0.6 ~ 6 0.3 6 0 160 force @a[distance=..48]
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 1 0.7
kill @s
