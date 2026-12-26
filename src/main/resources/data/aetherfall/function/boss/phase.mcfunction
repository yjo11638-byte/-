tag @s add afP2
effect give @s minecraft:speed infinite 0 true
particle minecraft:flash{color:[1.0,1.0,1.0,1.0]} ~ ~1 ~ 0 0 0 0 1
particle minecraft:soul_fire_flame ~ ~1 ~ 0.6 1 0.6 0.12 80
playsound aetherfall:boss.phase hostile @a[distance=..40] ~ ~ ~ 1 0.8
title @a[distance=..40] actionbar {"text":"보스가 분노합니다! 새로운 기술에 주의하세요","color":"red"}
