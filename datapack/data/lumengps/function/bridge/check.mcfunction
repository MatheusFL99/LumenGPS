# Only explore straight edges. The ordinary trail already offered walking neighbors.
execute unless block ~ ~ ~ #minecraft:air run return 0
execute unless block ~ ~1 ~ #minecraft:air run return 0
execute positioned ~1 ~ ~ if loaded ~ ~ ~ if block ~ ~-1 ~ #minecraft:air run function lumengps:bridge/start {dx:1,dz:0}
execute positioned ~-1 ~ ~ if loaded ~ ~ ~ if block ~ ~-1 ~ #minecraft:air run function lumengps:bridge/start {dx:-1,dz:0}
execute positioned ~ ~ ~1 if loaded ~ ~ ~ if block ~ ~-1 ~ #minecraft:air run function lumengps:bridge/start {dx:0,dz:1}
execute positioned ~ ~ ~-1 if loaded ~ ~ ~ if block ~ ~-1 ~ #minecraft:air run function lumengps:bridge/start {dx:0,dz:-1}
# A jump needs extra clearance above the player's head at takeoff.
execute if block ~ ~2 ~ #minecraft:air if block ~ ~3 ~ #minecraft:air run function lumengps:bridge/rise
