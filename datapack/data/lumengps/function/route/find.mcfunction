data remove storage lumengps:io target
execute as @a[distance=0..] if score @s lg.id = #slot lg.tmp run function lumengps:route/capture
execute if data storage lumengps:io target run return 1
return 0
