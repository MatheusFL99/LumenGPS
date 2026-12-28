$execute positioned $(x) $(y) $(z) positioned ~ ~-0.5 ~ if entity @s[distance=..8] run scoreboard players set #br.shown lg.tmp $(length)
# Remember the landing after the last placement disappears from the next search.
execute if score #br.shown lg.tmp matches 1.. if data storage lumengps:trail work.best.bridge.landing unless data storage lumengps:io user.route.via run data modify storage lumengps:io user.route.landing set from storage lumengps:trail work.best.bridge.landing
$execute if data storage lumengps:trail work.best.bridge{kind:"pillar"} positioned $(x) $(y) $(z) positioned ~ ~-1 ~ if entity @s[distance=..0.5] run scoreboard players set #br.jump lg.tmp 1
$execute if score #br.jump lg.tmp matches 1 positioned $(x) $(y) $(z) positioned ~ ~-1 ~ align xyz run return run function lumengps:bridge/footprint
$execute if score #br.shown lg.tmp matches 1.. positioned $(x) $(y) $(z) positioned ~ ~-1 ~ align xyz run function lumengps:bridge/outline
