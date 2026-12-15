# Bound both expansions and bucket scans, even with stale entries or an empty frontier.
execute unless score #tr.open lg.tmp matches 1.. run return 0
execute if score #tr.i lg.tmp matches 19.. run return 0
execute if score #tr.pops lg.tmp matches 72.. run return 0
scoreboard players add #tr.pops lg.tmp 1
execute store result storage lumengps:trail work.min int 1 run scoreboard players get #tr.min lg.tmp
function lumengps:trail/pop with storage lumengps:trail work
