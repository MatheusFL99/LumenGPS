# At the second cell. Either land here or build a supported column of two blocks.
$execute if block ~ ~1 ~ #lumengps:bridge_support if block ~ ~2 ~ #minecraft:air if block ~ ~3 ~ #minecraft:air run return run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"step",length:1,run:2,rise:2,bottom:1,cost:13}
execute unless score #br.blocks lg.tmp matches 3.. run return 0
execute unless block ~ ~-1 ~ #lumengps:bridge_support run return 0
execute unless block ~ ~ ~ #minecraft:air run return 0
execute unless block ~ ~1 ~ #minecraft:air run return 0
execute unless block ~ ~2 ~ #minecraft:air run return 0
execute unless block ~ ~3 ~ #minecraft:air run return 0
execute unless block ~ ~4 ~ #minecraft:air run return 0
execute unless block ~ ~5 ~ #minecraft:air run return 0
$execute positioned ~$(dx) ~ ~$(dz) if loaded ~ ~ ~ if block ~ ~2 ~ #lumengps:bridge_support if block ~ ~3 ~ #minecraft:air if block ~ ~4 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"stairs",length:3,run:3,rise:3,bottom:1,cost:16}
