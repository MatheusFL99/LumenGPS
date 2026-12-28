scoreboard players operation #br.x lg.tmp = #tr.x lg.tmp
scoreboard players operation #br.z lg.tmp = #tr.z lg.tmp
scoreboard players operation #br.g lg.tmp = #tr.g lg.tmp
# Initial construction cost discourages a bridge for a one-cell detour.
scoreboard players add #tr.g lg.tmp 6
$scoreboard players set #br.dx lg.tmp $(dx)
$scoreboard players set #br.dz lg.tmp $(dz)
scoreboard players set #br.length lg.tmp 0
$function lumengps:bridge/scan {dx:$(dx),dz:$(dz)}
data remove storage lumengps:trail work.c.bridge
scoreboard players operation #tr.x lg.tmp = #br.x lg.tmp
scoreboard players operation #tr.z lg.tmp = #br.z lg.tmp
scoreboard players operation #tr.g lg.tmp = #br.g lg.tmp
