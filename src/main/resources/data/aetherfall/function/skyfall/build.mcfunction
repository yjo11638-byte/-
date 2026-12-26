execute in aetherfall:skyfall if loaded -35 260 -35 if loaded 35 260 35 if loaded -35 260 35 if loaded 35 260 -35 if loaded 0 260 0 run function aetherfall:skyfall/place
execute unless score #hub af_bt matches 1 run schedule function aetherfall:skyfall/build 20t replace
