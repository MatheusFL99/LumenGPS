# At the cell beside the player. A pillar must have a usable lateral exit.
$execute if score #br.pillar lg.tmp matches 1.. if block ~ ~1 ~ #lumengps:bridge_support if block ~ ~2 ~ #minecraft:air if block ~ ~3 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"pillar",length:1,run:1,rise:2,bottom:1,cost:14}
$execute if score #br.pillar lg.tmp matches 2.. if block ~ ~2 ~ #lumengps:bridge_support if block ~ ~3 ~ #minecraft:air if block ~ ~4 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"pillar",length:2,run:1,rise:3,bottom:1,cost:16}
$execute if score #br.pillar lg.tmp matches 3.. if block ~ ~3 ~ #lumengps:bridge_support if block ~ ~4 ~ #minecraft:air if block ~ ~5 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"pillar",length:3,run:1,rise:4,bottom:1,cost:17}
$execute if score #br.pillar lg.tmp matches 4.. if block ~ ~4 ~ #lumengps:bridge_support if block ~ ~5 ~ #minecraft:air if block ~ ~6 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"pillar",length:4,run:1,rise:5,bottom:1,cost:19}
# Standing on the first step must leave enough headroom to jump again.
execute unless block ~ ~ ~ #minecraft:air run return 0
execute unless block ~ ~1 ~ #minecraft:air run return 0
execute unless block ~ ~2 ~ #minecraft:air run return 0
execute unless block ~ ~3 ~ #minecraft:air run return 0
execute unless block ~ ~4 ~ #minecraft:air run return 0
$execute if block ~ ~-1 ~ #lumengps:bridge_support positioned ~$(dx) ~ ~$(dz) if loaded ~ ~ ~ run function lumengps:bridge/step {dx:$(dx),dz:$(dz)}
# After building the first step, start the next column at ground level.
$execute if score #br.blocks lg.tmp matches 2.. if block ~ ~-1 ~ #minecraft:air if block ~ ~-2 ~ #lumengps:bridge_support positioned ~$(dx) ~ ~$(dz) if loaded ~ ~ ~ if block ~ ~1 ~ #lumengps:bridge_support if block ~ ~2 ~ #minecraft:air if block ~ ~3 ~ #minecraft:air run function lumengps:bridge/ascend {dx:$(dx),dz:$(dz),kind:"step",length:2,run:2,rise:2,bottom:0,cost:14}
