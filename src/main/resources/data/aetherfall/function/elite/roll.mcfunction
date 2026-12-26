tag @s add afSeen
execute if entity @s[nbt={PersistenceRequired:1b},tag=!afDun] run tag @s add afMinion
execute if entity @s[tag=!afBoss,tag=!afMinion] if predicate aetherfall:elite run function aetherfall:elite/make
