execute if entity @s[tag=af_starlair] unless score #wp1 af_bt matches 1 if entity @a[distance=..34] run function aetherfall:skyfall/wp1
execute if entity @s[tag=af_crystallair] unless score #wp2 af_bt matches 1 if entity @a[distance=..34] run function aetherfall:skyfall/wp2
execute if entity @s[tag=af_emberlair] unless score #wp3 af_bt matches 1 if entity @a[distance=..34] run function aetherfall:skyfall/wp3
execute if entity @s[tag=af_abysslair] unless score #wp4 af_bt matches 1 if entity @a[distance=..34] run function aetherfall:skyfall/wp4
execute if entity @s[tag=af_frostlair] unless score #wp5 af_bt matches 1 if entity @a[distance=..34] run function aetherfall:skyfall/wp5
execute unless score @s af_wait matches 0.. run scoreboard players set @s af_wait 0
execute if entity @s[tag=!afBusy] if score #now af_wait >= @s af_wait if entity @a[distance=..12,gamemode=!spectator] run function aetherfall:world/lair_wake
execute if entity @s[tag=afBusy] unless entity @e[type=#aetherfall:boss_base,tag=afBoss,tag=!afB0,distance=..96] run function aetherfall:world/lair_done
