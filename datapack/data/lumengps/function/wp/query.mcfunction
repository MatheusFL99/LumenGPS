# Bind only server-controlled integers to macro arguments.
execute store result storage lumengps:io query.slot int 1 run scoreboard players get #slot lg.tmp
execute store result storage lumengps:io query.scope int 1 run scoreboard players get #scope lg.tmp
function lumengps:wp/lookup with storage lumengps:io query
