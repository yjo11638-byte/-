scoreboard players set #w af_bt 0
function aetherfall:skyfall/second
execute store result score #now af_wait run time query gametime
execute as @e[type=#aetherfall:boss_base,tag=afBoss] at @s run function aetherfall:boss/second
execute as @e[type=minecraft:marker,tag=afMob] at @s if entity @a[distance=..24,gamemode=!spectator] run function aetherfall:world/mob
execute as @e[type=minecraft:marker,tag=afLair] at @s run function aetherfall:world/lair
execute at @a[gamemode=!spectator] as @e[type=#aetherfall:elite_ok,tag=!afSeen,distance=..48] at @s run function aetherfall:elite/roll
execute as @e[type=#aetherfall:elite_ok,tag=afElite] at @s run function aetherfall:elite/aura
execute unless entity @e[type=#aetherfall:boss_base,tag=afB0] run bossbar set aetherfall:sentinel players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB1] run bossbar set aetherfall:valgar players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB2] run bossbar set aetherfall:seraphine players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB3] run bossbar set aetherfall:morgas players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB4] run bossbar set aetherfall:neria players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB5] run bossbar set aetherfall:aldric players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB6] run bossbar set aetherfall:setra players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB7] run bossbar set aetherfall:iskaria players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB8] run bossbar set aetherfall:kaan players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB9] run bossbar set aetherfall:malakai players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB10] run bossbar set aetherfall:bron players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB11] run bossbar set aetherfall:hakuren players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB12] run bossbar set aetherfall:ignis players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB13] run bossbar set aetherfall:stag_lord players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB14] run bossbar set aetherfall:prism_lord players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB15] run bossbar set aetherfall:tyrant_lord players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB16] run bossbar set aetherfall:eye_lord players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB17] run bossbar set aetherfall:empress_lord players
execute unless entity @e[type=#aetherfall:boss_base,tag=afB18] run bossbar set aetherfall:fallen_lord players
