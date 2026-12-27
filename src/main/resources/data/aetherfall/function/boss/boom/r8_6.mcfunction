execute as @a[distance=..8,gamemode=!creative,gamemode=!spectator] run damage @s 11 aetherfall:boss_skill
particle minecraft:explosion ~ ~0.5 ~ 2.6666666666666665 0.1 2.6666666666666665 0 7
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 0.9 0.8
kill @s
