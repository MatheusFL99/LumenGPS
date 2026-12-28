# The execution position is the current cell. Never probe unloaded chunks.
scoreboard players set #tr.jump lg.tmp 0
execute if block ~ ~2 ~ #lumengps:open run scoreboard players set #tr.jump lg.tmp 1
scoreboard players add #tr.x lg.tmp 1
execute positioned ~1 ~ ~ if loaded ~ ~ ~ run function lumengps:trail/neighbor
scoreboard players remove #tr.x lg.tmp 1
scoreboard players add #tr.z lg.tmp 1
execute positioned ~ ~ ~1 if loaded ~ ~ ~ run function lumengps:trail/neighbor
scoreboard players remove #tr.z lg.tmp 1
scoreboard players remove #tr.x lg.tmp 1
execute positioned ~-1 ~ ~ if loaded ~ ~ ~ run function lumengps:trail/neighbor
scoreboard players add #tr.x lg.tmp 1
scoreboard players remove #tr.z lg.tmp 1
execute positioned ~ ~ ~-1 if loaded ~ ~ ~ run function lumengps:trail/neighbor
scoreboard players add #tr.z lg.tmp 1
execute if score #br.blocks lg.tmp matches 1.. unless data storage lumengps:trail work.node.bridge if block ~ ~-1 ~ #lumengps:bridge_support run function lumengps:bridge/check
execute if score #tr.flight lg.tmp matches 1 run return run function lumengps:trail/vertical
execute if block ~ ~ ~ #minecraft:climbable run return run function lumengps:trail/vertical
execute if block ~ ~ ~ minecraft:water if score #allowWater lg.cfg matches 1 run return run function lumengps:trail/vertical
execute if block ~ ~ ~ minecraft:lava if score #allowLava lg.cfg matches 1 run function lumengps:trail/vertical
