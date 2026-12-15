execute store result storage lumengps:io pager.index int 1 run scoreboard players get #wp.index lg.tmp
function lumengps:wp/fetch with storage lumengps:io pager
scoreboard players add #wp.index lg.tmp 1
execute if score #wp.index lg.tmp < #wp.size lg.tmp if score #wp.index lg.tmp < #wp.end lg.tmp run function lumengps:wp/row
