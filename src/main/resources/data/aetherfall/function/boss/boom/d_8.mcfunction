execute as @a[distance=4..13,gamemode=!creative,gamemode=!spectator] run damage @s 9 aetherfall:boss_skill
playsound aetherfall:boss.blast hostile @a[distance=..128] ~ ~ ~ 5 0.7
kill @s
