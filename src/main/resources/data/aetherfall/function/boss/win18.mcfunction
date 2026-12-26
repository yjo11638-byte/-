advancement revoke @s only aetherfall:event/fallen_lord
execute as @a[distance=..48] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..48] ~ ~ ~ 0.8 1
tellraw @a[distance=..48] ["",{"text":"✦  추락한 하늘 아스테리온 격파","color":"gold"},{"text":"   사냥 +8  •  다섯 인장을 다시 모으면 재도전할 수 있어요","color":"gray"}]
