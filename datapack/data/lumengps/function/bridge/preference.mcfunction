execute unless score #allowBuildHints lg.cfg matches 1 run return run tellraw @s {text:"Sugestões de construção bloqueadas pelo servidor.",color:"gray"}
execute if data storage lumengps:io user.buildHintsOff run return run tellraw @s {text:"Minhas sugestões de construção: DESLIGADO [Ativar]",color:"red",click_event:{action:"run_command",command:"/trigger gps.build"}}
tellraw @s {text:"Minhas sugestões de construção: LIGADO [Desativar]",color:"aqua",click_event:{action:"run_command",command:"/trigger gps.build"}}
