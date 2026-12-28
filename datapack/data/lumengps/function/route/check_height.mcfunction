# Keep the route active on a different floor, including directly above or below the target.
execute store result score #height lg.tmp run data get entity @s Pos[1] 1000
execute store result score #targetY lg.tmp run data get storage lumengps:io target.y 1000
scoreboard players operation #height lg.tmp -= #targetY lg.tmp
execute unless score #height lg.tmp matches -1500..1500 run scoreboard players set #arrived lg.tmp 0
# The final jump must reach the destination floor, even when the pillar is only one block short.
execute unless data storage lumengps:io user.route.landing run return 0
execute store result score #landing lg.tmp run data get storage lumengps:io user.route.landing 1000
execute unless score #landing lg.tmp = #targetY lg.tmp run return 0
execute if score #height lg.tmp matches ..-1 run scoreboard players set #arrived lg.tmp 0
execute if block ~ ~-1 ~ #minecraft:air run scoreboard players set #arrived lg.tmp 0
