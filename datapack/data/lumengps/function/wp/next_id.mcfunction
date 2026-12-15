# The counter survives reloads/restarts. Reserve nonpositive values for invalid requests.
scoreboard players add #wp.id lg.cfg 1
execute unless score #wp.id lg.cfg matches 1.. run scoreboard players set #wp.id lg.cfg 1
