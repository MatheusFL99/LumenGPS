$execute unless data storage lumengps:db shares[{id:$(id)}] run return run function lumengps:wp/expired
$data modify storage lumengps:io point set from storage lumengps:db shares[{id:$(id)}].point
execute store result score #slot lg.tmp run data get storage lumengps:io point.slot
# Never replace a recipient's own automatic death waypoint.
execute if score #slot lg.tmp matches 0 run scoreboard players set #slot lg.tmp 9999
scoreboard players set #scope lg.tmp 1
function lumengps:wp/add
