# Read at most eight rows per scope, without copying or recursively walking previous pages.
scoreboard players set #wp.page lg.tmp 1
execute if score @s gps.list matches 1..1250 run scoreboard players operation #wp.page lg.tmp = @s gps.list
execute if score #scope lg.tmp matches 2 if score @s gps.servers matches 1..1250 run scoreboard players operation #wp.page lg.tmp = @s gps.servers
scoreboard players operation #wp.first lg.tmp = #wp.page lg.tmp
scoreboard players remove #wp.first lg.tmp 1
scoreboard players operation #wp.first lg.tmp *= #eight lg.tmp
scoreboard players operation #wp.end lg.tmp = #wp.first lg.tmp
scoreboard players add #wp.end lg.tmp 8
scoreboard players set #wp.more lg.tmp 0
data modify storage lumengps:io pager set value {command:"list"}
execute if score #scope lg.tmp matches 2 run data modify storage lumengps:io pager.command set value "servers"
execute unless score #scope lg.tmp matches 2 run function lumengps:wp/personal
tellraw @s {text:"GPS • Servidor",color:"light_purple"}
scoreboard players set #wp.scope lg.tmp 2
execute store result score #wp.size lg.tmp run data get storage lumengps:db global.points
function lumengps:wp/page
execute store result storage lumengps:io pager.prev int 1 run scoreboard players remove #wp.page lg.tmp 1
execute store result storage lumengps:io pager.next int 1 run scoreboard players add #wp.page lg.tmp 2
scoreboard players remove #wp.page lg.tmp 1
function lumengps:wp/links with storage lumengps:io pager
