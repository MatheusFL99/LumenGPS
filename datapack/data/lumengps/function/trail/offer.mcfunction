# Fold the candidate's coordinates into one integer-only macro argument.
execute store result storage lumengps:trail work.c.x int 1 run scoreboard players get #tr.x lg.tmp
execute store result storage lumengps:trail work.c.y int 1 run scoreboard players get #tr.y lg.tmp
execute store result storage lumengps:trail work.c.z int 1 run scoreboard players get #tr.z lg.tmp
function lumengps:trail/relax with storage lumengps:trail work.c
