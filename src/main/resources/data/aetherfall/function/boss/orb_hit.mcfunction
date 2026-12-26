execute as @a[distance=..1.5,gamemode=!creative,gamemode=!spectator] run damage @s 6 aetherfall:boss_skill
particle minecraft:explosion ~ ~0.9 ~ 0 0 0 0 1
playsound aetherfall:boss.blast hostile @a[distance=..24] ~ ~ ~ 0.5 1.5
kill @s
