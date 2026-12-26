# Installs Fabric and the Epic Mods pack from dist/ into Minecraft Java Edition.
# Safe to run again. Other versions of the same mods are moved to mods-old, and a failed update is rolled back.
param(
    [string]$MinecraftDir = (Join-Path $env:APPDATA '.minecraft')
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.IO.Compression.FileSystem

$InstallerVersion = '2.0.1'
$Maven = 'https://maven.fabricmc.net/net/fabricmc'

function Fail($text) { Write-Host "ERROR: $text" -ForegroundColor Red; exit 1 }

function Download($url, $file, $algorithm, $hash) {
    try { Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $file }
    catch { Fail "Could not download $url. Check the internet connection and try again. Nothing in the mods folder was changed." }
    if ((Get-FileHash $file -Algorithm $algorithm).Hash -ne $hash) { Fail "The download of $url is damaged. Try again." }
}

# --- Check everything before changing anything ---
$packs = @(Get-ChildItem (Join-Path $PSScriptRoot 'dist') -Filter *.mrpack -ErrorAction SilentlyContinue)
if ($packs.Count -ne 1) { Fail "Expected exactly one .mrpack file in the dist folder, found $($packs.Count). Get the latest version of this repo and try again." }

# With both launchers installed, the one used last wins.
$profiles = @(Get-ChildItem $MinecraftDir -Filter 'launcher_profiles*.json' -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -in 'launcher_profiles.json', 'launcher_profiles_microsoft_store.json' } | Sort-Object LastWriteTime -Descending)
$microsoftStore = $profiles.Count -and $profiles[0].Name -like '*microsoft_store*'
if (-not $profiles.Count) {
    Fail "Could not find Minecraft Java Edition in $MinecraftDir. Start the game once from the launcher first."
}
if (Get-Process MinecraftLauncher, Minecraft, javaw -ErrorAction SilentlyContinue) {
    Fail 'Minecraft or the launcher seems to be open. Close both and try again.'
}

$java = @(
    (Join-Path $MinecraftDir 'runtime'),
    "$env:LOCALAPPDATA\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime",
    "${env:ProgramFiles(x86)}\Minecraft Launcher\runtime"
) | Where-Object { Test-Path $_ } |
    ForEach-Object { Get-ChildItem $_ -Recurse -Filter java.exe -ErrorAction SilentlyContinue } |
    Select-Object -First 1 -ExpandProperty FullName
if (-not $java) { $java = (Get-Command java -ErrorAction SilentlyContinue).Source }

$temp = Join-Path ([IO.Path]::GetTempPath()) ('epic-mods-' + [Guid]::NewGuid())
New-Item -ItemType Directory $temp | Out-Null
$ready = Join-Path $temp 'mods'
New-Item -ItemType Directory $ready | Out-Null
try {
    # --- Read the pack and download what it needs ---
    $zip = [IO.Compression.ZipFile]::OpenRead($packs[0].FullName)
    try {
        $reader = New-Object IO.StreamReader($zip.GetEntry('modrinth.index.json').Open())
        $pack = $reader.ReadToEnd() | ConvertFrom-Json
        $reader.Dispose()
        foreach ($entry in $zip.Entries) {
            if ($entry.FullName -match '^overrides/mods/([^/\\]+\.jar)$') {
                [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, (Join-Path $ready $Matches[1]))
            }
        }
    } finally { $zip.Dispose() }
    $ourCount = @(Get-ChildItem $ready).Count
    $mc = $pack.dependencies.minecraft
    $loader = $pack.dependencies.'fabric-loader'

    $modsDir = Join-Path $MinecraftDir 'mods'
    foreach ($file in $pack.files) {
        if ($file.path -notmatch '^mods/([^/\\]+\.jar)$') { Fail "Unexpected file in the pack: $($file.path)" }
        $name = $Matches[1]
        $have = Join-Path $modsDir $name
        if ((Test-Path $have) -and (Get-FileHash $have -Algorithm SHA512).Hash -eq $file.hashes.sha512) {
            Copy-Item $have $ready
        } else {
            Write-Host "Downloading $name"
            Download $file.downloads[0] (Join-Path $ready $name) 'SHA512' $file.hashes.sha512
        }
    }

    # --- Fabric ---
    $fabric = "fabric-loader-$loader-$mc"
    if (Test-Path (Join-Path $MinecraftDir "versions\$fabric\$fabric.json")) {
        Write-Host "Fabric is already installed ($fabric)."
    } else {
        if (-not $java) { Fail 'Could not find Java. Start Minecraft once, and the launcher will download it.' }
        $jar = Join-Path $temp 'fabric-installer.jar'
        $url = "$Maven/fabric-installer/$InstallerVersion/fabric-installer-$InstallerVersion.jar"
        $sum = (Invoke-WebRequest -UseBasicParsing -Uri "$url.sha256").Content
        if ($sum -is [byte[]]) { $sum = [Text.Encoding]::ASCII.GetString($sum) }
        Download $url $jar 'SHA256' $sum.Trim()
        $type = if ($microsoftStore) { 'microsoft_store' } else { 'win32' }
        $ErrorActionPreference = 'Continue'
        & $java -jar $jar client -dir $MinecraftDir -mcversion $mc -loader $loader -launcher $type
        $code = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
        if ($code -ne 0) { Fail "The Fabric installer failed (code $code)." }
    }

    # --- Mods ---
    New-Item -ItemType Directory -Force $modsDir | Out-Null
    $new = @(Get-ChildItem $ready -Filter *.jar)
    $oldDir = Join-Path $MinecraftDir 'mods-old'
    $undo = New-Object Collections.Generic.List[scriptblock]
    try {
        # Copy everything first, under names the game ignores. A full disk is then noticed before anything changes.
        foreach ($mod in $new) { Copy-Item $mod.FullName (Join-Path $modsDir "$($mod.Name).new") -Force }
        foreach ($mod in $new) {
            # The same mod in two versions would stop the game from starting.
            $id = $mod.BaseName -replace '-(mc)?\d.*$', ''
            foreach ($old in @(Get-ChildItem $modsDir -Filter *.jar | Where-Object { $_.Name -match ('^' + [regex]::Escape($id) + '-(mc)?\d') })) {
                $from = $old.FullName
                if ($old.Name -eq $mod.Name) {
                    $to = Join-Path $temp "replaced-$($old.Name)"
                } else {
                    New-Item -ItemType Directory -Force $oldDir | Out-Null
                    $to = Join-Path $oldDir $old.Name
                    for ($i = 2; Test-Path $to; $i++) { $to = Join-Path $oldDir "$($old.BaseName) ($i).jar" }
                    Write-Host "Moving another version to mods-old: $($old.Name)"
                }
                Move-Item $from $to
                $undo.Insert(0, { Move-Item $to $from -Force }.GetNewClosure())
            }
            $target = Join-Path $modsDir $mod.Name
            Move-Item "$target.new" $target
            $undo.Insert(0, { Remove-Item $target -Force }.GetNewClosure())
        }
    } catch {
        $reason = $_.Exception.Message
        foreach ($step in $undo) { & $step }
        Get-ChildItem $modsDir -Filter *.jar.new | Remove-Item -Force -ErrorAction SilentlyContinue
        Fail "Could not update the mods folder: $reason Everything was put back as it was. Close Minecraft and all other Java programs, then try again."
    }
    $new | ForEach-Object { Write-Host "Installed: $($_.Name)" }

    $others = @(Get-ChildItem $modsDir -Filter *.jar | Where-Object { $new.Name -notcontains $_.Name })
    if ($others.Count) {
        Write-Host "Other mods in the folder (not touched, must support Minecraft $mc):" -ForegroundColor Yellow
        $others | ForEach-Object { Write-Host "  $($_.Name)" }
    }
    Write-Host "DONE: $ourCount Epic Mods installed. Choose the profile 'fabric-loader-$mc' in the launcher and press Play." -ForegroundColor Green
} finally { Remove-Item $temp -Recurse -Force -ErrorAction SilentlyContinue }
