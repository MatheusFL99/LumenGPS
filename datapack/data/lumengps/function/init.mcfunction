scoreboard players add #next lg.id 1
scoreboard players operation @s lg.id = #next lg.id
scoreboard players operation @s lg.phase = @s lg.id
scoreboard players operation @s lg.phase %= #ten lg.tmp
