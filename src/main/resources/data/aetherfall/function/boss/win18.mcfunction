advancement revoke @s only aetherfall:event/fallen_lord
execute as @a[distance=..128] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..128] ~ ~ ~ 5 1
tellraw @a[distance=..128] ["",{"text":"✦  추락한 하늘 아스테리온 격파","color":"gold"},{"text":"   사냥 +8  •  다섯 인장을 다시 모으면 재도전할 수 있어요","color":"gray"}]
tag @a[distance=..128] remove afKey13
tag @a[distance=..128] remove afKey14
tag @a[distance=..128] remove afKey15
tag @a[distance=..128] remove afKey16
tag @a[distance=..128] remove afKey17
