# Count possible jumps in place including the last jump to a solid landing.
scoreboard players set #br.pillar lg.tmp 0
execute if block ~ ~4 ~ #minecraft:air run scoreboard players set #br.pillar lg.tmp 1
execute if score #br.pillar lg.tmp matches 1 if block ~ ~5 ~ #minecraft:air run scoreboard players set #br.pillar lg.tmp 2
execute if score #br.pillar lg.tmp matches 2 if block ~ ~6 ~ #minecraft:air run scoreboard players set #br.pillar lg.tmp 3
execute if score #br.pillar lg.tmp matches 3 if block ~ ~7 ~ #minecraft:air run scoreboard players set #br.pillar lg.tmp 4
scoreboard players operation #br.pillar lg.tmp < #br.blocks lg.tmp
execute positioned ~1 ~ ~ if loaded ~ ~ ~ run function lumengps:bridge/direction {dx:1,dz:0}
execute positioned ~-1 ~ ~ if loaded ~ ~ ~ run function lumengps:bridge/direction {dx:-1,dz:0}
execute positioned ~ ~ ~1 if loaded ~ ~ ~ run function lumengps:bridge/direction {dx:0,dz:1}
execute positioned ~ ~ ~-1 if loaded ~ ~ ~ run function lumengps:bridge/direction {dx:0,dz:-1}
