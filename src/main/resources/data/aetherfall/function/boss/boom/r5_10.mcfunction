execute as @a[distance=..5,gamemode=!creative,gamemode=!spectator] run damage @s 10 aetherfall:boss_skill
particle minecraft:explosion ~ ~0.5 ~ 1.6666666666666667 0.1 1.6666666666666667 0 4
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 0.9 1
kill @s
