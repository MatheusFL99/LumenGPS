tellraw @s {text:"GPS • Pessoais",color:"aqua"}
scoreboard players set #wp.scope lg.tmp 1
execute store result score #wp.size lg.tmp run data get storage lumengps:io user.points
function lumengps:wp/page
