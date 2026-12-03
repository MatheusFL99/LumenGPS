param([switch]$AcceptMinecraftEula, [switch]$Dimensions)

$ErrorActionPreference = 'Stop'
if (-not $AcceptMinecraftEula) {
    throw 'Read https://aka.ms/MinecraftEULA and pass -AcceptMinecraftEula to run the isolated server.'
}
$repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
Push-Location $repoRoot
try {
    & .\gradlew.bat --no-daemon --console=plain build verificationJar
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed: $LASTEXITCODE" }
    $versions = @{}
    Get-Content gradle.properties | ForEach-Object {
        if ($_ -match '^([a-z_]+)=(.+)$') { $versions[$Matches[1]] = $Matches[2] }
    }
    if ($versions.minecraft_version -ne '26.3') { throw 'This probe targets Minecraft 26.3.' }
    # Every invocation creates a NEW directory. Existing worlds/configs are never reused or removed.
    $runRoot = Join-Path $repoRoot ("build/verification/server-" + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path (Join-Path $runRoot 'mods'), (Join-Path $runRoot 'config/lumengps/waypoints') -Force | Out-Null
    Copy-Item -LiteralPath "build/libs/lumengps-$($versions.mod_version).jar" -Destination (Join-Path $runRoot 'mods')
    Copy-Item -LiteralPath 'build/verification/lumengps-verification.jar' -Destination (Join-Path $runRoot 'mods')
    $apiVersion = $versions.fabric_api_version
    $apiUrl = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$apiVersion/fabric-api-$apiVersion.jar"
    Invoke-WebRequest $apiUrl -OutFile (Join-Path $runRoot 'mods/fabric-api.jar')
    $launcherUrl = "https://meta.fabricmc.net/v2/versions/loader/26.3/$($versions.loader_version)/1.1.2/server/jar"
    Invoke-WebRequest $launcherUrl -OutFile (Join-Path $runRoot 'fabric-server-launch.jar')
    @{
        apiUrl = $apiUrl
        launcherUrl = $launcherUrl
        java = (& java -version 2>&1 | Out-String).Trim()
        artifacts = @(Get-ChildItem (Join-Path $runRoot 'mods') -File | Get-FileHash -Algorithm SHA256 | Select-Object Path, Hash)
    } | ConvertTo-Json -Depth 5 | Set-Content (Join-Path $runRoot 'artifacts.json')
    [IO.File]::WriteAllText((Join-Path $runRoot 'eula.txt'), "eula=true`n")
    [IO.File]::WriteAllText((Join-Path $runRoot 'server.properties'), @'
server-ip=127.0.0.1
server-port=25585
online-mode=false
enable-query=false
enable-rcon=false
enable-status=false
view-distance=2
simulation-distance=2
max-players=2
level-name=verification-world
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false}
generate-structures=false
spawn-protection=0
pause-when-empty-seconds=-1
'@)
    [IO.File]::WriteAllText((Join-Path $runRoot 'config/lumengps.json'), '{"showHud":false,"allowLava":false,"enablePlayerTracking":true,"confirmOverwrite":true}')
    [IO.File]::WriteAllText((Join-Path $runRoot 'config/lumengps/waypoints/00000000-0000-0000-0000-000000000001.json'), '{"legacy":{"x":4,"y":-60,"z":4,"dimension":"minecraft:overworld","style":"soul"},"defaults":{"x":0,"y":-60,"z":0}}')
    [IO.File]::WriteAllText((Join-Path $runRoot 'config/lumengps/server_waypoints.json'), '{"legacyserver":{"x":8,"y":-60,"z":8,"dimension":"minecraft:overworld","style":"fire"}}')
    $attempts = if ($Dimensions) { 1 } else { 1..2 }
    $resultName = if ($Dimensions) { 'dimension-verification-result.txt' } else { 'verification-result.txt' }
    $resultPath = Join-Path $runRoot $resultName
    foreach ($attempt in $attempts) {
        if (Test-Path -LiteralPath $resultPath) { throw 'Unexpected stale verification result' }
        $arguments = @('-Xms512M', '-Xmx2G', '-Dlumengps.verification=true')
        if ($Dimensions) { $arguments += '-Dlumengps.verification.dimensions=true' }
        if ($attempt -eq 2) { $arguments += '-Dlumengps.verification.restarted=true' }
        $arguments += @('-jar', 'fabric-server-launch.jar', 'nogui')
        $process = Start-Process -FilePath (Get-Command java).Source -ArgumentList $arguments -WorkingDirectory $runRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runRoot "stdout-$attempt.txt") -RedirectStandardError (Join-Path $runRoot "stderr-$attempt.txt")
        try {
            if (-not $process.WaitForExit(240000)) { throw "Server timed out (PID $($process.Id))" }
            $process.Refresh()
            if ($process.ExitCode -ne 0) { throw "Server failed: $($process.ExitCode); see $runRoot" }
            $result = Get-Content -LiteralPath $resultPath -Raw
            if (-not $result.StartsWith('PASS ')) { throw "Verification failed: $result; see $runRoot" }
            Move-Item -LiteralPath $resultPath -Destination (Join-Path $runRoot "result-$attempt.txt")
            Write-Output "Run $attempt : $($result.Split([char]10)[0])"
        } finally {
            if (-not $process.HasExited) { $process.Kill($true); $process.WaitForExit() }
            $process.Dispose()
        }
    }
    Write-Output "Evidence: $runRoot"
} finally {
    Pop-Location
}
