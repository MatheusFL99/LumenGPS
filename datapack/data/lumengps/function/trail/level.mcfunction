execute if block ~ ~ ~ #minecraft:climbable run return run function lumengps:trail/offer
execute unless block ~ ~ ~ #lumengps:open run return run function lumengps:trail/offer
execute unless block ~ ~-1 ~ #lumengps:unsafe run return run function lumengps:trail/offer
execute positioned ~ ~-1 ~ if function lumengps:trail/fluid run return run function lumengps:trail/offer
# Require a landing surface; do not project a walking route across a cliff.
execute unless block ~ ~-1 ~ #lumengps:open run return 0
execute unless block ~ ~-2 ~ #lumengps:unsafe run return run function lumengps:trail/down_one
execute unless block ~ ~-2 ~ #lumengps:open run return 0
execute if block ~ ~-3 ~ #lumengps:unsafe run return 0
scoreboard players remove #tr.y lg.tmp 2
scoreboard players add #tr.g lg.tmp 2
function lumengps:trail/offer
scoreboard players remove #tr.g lg.tmp 2
scoreboard players add #tr.y lg.tmp 2
