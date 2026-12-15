$execute unless data storage lumengps:trail work.open.f$(min)[0] run return run function lumengps:trail/skip
$data modify storage lumengps:trail work.node set from storage lumengps:trail work.open.f$(min)[0]
$data remove storage lumengps:trail work.open.f$(min)[0]
scoreboard players remove #tr.open lg.tmp 1
function lumengps:trail/visit with storage lumengps:trail work.node
