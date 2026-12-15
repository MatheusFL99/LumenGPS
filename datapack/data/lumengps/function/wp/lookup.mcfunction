# Input: {slot,scope}. The route owner also uses this to detect deleted or changed destinations.
data remove storage lumengps:io found
$scoreboard players set #wp.scope lg.tmp $(scope)
$execute if score #wp.scope lg.tmp matches 1 run data modify storage lumengps:io found set from storage lumengps:io user.points[{slot:$(slot)}]
$execute if score #wp.scope lg.tmp matches 2 run data modify storage lumengps:io found set from storage lumengps:db global.points[{slot:$(slot)}]
$execute if data storage lumengps:io found run data modify storage lumengps:io found.scope set value $(scope)
