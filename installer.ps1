# Installerer Fabric, Fabric API og alle mods fra dist/ i Minecraft Java Edition.
# Trygt å kjøre flere ganger. Ingen filer slettes: gamle versjoner flyttes til mods-gammelt.
param(
    [string]$MinecraftMappe = (Join-Path $env:APPDATA '.minecraft')
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$InstallerVersjon = '2.0.1'
$Maven = 'https://maven.fabricmc.net/net/fabricmc'

function Stopp($tekst) { Write-Host "FEIL: $tekst" -ForegroundColor Red; exit 1 }

function Hent($url, $fil) {
    $delvis = "$fil.delvis"
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $delvis
    $svar = (Invoke-WebRequest -UseBasicParsing -Uri "$url.sha256").Content
    if ($svar -is [byte[]]) { $svar = [Text.Encoding]::ASCII.GetString($svar) }
    if ((Get-FileHash $delvis -Algorithm SHA256).Hash -ne $svar.Trim()) {
        Remove-Item $delvis
        Stopp "Nedlastingen av $url er skadet. Prøv igjen."
    }
    Move-Item $delvis $fil -Force
}

# --- Kontroller alt før noe endres ---
$versjoner = @{}
Get-Content (Join-Path $PSScriptRoot 'gradle.properties') | ForEach-Object {
    if ($_ -match '^\s*([\w.]+)\s*=\s*(.+?)\s*$') { $versjoner[$Matches[1]] = $Matches[2] }
}
$mc = $versjoner['minecraft_version']; $loader = $versjoner['loader_version']; $api = $versjoner['fabric_api_version']
if (-not ($mc -and $loader -and $api)) { Stopp 'Fant ikke versjonsnumrene i gradle.properties.' }

$mods = @(Get-ChildItem (Join-Path $PSScriptRoot 'dist') -Filter *.jar -ErrorAction SilentlyContinue)
if ($mods.Count -eq 0) { Stopp 'Ingen ferdige mods i dist-mappen ennå. Hent siste versjon av repoet og prøv igjen.' }

$butikk = Test-Path (Join-Path $MinecraftMappe 'launcher_profiles_microsoft_store.json')
if (-not $butikk -and -not (Test-Path (Join-Path $MinecraftMappe 'launcher_profiles.json'))) {
    Stopp "Fant ikke Minecraft Java Edition i $MinecraftMappe. Start spillet én gang fra launcheren først."
}
if (Get-Process MinecraftLauncher, Minecraft, javaw -ErrorAction SilentlyContinue) {
    Stopp 'Minecraft eller launcheren ser ut til å være åpen. Lukk dem og prøv igjen.'
}

$java = @(
    (Join-Path $MinecraftMappe 'runtime'),
    "$env:LOCALAPPDATA\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime",
    "${env:ProgramFiles(x86)}\Minecraft Launcher\runtime"
) | Where-Object { Test-Path $_ } |
    ForEach-Object { Get-ChildItem $_ -Recurse -Filter java.exe -ErrorAction SilentlyContinue } |
    Select-Object -First 1 -ExpandProperty FullName
if (-not $java) { $java = (Get-Command java -ErrorAction SilentlyContinue).Source }
if (-not $java) { Stopp 'Fant ikke Java. Start Minecraft én gang, så laster launcheren det ned.' }

# --- Fabric ---
$fabric = "fabric-loader-$loader-$mc"
if (Test-Path (Join-Path $MinecraftMappe "versions\$fabric\$fabric.json")) {
    Write-Host "Fabric er allerede installert ($fabric)."
} else {
    $inst = Join-Path ([IO.Path]::GetTempPath()) "fabric-installer-$InstallerVersjon.jar"
    Hent "$Maven/fabric-installer/$InstallerVersjon/fabric-installer-$InstallerVersjon.jar" $inst
    $type = if ($butikk) { 'microsoft_store' } else { 'win32' }
    $ErrorActionPreference = 'Continue'
    & $java -jar $inst client -dir $MinecraftMappe -mcversion $mc -loader $loader -launcher $type
    $kode = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($kode -ne 0) { Stopp "Fabric-installasjonen feilet (kode $kode)." }
}

# --- Mods ---
$modsMappe = Join-Path $MinecraftMappe 'mods'
$gammelt = Join-Path $MinecraftMappe 'mods-gammelt'
New-Item -ItemType Directory -Force $modsMappe | Out-Null

function FlyttGamle($monster, $behold) {
    Get-ChildItem $modsMappe -Filter *.jar | Where-Object { $_.Name -match $monster -and $_.Name -ne $behold } | ForEach-Object {
        New-Item -ItemType Directory -Force $gammelt | Out-Null
        Move-Item $_.FullName (Join-Path $gammelt $_.Name) -Force
        Write-Host "Flyttet gammel versjon til mods-gammelt: $($_.Name)"
    }
}

$apiFil = "fabric-api-$api.jar"
if (-not (Test-Path (Join-Path $modsMappe $apiFil))) {
    Hent "$Maven/fabric-api/fabric-api/$api/$apiFil" (Join-Path $modsMappe $apiFil)
}
FlyttGamle '^fabric-api-\d' $apiFil

foreach ($mod in $mods) {
    $id = $mod.BaseName -replace '-\d.*$', ''
    Copy-Item $mod.FullName $modsMappe -Force
    FlyttGamle ('^' + [regex]::Escape($id) + '-\d') $mod.Name
    Write-Host "Installert: $($mod.Name)"
}

$vaare = @($mods.Name) + $apiFil
$andre = @(Get-ChildItem $modsMappe -Filter *.jar | Where-Object { $vaare -notcontains $_.Name })
if ($andre.Count) {
    Write-Host "Andre mods i mappen (ikke rørt, må støtte Minecraft $mc):" -ForegroundColor Yellow
    $andre | ForEach-Object { Write-Host "  $($_.Name)" }
}
Write-Host "FERDIG: $($mods.Count) mods installert. Velg profilen 'fabric-loader-$mc' i launcheren og trykk Play." -ForegroundColor Green
