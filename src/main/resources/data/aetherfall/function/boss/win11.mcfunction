advancement revoke @s only aetherfall:event/hakuren
execute as @a[distance=..128] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..128] ~ ~ ~ 5 1
tellraw @a[distance=..128] ["",{"text":"✦  벚꽃 검귀 하쿠렌 격파","color":"light_purple"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
