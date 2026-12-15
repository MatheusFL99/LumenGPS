execute unless score #enableDimensionAssist lg.cfg matches 1 run return 0
scoreboard players set #scale lg.tmp 0
execute if dimension minecraft:overworld if data storage lumengps:io target{dim:"minecraft:the_nether"} run scoreboard players set #scale lg.tmp 8
execute if dimension minecraft:the_nether if data storage lumengps:io target{dim:"minecraft:overworld"} run scoreboard players set #scale lg.tmp -8
execute if score #scale lg.tmp matches 0 run return 0
data modify storage lumengps:io estimate set from storage lumengps:io target
function lumengps:dimension
data modify storage lumengps:io estimate.dim set from storage lumengps:io here
execute store result storage lumengps:io estimate.y int 1 run data get entity @s Pos[1]
execute store result score #axis lg.tmp run data get storage lumengps:io target.x
execute if score #scale lg.tmp matches 8 run scoreboard players operation #axis lg.tmp *= #eight lg.tmp
execute if score #scale lg.tmp matches -8 run scoreboard players operation #axis lg.tmp /= #eight lg.tmp
execute unless score #axis lg.tmp matches -29999984..29999984 run return 0
execute store result storage lumengps:io estimate.x int 1 run scoreboard players get #axis lg.tmp
execute store result score #axis lg.tmp run data get storage lumengps:io target.z
execute if score #scale lg.tmp matches 8 run scoreboard players operation #axis lg.tmp *= #eight lg.tmp
execute if score #scale lg.tmp matches -8 run scoreboard players operation #axis lg.tmp /= #eight lg.tmp
execute unless score #axis lg.tmp matches -29999984..29999984 run return 0
execute store result storage lumengps:io estimate.z int 1 run scoreboard players get #axis lg.tmp
return 1
