# Prefer level movement; only step up with headroom at the departure cell.
execute if score #tr.flight lg.tmp matches 1 if function lumengps:trail/clear run return run function lumengps:trail/offer
execute if score #tr.flight lg.tmp matches 1 run return 0
execute if function lumengps:trail/clear run return run function lumengps:trail/level
execute unless score #tr.jump lg.tmp matches 1 run return 0
execute if block ~ ~ ~ #lumengps:unsafe run return 0
execute positioned ~ ~1 ~ unless function lumengps:trail/clear run return 0
scoreboard players add #tr.y lg.tmp 1
scoreboard players add #tr.g lg.tmp 1
function lumengps:trail/offer
scoreboard players remove #tr.g lg.tmp 1
scoreboard players remove #tr.y lg.tmp 1
