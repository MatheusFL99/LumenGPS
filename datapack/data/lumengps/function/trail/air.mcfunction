# The offset distinguishes unverified guidance from the terrain-following path.
execute positioned ~ ~1 ~ run function lumengps:trail/particle with storage lumengps:trail work
scoreboard players remove #tr.air lg.tmp 1
execute if score #tr.air lg.tmp matches 1.. positioned ^ ^ ^1 run function lumengps:trail/air
