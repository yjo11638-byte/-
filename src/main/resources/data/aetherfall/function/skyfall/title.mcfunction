# each place says its name once and never again
execute if score #r af_bt matches 1 run tag @s add afSaw1
execute if score #r af_bt matches 2 run tag @s add afSaw2
execute if score #r af_bt matches 3 run tag @s add afSaw3
execute if score #r af_bt matches 4 run tag @s add afSaw4
execute if score #r af_bt matches 5 run tag @s add afSaw5
execute if score #r af_bt matches 7 run tag @s add afSaw7
title @s times 10 40 15
execute if score #r af_bt matches 1 run title @s subtitle {"text":"추락한 하늘","color":"gray"}
execute if score #r af_bt matches 2 run title @s subtitle {"text":"추락한 하늘","color":"gray"}
execute if score #r af_bt matches 3 run title @s subtitle {"text":"추락한 하늘","color":"gray"}
execute if score #r af_bt matches 4 run title @s subtitle {"text":"추락한 하늘","color":"gray"}
execute if score #r af_bt matches 5 run title @s subtitle {"text":"추락한 하늘","color":"gray"}
execute if score #r af_bt matches 7 run title @s subtitle {"text":"다섯 인장을 모아 제단에 바치세요","color":"gray"}
execute if score #r af_bt matches 1 run title @s title {"text":"별빛 평원","color":"aqua"}
execute if score #r af_bt matches 2 run title @s title {"text":"수정 협곡","color":"light_purple"}
execute if score #r af_bt matches 3 run title @s title {"text":"잿불 황야","color":"red"}
execute if score #r af_bt matches 4 run title @s title {"text":"심연 늪","color":"dark_aqua"}
execute if score #r af_bt matches 5 run title @s title {"text":"달서리 고원","color":"white"}
execute if score #r af_bt matches 7 run title @s title {"text":"천공의 거점","color":"gold"}
