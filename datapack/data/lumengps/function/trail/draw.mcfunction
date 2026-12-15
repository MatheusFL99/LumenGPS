$execute positioned $(x) $(y) $(z) run function lumengps:trail/particle with storage lumengps:trail work
$scoreboard players set #tr.parent lg.tmp $(parent)
$execute if score #tr.parent lg.tmp matches 1.. run function lumengps:trail/draw with storage lumengps:trail work.path[$(parent)]
