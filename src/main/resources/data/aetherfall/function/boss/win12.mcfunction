advancement revoke @s only aetherfall:event/ignis
execute as @a[distance=..128] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..128] ~ ~ ~ 5 1
tellraw @a[distance=..128] ["",{"text":"✦  재앙의 군주 이그니스 격파","color":"dark_red"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
