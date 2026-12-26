execute as @a[distance=..8,gamemode=!creative,gamemode=!spectator] run damage @s 11 aetherfall:boss_skill
particle minecraft:dust{color:[0.2,0.9,0.75],scale:2.2} ~ ~0.6 ~ 3.6363636363636362 0.4 3.6363636363636362 0 112 force @a[distance=..48]
particle minecraft:explosion ~ ~0.5 ~ 2.6666666666666665 0.1 2.6666666666666665 0 7
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 0.9 0.8
kill @s
