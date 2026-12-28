scoreboard players set @s gps.build 0
function lumengps:open
execute unless score #allowBuildHints lg.cfg matches 1 run return run function lumengps:bridge/preference
# Missing preference means enabled, including players saved before this option existed.
execute store success score #br.off lg.tmp run data remove storage lumengps:io user.buildHintsOff
execute if score #br.off lg.tmp matches 0 run data modify storage lumengps:io user.buildHintsOff set value 1b
function lumengps:save with storage lumengps:io key
function lumengps:bridge/preference
