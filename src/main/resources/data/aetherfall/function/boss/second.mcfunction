execute if score @s af_stasis matches 1 run return 0
execute store result score @s af_hp run data get entity @s Health
execute if entity @a[distance=..48,gamemode=!spectator] run scoreboard players set @s af_lone 0
execute unless entity @a[distance=..48,gamemode=!spectator] run scoreboard players add @s af_lone 1
execute if entity @s[tag=afB0] run bossbar set aetherfall:sentinel players @a[distance=..40]
execute if entity @s[tag=afB0,tag=!afP2] if score @s af_hp matches ..50 run function aetherfall:boss/phase
execute if entity @s[tag=afB1] run bossbar set aetherfall:valgar players @a[distance=..40]
execute if entity @s[tag=afB1,tag=!afP2] if score @s af_hp matches ..110 run function aetherfall:boss/phase
execute if entity @s[tag=afB2] run bossbar set aetherfall:seraphine players @a[distance=..40]
execute if entity @s[tag=afB2,tag=!afP2] if score @s af_hp matches ..120 run function aetherfall:boss/phase
execute if entity @s[tag=afB3] run bossbar set aetherfall:morgas players @a[distance=..40]
execute if entity @s[tag=afB3,tag=!afP2] if score @s af_hp matches ..170 run function aetherfall:boss/phase
execute if entity @s[tag=afB4] run bossbar set aetherfall:neria players @a[distance=..40]
execute if entity @s[tag=afB4,tag=!afP2] if score @s af_hp matches ..180 run function aetherfall:boss/phase
execute if entity @s[tag=afB5] run bossbar set aetherfall:aldric players @a[distance=..40]
execute if entity @s[tag=afB5,tag=!afP2] if score @s af_hp matches ..150 run function aetherfall:boss/phase
execute if entity @s[tag=afB6] run bossbar set aetherfall:setra players @a[distance=..40]
execute if entity @s[tag=afB6,tag=!afP2] if score @s af_hp matches ..190 run function aetherfall:boss/phase
execute if entity @s[tag=afB7] run bossbar set aetherfall:iskaria players @a[distance=..40]
execute if entity @s[tag=afB7,tag=!afP2] if score @s af_hp matches ..150 run function aetherfall:boss/phase
execute if entity @s[tag=afB8] run bossbar set aetherfall:kaan players @a[distance=..40]
execute if entity @s[tag=afB8,tag=!afP2] if score @s af_hp matches ..165 run function aetherfall:boss/phase
execute if entity @s[tag=afB9] run bossbar set aetherfall:malakai players @a[distance=..40]
execute if entity @s[tag=afB9,tag=!afP2] if score @s af_hp matches ..170 run function aetherfall:boss/phase
execute if entity @s[tag=afB10] run bossbar set aetherfall:bron players @a[distance=..40]
execute if entity @s[tag=afB10,tag=!afP2] if score @s af_hp matches ..225 run function aetherfall:boss/phase
execute if entity @s[tag=afB11] run bossbar set aetherfall:hakuren players @a[distance=..40]
execute if entity @s[tag=afB11,tag=!afP2] if score @s af_hp matches ..210 run function aetherfall:boss/phase
execute if entity @s[tag=afB12] run bossbar set aetherfall:ignis players @a[distance=..40]
execute if entity @s[tag=afB12,tag=!afP2] if score @s af_hp matches ..325 run function aetherfall:boss/phase
execute if entity @s[tag=afB13] run bossbar set aetherfall:stag_lord players @a[distance=..40]
execute if entity @s[tag=afB13,tag=!afP2] if score @s af_hp matches ..230 run function aetherfall:boss/phase
execute if entity @s[tag=afB14] run bossbar set aetherfall:prism_lord players @a[distance=..40]
execute if entity @s[tag=afB14,tag=!afP2] if score @s af_hp matches ..250 run function aetherfall:boss/phase
execute if entity @s[tag=afB15] run bossbar set aetherfall:tyrant_lord players @a[distance=..40]
execute if entity @s[tag=afB15,tag=!afP2] if score @s af_hp matches ..300 run function aetherfall:boss/phase
execute if entity @s[tag=afB16] run bossbar set aetherfall:eye_lord players @a[distance=..40]
execute if entity @s[tag=afB16,tag=!afP2] if score @s af_hp matches ..280 run function aetherfall:boss/phase
execute if entity @s[tag=afB17] run bossbar set aetherfall:empress_lord players @a[distance=..40]
execute if entity @s[tag=afB17,tag=!afP2] if score @s af_hp matches ..310 run function aetherfall:boss/phase
execute if entity @s[tag=afB18] run bossbar set aetherfall:fallen_lord players @a[distance=..40]
execute if entity @s[tag=afB18,tag=!afP2] if score @s af_hp matches ..500 run function aetherfall:boss/phase
execute if score @s af_lone matches 30.. run function aetherfall:boss/leave
