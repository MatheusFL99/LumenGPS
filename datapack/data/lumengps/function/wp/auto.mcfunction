$execute if data storage lumengps:io user.points[{slot:$(slot)}] if data storage lumengps:db global.points[{slot:$(slot)}] run return run function lumengps:wp/choose with storage lumengps:io query
data modify storage lumengps:io query.scope set value 1
$execute unless data storage lumengps:io user.points[{slot:$(slot)}] run data modify storage lumengps:io query.scope set value 2
function lumengps:wp/lookup with storage lumengps:io query
