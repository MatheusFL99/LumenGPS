execute if score #br.jump lg.tmp matches 1 run return run title @s actionbar {text:"Pule e coloque o bloco sob os pés",color:"aqua"}
# Scale before squaring so even opposite world edges fit signed scores.
scoreboard players set #factor lg.tmp 1
execute store result score #dx lg.tmp run data get storage lumengps:io target.x
execute store result score #pos lg.tmp run data get entity @s Pos[0]
scoreboard players operation #dx lg.tmp -= #pos lg.tmp
execute store result score #dy lg.tmp run data get storage lumengps:io target.y
execute store result score #pos lg.tmp run data get entity @s Pos[1]
scoreboard players operation #dy lg.tmp -= #pos lg.tmp
execute store result score #dz lg.tmp run data get storage lumengps:io target.z
execute store result score #pos lg.tmp run data get entity @s Pos[2]
scoreboard players operation #dz lg.tmp -= #pos lg.tmp
function lumengps:route/distance
data modify storage lumengps:io label set value "Destino"
execute if data storage lumengps:io target.name run data modify storage lumengps:io label set from storage lumengps:io target.name
execute if data storage lumengps:io user.route.via run data modify storage lumengps:io label set value "Estimativa 8:1"
execute if data storage lumengps:io user.route.portal run data modify storage lumengps:io label set value "Portal"
title @s actionbar [{text:"GPS • ",color:"gold"},{nbt:"label",storage:"lumengps:io"},{text:" "},{nbt:"target.slot",storage:"lumengps:io"},{text:" • "},{score:{name:"#dist",objective:"lg.tmp"},color:"aqua"},{text:" m"}]
