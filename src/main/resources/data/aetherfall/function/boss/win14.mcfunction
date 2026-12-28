advancement revoke @s only aetherfall:event/prism_lord
execute as @a[distance=..128] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..128] ~ ~ ~ 5 1
tellraw @a[distance=..128] ["",{"text":"✦  수정 심장 프리즈마 격파","color":"light_purple"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
tag @a[distance=..128] add afKey14
tellraw @a[distance=..128] {"text":"지역의 인장을 얻었습니다. 다섯 개를 모으면 천공의 제단이 깨어납니다.","color":"gold"}
