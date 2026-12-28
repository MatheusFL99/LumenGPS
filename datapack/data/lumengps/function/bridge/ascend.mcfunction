# One edge to the landing. Save only the first actual placement for this render.
# Costs include the jumps and a penalty for placing blocks. A short detour should
# be visited first, and a supported step should win over jumping in place.
scoreboard players operation #br.x lg.tmp = #tr.x lg.tmp
scoreboard players operation #br.z lg.tmp = #tr.z lg.tmp
scoreboard players operation #br.y lg.tmp = #tr.y lg.tmp
scoreboard players operation #br.g lg.tmp = #tr.g lg.tmp
$scoreboard players set #br.dx lg.tmp $(dx)
$scoreboard players set #br.dz lg.tmp $(dz)
$scoreboard players set #br.run lg.tmp $(run)
$data modify storage lumengps:trail work.c.bridge set value {kind:"$(kind)",length:$(length)}
execute unless score #br.run lg.tmp matches 1 run scoreboard players operation #tr.x lg.tmp += #br.dx lg.tmp
execute unless score #br.run lg.tmp matches 1 run scoreboard players operation #tr.z lg.tmp += #br.dz lg.tmp
execute store result storage lumengps:trail work.c.bridge.x int 1 run scoreboard players get #tr.x lg.tmp
execute store result storage lumengps:trail work.c.bridge.z int 1 run scoreboard players get #tr.z lg.tmp
$execute store result storage lumengps:trail work.c.bridge.y int 1 run scoreboard players add #tr.y lg.tmp $(bottom)
scoreboard players operation #br.dx lg.tmp *= #br.run lg.tmp
scoreboard players operation #br.dz lg.tmp *= #br.run lg.tmp
scoreboard players operation #tr.x lg.tmp = #br.x lg.tmp
scoreboard players operation #tr.z lg.tmp = #br.z lg.tmp
scoreboard players operation #tr.y lg.tmp = #br.y lg.tmp
scoreboard players operation #tr.x lg.tmp += #br.dx lg.tmp
scoreboard players operation #tr.z lg.tmp += #br.dz lg.tmp
$scoreboard players add #tr.y lg.tmp $(rise)
execute store result storage lumengps:trail work.c.bridge.landing int 1 run scoreboard players get #tr.y lg.tmp
$scoreboard players add #tr.g lg.tmp $(cost)
function lumengps:trail/offer
data remove storage lumengps:trail work.c.bridge
scoreboard players operation #tr.x lg.tmp = #br.x lg.tmp
scoreboard players operation #tr.z lg.tmp = #br.z lg.tmp
scoreboard players operation #tr.y lg.tmp = #br.y lg.tmp
scoreboard players operation #tr.g lg.tmp = #br.g lg.tmp
