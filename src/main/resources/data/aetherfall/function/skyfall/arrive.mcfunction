tag @s remove afTravel
effect give @s minecraft:resistance 5 4 true
effect give @s minecraft:slow_falling 5 0 true
execute in aetherfall:skyfall run tp @s 0.5 261 21.5 180 0
playsound aetherfall:boss.win player @s ~ ~ ~ 0.7 0.8
tellraw @s ["",{"text":"✦  추락한 하늘   ","color":"gold"},{"text":"파란 발판에서 웅크리면 땅으로 내려갑니다. 지역의 보스 터를 발견하면 그 지역의 문이 열려요.","color":"white"}]
