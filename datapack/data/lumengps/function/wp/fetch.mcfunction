$execute if score #wp.scope lg.tmp matches 1 run data modify storage lumengps:io row set from storage lumengps:io user.points[$(index)]
$execute if score #wp.scope lg.tmp matches 2 run data modify storage lumengps:io row set from storage lumengps:db global.points[$(index)]
data modify storage lumengps:io row.button set from storage lumengps:io row.slot
execute store result storage lumengps:io row.personal int -1 run data get storage lumengps:io row.slot
execute if data storage lumengps:io row{slot:0} run data modify storage lumengps:io row.personal set value 10000
execute if data storage lumengps:io row{slot:0} run data modify storage lumengps:io row.button set value 10000
execute if score #wp.scope lg.tmp matches 1 run function lumengps:wp/personal_row with storage lumengps:io row
execute if score #wp.scope lg.tmp matches 2 run function lumengps:wp/server_row with storage lumengps:io row
