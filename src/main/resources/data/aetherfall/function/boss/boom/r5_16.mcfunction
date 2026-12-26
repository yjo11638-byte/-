execute as @a[distance=..5,gamemode=!creative,gamemode=!spectator] run damage @s 10 aetherfall:boss_skill
particle minecraft:dust{color:[0.2,0.9,0.75],scale:2.2} ~ ~0.6 ~ 2.2727272727272725 0.4 2.2727272727272725 0 70 force @a[distance=..48]
particle minecraft:explosion ~ ~0.5 ~ 1.6666666666666667 0.1 1.6666666666666667 0 4
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 0.9 1
kill @s
