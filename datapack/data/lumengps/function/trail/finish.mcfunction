# For a partial route, continue from its best endpoint with an elevated bearing.
scoreboard players operation #tr.air lg.tmp = #tr.best lg.tmp
scoreboard players operation #tr.air lg.tmp /= #tr.two lg.tmp
execute if score #tr.air lg.tmp matches 17.. run scoreboard players set #tr.air lg.tmp 16
$execute if score #tr.air lg.tmp matches 1.. positioned $(x) $(y) $(z) positioned ~ ~1 ~ run function lumengps:trail/bearing with storage lumengps:trail work.goal
function lumengps:trail/draw with storage lumengps:trail work.best
