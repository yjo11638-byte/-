advancement revoke @s only aetherfall:event/tyrant_lord
execute as @a[distance=..48] run function aetherfall:boss/share
playsound aetherfall:boss.win player @a[distance=..48] ~ ~ ~ 0.8 1
tellraw @a[distance=..48] ["",{"text":"✦  용암 폭군 바르칸 격파","color":"red"},{"text":"   사냥 +8  •  약 20분 뒤 다시 깨어납니다","color":"gray"}]
tag @a[distance=..48] add afKey15
tellraw @a[distance=..48] {"text":"지역의 인장을 얻었습니다. 다섯 개를 모으면 천공의 제단이 깨어납니다.","color":"gold"}
