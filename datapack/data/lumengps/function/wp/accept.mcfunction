execute unless score #slot lg.tmp matches 1.. run return run function lumengps:wp/expired
execute store result storage lumengps:io share.id int 1 run scoreboard players get #slot lg.tmp
function lumengps:wp/import with storage lumengps:io share
