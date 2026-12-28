# Queue the far bank as a single edge, never a candidate ending over empty space.
execute unless block ~ ~ ~ #minecraft:air run return 0
execute unless block ~ ~1 ~ #minecraft:air run return 0
scoreboard players operation #tr.x lg.tmp += #br.dx lg.tmp
scoreboard players operation #tr.z lg.tmp += #br.dz lg.tmp
execute if block ~ ~-1 ~ #lumengps:bridge_support run return run function lumengps:trail/offer
execute unless block ~ ~-1 ~ #minecraft:air run return 0
execute if score #br.length lg.tmp >= #br.blocks lg.tmp run return 0
execute if score #br.length lg.tmp matches 0 store result storage lumengps:trail work.c.bridge.x int 1 run scoreboard players get #tr.x lg.tmp
execute if score #br.length lg.tmp matches 0 store result storage lumengps:trail work.c.bridge.y int 1 run scoreboard players get #tr.y lg.tmp
execute if score #br.length lg.tmp matches 0 store result storage lumengps:trail work.c.bridge.z int 1 run scoreboard players get #tr.z lg.tmp
execute store result storage lumengps:trail work.c.bridge.length int 1 run scoreboard players add #br.length lg.tmp 1
# A step costs one. Placement costs five, more than the maximum heuristic gain (four).
scoreboard players add #tr.g lg.tmp 6
$execute positioned ~$(dx) ~ ~$(dz) if loaded ~ ~ ~ run function lumengps:bridge/scan {dx:$(dx),dz:$(dz)}
