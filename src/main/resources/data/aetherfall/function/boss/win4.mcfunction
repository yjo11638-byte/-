advancement revoke @s only aetherfall:event/neria
execute as @a[distance=..48] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..48] ~ ~ ~ 0.8 1
tellraw @a[distance=..48] ["",{"text":"✦  균열의 사냥꾼 네리아 격파","color":"light_purple"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
