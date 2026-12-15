data remove storage lumengps:io request
execute unless data storage lumengps:io user.pending.before.scope run return run function lumengps:wp/expired
execute unless data storage lumengps:io user.pending.id run return run function lumengps:wp/expired
execute unless score #admin lg.tmp matches 1 run scoreboard players operation #confirm lg.tmp = @s gps.confirm
execute store result score #wp.expected lg.tmp run data get storage lumengps:io user.pending.id
execute unless score #wp.expected lg.tmp matches 1.. run return run function lumengps:wp/expired
execute unless score #confirm lg.tmp = #wp.expected lg.tmp run return run function lumengps:wp/expired
execute if data storage lumengps:io user.pending.before{scope:2} unless score #admin lg.tmp matches 1 run return run function lumengps:wp/expired
data modify storage lumengps:io request set from storage lumengps:io user.pending
data remove storage lumengps:io user.pending
function lumengps:wp/lookup with storage lumengps:io request.before
execute unless data storage lumengps:io found run return run function lumengps:wp/expired
# A successful set means the original has changed since this confirmation was issued.
execute store success score #wp.changed lg.tmp run data modify storage lumengps:io request.before set from storage lumengps:io found
execute if score #wp.changed lg.tmp matches 1 run return run function lumengps:wp/expired
execute if data storage lumengps:io request{action:"delete"} run return run function lumengps:wp/delete with storage lumengps:io found
data modify storage lumengps:io point set from storage lumengps:io request.point
function lumengps:wp/save with storage lumengps:io found
