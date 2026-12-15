# Keep the lowest g for each cell. Older queue entries are skipped at pop.
$execute if data storage lumengps:trail work.seen.p$(x)_$(y)_$(z) store result score #tr.old lg.tmp run data get storage lumengps:trail work.seen.p$(x)_$(y)_$(z)
$execute if data storage lumengps:trail work.seen.p$(x)_$(y)_$(z) if score #tr.old lg.tmp <= #tr.g lg.tmp run return 0
$execute store result storage lumengps:trail work.seen.p$(x)_$(y)_$(z) int 1 run scoreboard players get #tr.g lg.tmp
# Weighted A*: f = g + 2 * (Manhattan + max(dx,dz)), favoring diagonal progress.
scoreboard players operation #tr.dx lg.tmp = #tr.tx lg.tmp
scoreboard players operation #tr.dx lg.tmp -= #tr.x lg.tmp
execute if score #tr.dx lg.tmp matches ..-1 run scoreboard players operation #tr.dx lg.tmp *= #tr.neg lg.tmp
scoreboard players operation #tr.dy lg.tmp = #tr.ty lg.tmp
scoreboard players operation #tr.dy lg.tmp -= #tr.y lg.tmp
execute if score #tr.dy lg.tmp matches ..-1 run scoreboard players operation #tr.dy lg.tmp *= #tr.neg lg.tmp
scoreboard players operation #tr.dz lg.tmp = #tr.tz lg.tmp
scoreboard players operation #tr.dz lg.tmp -= #tr.z lg.tmp
execute if score #tr.dz lg.tmp matches ..-1 run scoreboard players operation #tr.dz lg.tmp *= #tr.neg lg.tmp
scoreboard players operation #tr.h lg.tmp = #tr.dx lg.tmp
scoreboard players operation #tr.h lg.tmp > #tr.dz lg.tmp
scoreboard players operation #tr.h lg.tmp += #tr.dx lg.tmp
scoreboard players operation #tr.h lg.tmp += #tr.dy lg.tmp
scoreboard players operation #tr.h lg.tmp += #tr.dz lg.tmp
scoreboard players operation #tr.f lg.tmp = #tr.h lg.tmp
scoreboard players operation #tr.f lg.tmp *= #tr.two lg.tmp
scoreboard players operation #tr.f lg.tmp += #tr.g lg.tmp
scoreboard players operation #tr.min lg.tmp < #tr.f lg.tmp
execute store result storage lumengps:trail work.c.f int 1 run scoreboard players get #tr.f lg.tmp
execute store result storage lumengps:trail work.c.g int 1 run scoreboard players get #tr.g lg.tmp
execute store result storage lumengps:trail work.c.h int 1 run scoreboard players get #tr.h lg.tmp
execute store result storage lumengps:trail work.c.parent int 1 run scoreboard players get #tr.i lg.tmp
function lumengps:trail/enqueue with storage lumengps:trail work.c
