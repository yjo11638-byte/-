advancement revoke @s only aetherfall:event/aldric
execute as @a[distance=..128] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..128] ~ ~ ~ 5 1
tellraw @a[distance=..128] ["",{"text":"✦  망국의 왕 알드릭 격파","color":"gold"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
