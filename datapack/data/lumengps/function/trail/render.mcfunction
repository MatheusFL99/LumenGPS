# Run as and at one player. Scratch data never crosses an execution boundary.
data modify storage lumengps:trail work set value {open:{},seen:{},path:[],particle:"glow"}
data modify storage lumengps:trail work.goal set from storage lumengps:io target
execute if data storage lumengps:trail work.goal{style:"fire"} run data modify storage lumengps:trail work.particle set value "flame"
execute if data storage lumengps:trail work.goal{style:"soul"} run data modify storage lumengps:trail work.particle set value "soul_fire_flame"
execute if data storage lumengps:trail work.goal{style:"end"} run data modify storage lumengps:trail work.particle set value "end_rod"
execute if data storage lumengps:trail work.goal{style:"emerald"} run data modify storage lumengps:trail work.particle set value "happy_villager"
execute if score #enableLightPillar lg.cfg matches 1 run function lumengps:trail/pillar with storage lumengps:trail work.goal
execute store result score #tr.x lg.tmp run data get entity @s Pos[0] 1
execute store result score #tr.y lg.tmp run data get entity @s Pos[1] 1
execute store result score #tr.z lg.tmp run data get entity @s Pos[2] 1
execute store result score #tr.tx lg.tmp run data get storage lumengps:trail work.goal.x
execute store result score #tr.ty lg.tmp run data get storage lumengps:trail work.goal.y
execute store result score #tr.tz lg.tmp run data get storage lumengps:trail work.goal.z
scoreboard players set #tr.neg lg.tmp -1
scoreboard players set #tr.two lg.tmp 2
scoreboard players set #tr.flight lg.tmp 0
execute if data entity @s {FallFlying:1b} run scoreboard players set #tr.flight lg.tmp 1
execute if score #intelligentMode lg.cfg matches 0 run scoreboard players set #tr.flight lg.tmp 1
scoreboard players set #tr.g lg.tmp 0
scoreboard players set #tr.i lg.tmp -1
scoreboard players set #tr.min lg.tmp 2147483647
scoreboard players set #tr.best lg.tmp 2147483647
scoreboard players set #tr.open lg.tmp 0
scoreboard players set #tr.pops lg.tmp 0
function lumengps:trail/offer
function lumengps:trail/next
function lumengps:trail/finish with storage lumengps:trail work.best
data remove storage lumengps:trail work
