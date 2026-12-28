# World settings survive reloads and restarts.
scoreboard objectives add lg.tmp dummy
scoreboard objectives add lg.cfg dummy
scoreboard objectives add lg.id dummy
scoreboard objectives add lg.active dummy
scoreboard objectives add lg.phase dummy
scoreboard objectives add lg.left minecraft.custom:minecraft.leave_game
scoreboard objectives add lg.dead deathCount
scoreboard objectives add gps trigger
scoreboard objectives add gps.add trigger
scoreboard objectives add gps.coords trigger
scoreboard objectives add gps.go trigger
scoreboard objectives add gps.share trigger
scoreboard objectives add gps.remove trigger
scoreboard objectives add gps.servergo trigger
scoreboard objectives add gps.servershare trigger
scoreboard objectives add gps.list trigger
scoreboard objectives add gps.servers trigger
scoreboard objectives add gps.confirm trigger
scoreboard objectives add gps.cancel trigger
scoreboard objectives add gps.accept trigger
scoreboard objectives add gps.follow trigger
scoreboard objectives add gps.players trigger
scoreboard objectives add gps.clear trigger
scoreboard objectives add gps.config trigger
scoreboard objectives add gps.build trigger
scoreboard objectives add gps.style trigger
scoreboard objectives add gps.x trigger
scoreboard objectives add gps.y trigger
scoreboard objectives add gps.z trigger
execute unless score #intelligentMode lg.cfg matches 0..1 run scoreboard players set #intelligentMode lg.cfg 1
execute unless score #allowBuildHints lg.cfg matches 0..1 run scoreboard players set #allowBuildHints lg.cfg 1
execute unless score #allowWater lg.cfg matches 0..1 run scoreboard players set #allowWater lg.cfg 0
execute unless score #allowLava lg.cfg matches 0..1 run scoreboard players set #allowLava lg.cfg 0
execute unless score #enableDeathWaypoint lg.cfg matches 0..1 run scoreboard players set #enableDeathWaypoint lg.cfg 1
execute unless score #enableLightPillar lg.cfg matches 0..1 run scoreboard players set #enableLightPillar lg.cfg 0
execute unless score #requireCompass lg.cfg matches 0..1 run scoreboard players set #requireCompass lg.cfg 0
execute unless score #showHud lg.cfg matches 0..1 run scoreboard players set #showHud lg.cfg 1
execute unless score #confirmOverwrite lg.cfg matches 0..1 run scoreboard players set #confirmOverwrite lg.cfg 1
execute unless score #enablePlayerTracking lg.cfg matches 0..1 run scoreboard players set #enablePlayerTracking lg.cfg 1
execute unless score #enableDimensionAssist lg.cfg matches 0..1 run scoreboard players set #enableDimensionAssist lg.cfg 0
execute unless data storage lumengps:db global.points run data modify storage lumengps:db global.points set value []
scoreboard players set #ten lg.tmp 10
scoreboard players set #eight lg.tmp 8
scoreboard players set #two lg.tmp 2
scoreboard players set #tick lg.tmp 0
