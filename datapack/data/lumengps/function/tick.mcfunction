execute unless entity @a run return 0
execute as @a unless score @s lg.id matches 1.. run function lumengps:init
execute as @a[scores={lg.left=1..}] run function lumengps:logout
execute as @a[scores={lg.dead=1..}] at @s run function lumengps:death
execute as @a[scores={gps=..-1}] at @s run function lumengps:dispatch/gps
execute as @a[scores={gps=1..}] at @s run function lumengps:dispatch/gps
execute as @a[scores={gps.add=..-1}] at @s run function lumengps:dispatch/add
execute as @a[scores={gps.add=1..}] at @s run function lumengps:dispatch/add
execute as @a[scores={gps.coords=..-1}] at @s run function lumengps:dispatch/coords
execute as @a[scores={gps.coords=1..}] at @s run function lumengps:dispatch/coords
execute as @a[scores={gps.go=..-1}] at @s run function lumengps:dispatch/go
execute as @a[scores={gps.go=1..}] at @s run function lumengps:dispatch/go
execute as @a[scores={gps.share=..-1}] at @s run function lumengps:dispatch/share
execute as @a[scores={gps.share=1..}] at @s run function lumengps:dispatch/share
execute as @a[scores={gps.remove=..-1}] at @s run function lumengps:dispatch/remove
execute as @a[scores={gps.remove=1..}] at @s run function lumengps:dispatch/remove
execute as @a[scores={gps.servergo=..-1}] at @s run function lumengps:dispatch/servergo
execute as @a[scores={gps.servergo=1..}] at @s run function lumengps:dispatch/servergo
execute as @a[scores={gps.servershare=..-1}] at @s run function lumengps:dispatch/servershare
execute as @a[scores={gps.servershare=1..}] at @s run function lumengps:dispatch/servershare
execute as @a[scores={gps.list=..-1}] at @s run function lumengps:dispatch/list
execute as @a[scores={gps.list=1..}] at @s run function lumengps:dispatch/list
execute as @a[scores={gps.servers=..-1}] at @s run function lumengps:dispatch/servers
execute as @a[scores={gps.servers=1..}] at @s run function lumengps:dispatch/servers
execute as @a[scores={gps.confirm=..-1}] at @s run function lumengps:dispatch/confirm
execute as @a[scores={gps.confirm=1..}] at @s run function lumengps:dispatch/confirm
execute as @a[scores={gps.cancel=..-1}] at @s run function lumengps:dispatch/cancel
execute as @a[scores={gps.cancel=1..}] at @s run function lumengps:dispatch/cancel
execute as @a[scores={gps.accept=..-1}] at @s run function lumengps:dispatch/accept
execute as @a[scores={gps.accept=1..}] at @s run function lumengps:dispatch/accept
execute as @a[scores={gps.follow=..-1}] at @s run function lumengps:dispatch/follow
execute as @a[scores={gps.follow=1..}] at @s run function lumengps:dispatch/follow
execute as @a[scores={gps.players=..-1}] at @s run function lumengps:dispatch/players
execute as @a[scores={gps.players=1..}] at @s run function lumengps:dispatch/players
execute as @a[scores={gps.clear=..-1}] at @s run function lumengps:dispatch/clear
execute as @a[scores={gps.clear=1..}] at @s run function lumengps:dispatch/clear
execute as @a[scores={gps.config=..-1}] at @s run function lumengps:dispatch/config
execute as @a[scores={gps.config=1..}] at @s run function lumengps:dispatch/config
execute as @a[scores={gps.build=..-1}] at @s run function lumengps:dispatch/build
execute as @a[scores={gps.build=1..}] at @s run function lumengps:dispatch/build
execute as @a[scores={gps.style=..-1}] at @s run function lumengps:dispatch/style
execute as @a[scores={gps.style=1..}] at @s run function lumengps:dispatch/style
scoreboard players add #tick lg.tmp 1
scoreboard players operation #tick lg.tmp %= #ten lg.tmp
execute as @a[scores={lg.active=1}] at @s if score @s lg.phase = #tick lg.tmp run function lumengps:route/update
function lumengps:enable
