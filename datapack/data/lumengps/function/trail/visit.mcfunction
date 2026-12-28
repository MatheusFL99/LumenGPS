$execute unless data storage lumengps:trail work.seen{p$(x)_$(y)_$(z):$(g)} run return run function lumengps:trail/next
scoreboard players add #tr.i lg.tmp 1
data modify storage lumengps:trail work.path append from storage lumengps:trail work.node
$execute if score #tr.best lg.tmp matches $(h).. run data modify storage lumengps:trail work.best set from storage lumengps:trail work.node
$execute if score #tr.best lg.tmp matches $(h).. run scoreboard players set #tr.best lg.tmp $(h)
execute if score #tr.best lg.tmp matches 0 run return 1
execute if score #tr.i lg.tmp matches 19.. run return 1
$scoreboard players set #tr.x lg.tmp $(x)
$scoreboard players set #tr.y lg.tmp $(y)
$scoreboard players set #tr.z lg.tmp $(z)
$scoreboard players set #tr.g lg.tmp $(g)
scoreboard players add #tr.g lg.tmp 1
# A bridge belongs to a path, never to unrelated candidates in the queue.
data remove storage lumengps:trail work.c.bridge
execute if data storage lumengps:trail work.node.bridge run data modify storage lumengps:trail work.c.bridge set from storage lumengps:trail work.node.bridge
$execute positioned $(x) $(y) $(z) run function lumengps:trail/expand
function lumengps:trail/next
