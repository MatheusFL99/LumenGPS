scoreboard players operation #next lg.tmp = #square lg.tmp
scoreboard players operation #next lg.tmp /= #dist lg.tmp
scoreboard players operation #next lg.tmp += #dist lg.tmp
scoreboard players operation #next lg.tmp /= #two lg.tmp
execute if score #next lg.tmp >= #dist lg.tmp run return 0
scoreboard players operation #dist lg.tmp = #next lg.tmp
function lumengps:route/sqrt
