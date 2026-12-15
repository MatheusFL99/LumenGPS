scoreboard players add #tr.y lg.tmp 1
execute positioned ~ ~1 ~ if function lumengps:trail/clear run function lumengps:trail/offer
scoreboard players remove #tr.y lg.tmp 2
execute positioned ~ ~-1 ~ if function lumengps:trail/clear run function lumengps:trail/offer
scoreboard players add #tr.y lg.tmp 1
