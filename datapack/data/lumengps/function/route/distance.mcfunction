execute unless score #dx lg.tmp matches -26000..26000 run return run function lumengps:route/scale
execute unless score #dy lg.tmp matches -26000..26000 run return run function lumengps:route/scale
execute unless score #dz lg.tmp matches -26000..26000 run return run function lumengps:route/scale
scoreboard players set #square lg.tmp 0
scoreboard players operation #dx lg.tmp *= #dx lg.tmp
scoreboard players operation #square lg.tmp += #dx lg.tmp
scoreboard players operation #dy lg.tmp *= #dy lg.tmp
scoreboard players operation #square lg.tmp += #dy lg.tmp
scoreboard players operation #dz lg.tmp *= #dz lg.tmp
scoreboard players operation #square lg.tmp += #dz lg.tmp
scoreboard players set #dist lg.tmp 0
execute if score #square lg.tmp matches 0 run return 0
scoreboard players set #dist lg.tmp 46340
function lumengps:route/sqrt
scoreboard players operation #dist lg.tmp *= #factor lg.tmp
