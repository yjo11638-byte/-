execute as @a[distance=..3,gamemode=!creative,gamemode=!spectator] run damage @s 7 aetherfall:boss_skill
particle minecraft:explosion ~ ~0.5 ~ 1.0 0.1 1.0 0 2
playsound aetherfall:boss.blast hostile @a[distance=..128] ~ ~ ~ 5 1.2
kill @s
