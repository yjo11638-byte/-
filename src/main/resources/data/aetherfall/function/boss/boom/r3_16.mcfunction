execute as @a[distance=..3,gamemode=!creative,gamemode=!spectator] run damage @s 7 aetherfall:boss_skill
particle minecraft:dust{color:[0.2,0.9,0.75],scale:2.2} ~ ~0.6 ~ 1.3636363636363635 0.4 1.3636363636363635 0 42 force @a[distance=..48]
particle minecraft:explosion ~ ~0.5 ~ 1.0 0.1 1.0 0 2
playsound aetherfall:boss.blast hostile @a[distance=..32] ~ ~ ~ 0.9 1.2
kill @s
