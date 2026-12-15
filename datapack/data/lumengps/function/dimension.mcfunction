# Vanilla dimensions are also available to non-player test executors.
data remove storage lumengps:io here
execute if dimension minecraft:overworld run data modify storage lumengps:io here set value "minecraft:overworld"
execute if dimension minecraft:the_nether run data modify storage lumengps:io here set value "minecraft:the_nether"
execute if dimension minecraft:the_end run data modify storage lumengps:io here set value "minecraft:the_end"
execute unless data storage lumengps:io here run data modify storage lumengps:io here set from entity @s Dimension
