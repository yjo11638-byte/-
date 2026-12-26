execute if score @s af_age matches 1 run data merge entity @s {start_interpolation:0,interpolation_duration:15,transformation:{translation:[0f,0.000f,0f],left_rotation:[0f,0f,0.0000f,1.0000f],scale:[2.600f,2.600f,2.600f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 17 run data merge entity @s {start_interpolation:0,interpolation_duration:4,transformation:{translation:[0f,0.000f,0f],left_rotation:[0f,0f,0.0000f,1.0000f],scale:[0.010f,0.010f,0.010f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 22 run kill @s
