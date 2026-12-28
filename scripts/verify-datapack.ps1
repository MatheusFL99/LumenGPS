param(
    [ValidateSet('26.2', '26.3', '26.4.1')][string]$Version = '26.4.1',
    [string]$DatapackPath = (Join-Path $PSScriptRoot '../datapack')
)

# Isolated vanilla smoke test. No Fabric, downloads, player accounts or existing worlds.
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$eula = Join-Path $repo 'run/eula.txt'
if (!(Test-Path -LiteralPath $eula) -or !(Select-String -LiteralPath $eula -Pattern '^eula=true\s*$' -Quiet)) {
    throw 'Requires a previously accepted Minecraft EULA in run/eula.txt (https://aka.ms/MinecraftEULA).'
}
$cache = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $HOME '.gradle' }
$jar = Join-Path $cache "caches/fabric-loom/$Version/minecraft-server.jar"
if (!(Test-Path -LiteralPath $jar)) { throw "Missing vanilla server in Loom cache: $jar" }
$pack = Get-Item -LiteralPath $DatapackPath
$runRoot = Join-Path $repo ("build/verification/datapack-$Version-" + [guid]::NewGuid().ToString('N'))
$packs = Join-Path $runRoot 'world/datapacks'
New-Item -ItemType Directory -Path $packs -Force | Out-Null
Write-Output "Evidence: $runRoot"
if ($pack.PSIsContainer) {
    Copy-Item -LiteralPath $pack.FullName -Destination (Join-Path $packs 'lumengps') -Recurse
} elseif ($pack.Extension -eq '.zip') {
    Copy-Item -LiteralPath $pack.FullName -Destination (Join-Path $packs 'lumengps.zip')
} else {
    throw 'DatapackPath must be a pack directory or a ZIP.'
}
Copy-Item -LiteralPath $eula -Destination $runRoot
[IO.File]::WriteAllText((Join-Path $runRoot 'server.properties'), @'
server-ip=127.0.0.1
server-port=0
enable-query=false
enable-rcon=false
enable-status=false
view-distance=2
simulation-distance=2
max-players=1
level-name=world
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false}
generate-structures=false
pause-when-empty-seconds=-1
'@)

# Armor stands exercise the server functions and per-UUID storage, not client rendering or /trigger permissions.
$commands = @'
datapack list enabled
execute if score #intelligentMode lg.cfg matches 1 if score #enableDimensionAssist lg.cfg matches 0 run say LG_PASS_LOAD
summon minecraft:armor_stand 1.5 -60 1.5 {Tags:["lg_probe"],NoGravity:1b,Invulnerable:1b}
summon minecraft:armor_stand 2.5 -60 1.5 {Tags:["lg_other"],NoGravity:1b,Invulnerable:1b}
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:open
data modify storage lumengps:io point set value {slot:1,x:7,y:-60,z:1,dim:"minecraft:overworld",style:"glow"}
scoreboard players set #scope lg.tmp 1
scoreboard players set #slot lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:wp/add
execute if data storage lumengps:io user.points[{slot:1,x:7}] run say LG_PASS_ADD
function lumengps:save with storage lumengps:io key
execute as @e[tag=lg_other,limit=1] at @s run function lumengps:open
execute if data storage lumengps:io user.points unless data storage lumengps:io user.points[0] run say LG_PASS_ISOLATION
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:open
function lumengps:wp/lookup {slot:1,scope:1}
execute if data storage lumengps:io found{slot:1,scope:1,x:7} run say LG_PASS_LOOKUP
data modify storage lumengps:io target set from storage lumengps:io found
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #tr.i lg.tmp matches 1.. run say LG_PASS_TRAIL
fill 0 -60 0 15 -54 0 minecraft:stone
fill 3 -63 1 4 -61 15 minecraft:air
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:sand 4
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.blocks lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_FILTER
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:dirt 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.blocks lg.tmp matches 1 if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_SHORT
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:cobblestone 2
scoreboard players set @e[tag=lg_probe] lg.active 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/draw with storage lumengps:io target
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 2 if score #arrived lg.tmp matches 0 if block 3 -61 1 minecraft:air if items entity @e[tag=lg_probe,limit=1] weapon.offhand minecraft:cobblestone[count=2] run say LG_PASS_BRIDGE
execute as @e[tag=lg_probe,limit=1] run function lumengps:dispatch/build
execute as @e[tag=lg_other,limit=1] run function lumengps:open
execute unless data storage lumengps:io user.buildHintsOff if score #allowBuildHints lg.cfg matches 1 run say LG_PASS_BUILD_ISOLATION
execute as @e[tag=lg_probe,limit=1] run function lumengps:open
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if data storage lumengps:io user.buildHintsOff if score #br.blocks lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_BUILD_OPT_OUT
execute as @e[tag=lg_probe,limit=1] run function lumengps:admin/set {key:"allowBuildHints",value:0}
execute as @e[tag=lg_probe,limit=1] run function lumengps:dispatch/build
execute if score #allowBuildHints lg.cfg matches 0 if data storage lumengps:io user.buildHintsOff run say LG_PASS_BUILD_LOCKED
execute as @e[tag=lg_other,limit=1] run function lumengps:open
item replace entity @e[tag=lg_other,limit=1] weapon.offhand with minecraft:cobblestone 2
execute as @e[tag=lg_other,limit=1] at @s run function lumengps:trail/render
execute if score #br.blocks lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_BUILD_GLOBAL
execute as @e[tag=lg_probe,limit=1] run function lumengps:admin/set {key:"allowBuildHints",value:1}
execute as @e[tag=lg_probe,limit=1] run function lumengps:open
execute if data storage lumengps:io user.buildHintsOff run say LG_PASS_BUILD_RESTORE
execute as @e[tag=lg_probe,limit=1] run function lumengps:dispatch/build
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute unless data storage lumengps:io user.buildHintsOff if score #br.shown lg.tmp matches 2 run say LG_PASS_BUILD_OPT_IN
scoreboard players set #intelligentMode lg.cfg 0
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_OFF
scoreboard players set #intelligentMode lg.cfg 1
setblock 3 -61 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 1 run say LG_PASS_BRIDGE_NEXT
fill 3 -61 2 4 -61 15 minecraft:grass_block
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_DETOUR
fill 3 -63 1 7 -61 15 minecraft:air
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:oak_planks 32
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.blocks lg.tmp matches 4 if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_LIMIT
fill 7 -61 1 7 -61 15 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 4 if score #tr.best lg.tmp matches 0 run say LG_PASS_BRIDGE_FOUR
fill 5 -59 1 5 -59 15 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_BRIDGE_HEADROOM
fill 5 -59 1 5 -59 15 minecraft:air
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:air
fill 3 -63 1 7 -62 15 minecraft:dirt
fill 3 -61 1 7 -61 15 minecraft:grass_block
fill 0 -60 0 15 -54 0 minecraft:air
data modify storage lumengps:io target set value {slot:1,x:3,y:-58,z:1,dim:"minecraft:overworld",style:"glow"}
fill 3 -60 1 3 -59 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/draw with storage lumengps:io target
execute if score #arrived lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_OTHER_FLOOR
tp @e[tag=lg_probe,limit=1] 1.5 -59.5 1.5
scoreboard players set #arrived lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/check_height
execute if score #arrived lg.tmp matches 1 run say LG_PASS_HEIGHT_BOUNDARY
tp @e[tag=lg_probe,limit=1] 1.5 -60 1.5
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:stone 3
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 1 if score #br.jump lg.tmp matches 0 run say LG_PASS_STEP
setblock 2 -60 2 minecraft:stone
setblock 3 -60 2 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_STEP_DETOUR
fill 2 -60 2 3 -60 2 minecraft:air
fill 3 -60 1 3 -59 1 minecraft:air
fill 4 -60 1 4 -58 1 minecraft:stone
data modify storage lumengps:io target set value {slot:1,x:4,y:-57,z:1,dim:"minecraft:overworld",style:"glow"}
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 3 run say LG_PASS_STAIRS
fill 2 -63 1 3 -61 1 minecraft:air
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute unless score #br.shown lg.tmp matches 3 run say LG_PASS_NO_FLOATING_STAIRS
fill 2 -63 1 3 -62 1 minecraft:dirt
fill 2 -61 1 3 -61 1 minecraft:grass_block
setblock 2 -60 1 minecraft:stone
tp @e[tag=lg_probe,limit=1] 2.5 -59 1.5
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:stone 2
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 2 run say LG_PASS_STAIR_BASE
setblock 3 -60 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 1 run say LG_PASS_STAIR_TOP
setblock 3 -59 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 0 run say LG_PASS_STAIRS_DONE
fill 2 -60 1 4 -58 1 minecraft:air
tp @e[tag=lg_probe,limit=1] 2.5 -60 1.5
data modify storage lumengps:io target set value {slot:1,x:3,y:-56,z:1,dim:"minecraft:overworld",style:"glow"}
fill 3 -60 1 3 -57 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_PILLAR_SHORT
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:stone 3
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/draw with storage lumengps:io target
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 3 if score #br.jump lg.tmp matches 1 if score #arrived lg.tmp matches 0 run say LG_PASS_PILLAR
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:stone 8
setblock 3 -56 1 minecraft:stone
data modify storage lumengps:io target.y set value -55
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 4 if score #br.jump lg.tmp matches 1 run say LG_PASS_PILLAR_FOUR
setblock 3 -55 1 minecraft:stone
data modify storage lumengps:io target.y set value -54
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_PILLAR_LIMIT
fill 3 -56 1 3 -55 1 minecraft:air
data modify storage lumengps:io target.y set value -56
fill 2 -54 0 4 -54 2 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_PILLAR_HEADROOM
fill 2 -54 0 4 -54 2 minecraft:air
fill 3 -60 1 3 -58 1 minecraft:air
tp @e[tag=lg_probe,limit=1] 3.5 -60 1.5
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/draw with storage lumengps:io target
execute if score #tr.best lg.tmp matches 0 if score #br.shown lg.tmp matches 3 if score #br.jump lg.tmp matches 0 if score #arrived lg.tmp matches 0 run say LG_PASS_DIRECTLY_ABOVE
fill 2 -60 1 2 -58 1 minecraft:stone
tp @e[tag=lg_probe,limit=1] 2.5 -57 1.5
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/draw with storage lumengps:io target
execute if score #br.shown lg.tmp matches 0 if score #arrived lg.tmp matches 0 run say LG_PASS_WAIT_FOR_JUMP
tp @e[tag=lg_probe,limit=1] 2.5 -55.8 1.5
scoreboard players set #arrived lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/check_height
execute if score #arrived lg.tmp matches 0 run say LG_PASS_MIDAIR
tp @e[tag=lg_probe,limit=1] 3.5 -56 1.5
scoreboard players set #arrived lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/check_height
execute if score #arrived lg.tmp matches 1 run say LG_PASS_LANDED
fill 2 -60 1 2 -58 1 minecraft:air
tp @e[tag=lg_probe,limit=1] 3.5 -60 1.5
setblock 3 -57 1 minecraft:air
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #br.shown lg.tmp matches 0 run say LG_PASS_NO_LANDING
tp @e[tag=lg_probe,limit=1] 1.5 -60 1.5
item replace entity @e[tag=lg_probe,limit=1] weapon.offhand with minecraft:air
data modify storage lumengps:io target set value {slot:1,x:7,y:-60,z:1,dim:"minecraft:overworld",style:"glow"}
fill 3 -60 1 3 -59 1 minecraft:stone
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 0 if score #tr.i lg.tmp matches 8.. run say LG_PASS_DETOUR
fill 0 -60 0 2 -59 2 minecraft:stone hollow
fill 1 -60 1 1 -59 1 minecraft:air
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:trail/render
execute if score #tr.best lg.tmp matches 1.. if score #tr.i lg.tmp matches 0 run say LG_PASS_BLOCKED
scoreboard players set #scope lg.tmp 2
scoreboard players set #slot lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:wp/add
execute if data storage lumengps:db global.points unless data storage lumengps:db global.points[0] run say LG_PASS_GLOBAL_GUARD
scoreboard players set #scope lg.tmp 1
scoreboard players set #slot lg.tmp 1
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:wp/remove
execute if data storage lumengps:io user.points[{slot:1}] if data storage lumengps:io user.pending.id run say LG_PASS_PROMPT
execute as @e[tag=lg_probe,limit=1] store result score @s gps.confirm run data get storage lumengps:io user.pending.id
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:wp/confirm
execute unless data storage lumengps:io user.points[0] unless data storage lumengps:io user.pending run say LG_PASS_REMOVE
scoreboard players set @e[tag=lg_probe] gps.x 81
scoreboard players set @e[tag=lg_probe] gps.y -60
scoreboard players set @e[tag=lg_probe] gps.z 1
scoreboard players set @e[tag=lg_probe] gps.coords 7
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:dispatch/coords
execute if data storage lumengps:io user.points[{slot:7,x:81,dim:"minecraft:overworld"}] run say LG_PASS_COORDS
scoreboard players set @e[tag=lg_probe] gps.go 7
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:dispatch/go
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/update
execute if score #dist lg.tmp matches 80 if data storage lumengps:io user.route{slot:7,scope:1} run say LG_PASS_ROUTE
scoreboard players set @e[tag=lg_probe] gps.share 7
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:dispatch/share
execute as @e[tag=lg_other,limit=1] store result score @s gps.accept run data get storage lumengps:db shares[0].id
execute as @e[tag=lg_other,limit=1] at @s run function lumengps:dispatch/accept
execute if data storage lumengps:io user.points[{slot:7,x:81}] run say LG_PASS_SHARE
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:admin/add {slot:7}
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:admin/remove {slot:7}
execute as @e[tag=lg_other,limit=1] store result score @s gps.confirm run data get storage lumengps:io user.pending.id
execute as @e[tag=lg_other,limit=1] at @s run function lumengps:dispatch/confirm
execute if data storage lumengps:db global.points[{slot:7}] unless data storage lumengps:io user.pending run say LG_PASS_CONFIRM_ISOLATION
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:dispatch/list
execute if data storage lumengps:io row{slot:7} run say LG_PASS_LIST
scoreboard players set #enableDimensionAssist lg.cfg 1
data modify storage lumengps:io target set value {x:100,y:64,z:-50,slot:8,scope:1,dim:"minecraft:the_nether",style:"fire"}
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/start
execute if data storage lumengps:io user.route.via{x:800,z:-400,dim:"minecraft:overworld"} run say LG_PASS_PROJECTION
setblock 4 -60 1 minecraft:nether_portal
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/search
execute if data storage lumengps:io user.route.portal{x:4,y:-60,z:1} unless entity @e[tag=lg.scan] run say LG_PASS_PORTAL
data remove storage lumengps:io target.scope
data modify storage lumengps:io user.points append from storage lumengps:io target
setblock 4 -60 1 minecraft:air
execute as @e[tag=lg_probe,limit=1] at @s if function lumengps:route/resolve unless data storage lumengps:io user.route.portal if data storage lumengps:io target{x:800,z:-400} run say LG_PASS_INACTIVE
execute as @e[tag=lg_probe,limit=1] at @s in minecraft:the_nether if function lumengps:route/resolve unless data storage lumengps:io user.route.via if data storage lumengps:io target{x:100,z:-50} run say LG_PASS_RESUME
data modify storage lumengps:io user.points[{slot:8}].x set value 99
execute as @e[tag=lg_probe,limit=1] at @s in minecraft:the_nether unless function lumengps:route/resolve run say LG_PASS_INVALIDATION
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:admin/set {key:"requireCompass",value:1}
data remove storage lumengps:io user.route
execute as @e[tag=lg_probe,limit=1] at @s run function lumengps:route/start
execute if score #requireCompass lg.cfg matches 1 unless data storage lumengps:io user.route run say LG_PASS_COMPASS
stop
'@
[IO.File]::WriteAllText((Join-Path $runRoot 'commands.txt'), $commands)
$server = [Diagnostics.Process]::new()
$server.StartInfo.FileName = (Get-Command java -CommandType Application | Select-Object -First 1).Source
$server.StartInfo.Arguments = "-Xms256M -Xmx1536M -jar `"$jar`" nogui"
$server.StartInfo.WorkingDirectory = $runRoot
$server.StartInfo.UseShellExecute = $false
$server.StartInfo.CreateNoWindow = $true
$server.StartInfo.RedirectStandardInput = $true
$server.StartInfo.RedirectStandardOutput = $true
$server.StartInfo.RedirectStandardError = $true
$logPath = Join-Path $runRoot 'console.txt'
$log = [IO.StreamWriter]::new($logPath)
$log.AutoFlush = $true
$started = $false
try {
    $started = $server.Start()
    $errors = $server.StandardError.ReadToEndAsync()
    $server.StandardInput.AutoFlush = $true
    $deadline = [DateTime]::UtcNow.AddMinutes(4)
    $waitingForChunk = $false
    $line = $server.StandardOutput.ReadLineAsync()
    while ([DateTime]::UtcNow -lt $deadline) {
        if (!$line.Wait(500)) {
            if ($waitingForChunk) { $server.StandardInput.WriteLine('execute if loaded 1 -60 1 run say LG_WORLD_READY') }
            continue
        }
        $message = $line.Result
        if ($null -eq $message) { break }
        $log.WriteLine($message)
        if ($message -match 'Done \(.+\)!') {
            $server.StandardInput.WriteLine('forceload add 0 0')
            $waitingForChunk = $true
        } elseif ($waitingForChunk -and $message -match 'LG_WORLD_READY\s*$') {
            $waitingForChunk = $false
            $server.StandardInput.WriteLine($commands)
        }
        $line = $server.StandardOutput.ReadLineAsync()
    }
    if (!$server.WaitForExit(5000)) { throw "Server timed out; see $logPath" }
    $log.Write($errors.Result)
    $log.Close()
    if ($server.ExitCode -ne 0) { throw "Server failed ($($server.ExitCode)); see $logPath" }
    $output = Get-Content -LiteralPath $logPath -Raw
    if ($output -match '(?i)failed to (load|parse)|couldn.t (load|parse)|unknown (function|command)|incorrect argument|<--\[HERE\]|command chain length|command execution limit') {
        throw "Server reported a pack or command error; see $logPath"
    }
    foreach ($check in 'LOAD','ADD','ISOLATION','LOOKUP','TRAIL','BRIDGE_FILTER','BRIDGE_SHORT','BRIDGE','BRIDGE_OFF',
            'BUILD_ISOLATION','BUILD_OPT_OUT','BUILD_LOCKED','BUILD_GLOBAL','BUILD_RESTORE','BUILD_OPT_IN',
            'BRIDGE_NEXT','BRIDGE_DETOUR','BRIDGE_LIMIT','BRIDGE_FOUR','BRIDGE_HEADROOM',
            'OTHER_FLOOR','HEIGHT_BOUNDARY','STEP','STEP_DETOUR','STAIRS','NO_FLOATING_STAIRS','STAIR_BASE',
            'STAIR_TOP','STAIRS_DONE','PILLAR_SHORT','PILLAR','PILLAR_FOUR','PILLAR_LIMIT',
            'PILLAR_HEADROOM','DIRECTLY_ABOVE','WAIT_FOR_JUMP','MIDAIR','LANDED','NO_LANDING','DETOUR','BLOCKED',
            'GLOBAL_GUARD','PROMPT','REMOVE',
            'COORDS','ROUTE','SHARE','CONFIRM_ISOLATION','LIST','PROJECTION','PORTAL','INACTIVE','RESUME','INVALIDATION','COMPASS') {
        if ($output -notmatch "(?m)LG_PASS_$check\s*$") { throw "Missing $check assertion; see $logPath" }
        Write-Output "PASS $Version $check"
    }
} finally {
    if ($started -and !$server.HasExited) {
        try { $server.StandardInput.WriteLine('stop') } catch { Write-Warning $_ }
        if (!$server.WaitForExit(15000)) { $server.Kill(); $server.WaitForExit() }
    }
    $log.Dispose()
    $server.Dispose()
}
