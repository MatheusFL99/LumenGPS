# Capture the command position without moving the player.
summon minecraft:marker ~ ~ ~ {Tags:["lg.scan"]}
data modify storage lumengps:io candidate set from storage lumengps:io estimate
scoreboard players set #radius lg.tmp 0
execute store result score #delta lg.tmp store result storage lumengps:io candidate.x int 1 run data get entity @e[type=minecraft:marker,tag=lg.scan,limit=1,sort=nearest] Pos[0]
execute store result score #pos lg.tmp run data get entity @s Pos[0]
scoreboard players operation #delta lg.tmp -= #pos lg.tmp
scoreboard players operation #delta lg.tmp *= #delta lg.tmp
scoreboard players operation #radius lg.tmp += #delta lg.tmp
execute store result score #delta lg.tmp store result storage lumengps:io candidate.y int 1 run data get entity @e[type=minecraft:marker,tag=lg.scan,limit=1,sort=nearest] Pos[1]
execute store result score #pos lg.tmp run data get entity @s Pos[1]
scoreboard players operation #delta lg.tmp -= #pos lg.tmp
scoreboard players operation #delta lg.tmp *= #delta lg.tmp
scoreboard players operation #radius lg.tmp += #delta lg.tmp
execute store result score #delta lg.tmp store result storage lumengps:io candidate.z int 1 run data get entity @e[type=minecraft:marker,tag=lg.scan,limit=1,sort=nearest] Pos[2]
execute store result score #pos lg.tmp run data get entity @s Pos[2]
scoreboard players operation #delta lg.tmp -= #pos lg.tmp
scoreboard players operation #delta lg.tmp *= #delta lg.tmp
scoreboard players operation #radius lg.tmp += #delta lg.tmp
kill @e[type=minecraft:marker,tag=lg.scan,limit=1,sort=nearest]
execute if score #radius lg.tmp >= #nearest lg.tmp run return 0
scoreboard players operation #nearest lg.tmp = #radius lg.tmp
data modify storage lumengps:io user.route.portal set from storage lumengps:io candidate
