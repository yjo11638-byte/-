execute if score @s af_age matches 1 run data merge entity @s {start_interpolation:0,interpolation_duration:5,transformation:{translation:[0f,0.000f,0f],left_rotation:[0f,0f,1.0000f,0.0000f],scale:[1.500f,1.500f,1.500f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 7 run data merge entity @s {start_interpolation:0,interpolation_duration:4,transformation:{translation:[0f,0.000f,0f],left_rotation:[0f,0f,1.0000f,0.0000f],scale:[0.010f,0.010f,0.010f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 12 run kill @s
