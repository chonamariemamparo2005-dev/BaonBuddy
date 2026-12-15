# Run from an extracted project with exactly one authorized Android device.
# The default flow only navigates the separate demo. It never enters a key or edits a record.
param([string]$Adb, [switch]$Live)
$ErrorActionPreference = 'Stop'
if (-not $Adb) {
    $Adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
    if (-not (Test-Path -LiteralPath $Adb)) { $Adb = (Get-Command adb.exe).Source }
}
$devices = @(& $Adb devices | Where-Object { $_ -match '\sdevice$' })
if ($devices.Count -ne 1) { throw 'Connect one authorized Android device and unlock it first.' }
$target = Join-Path $PSScriptRoot ('captures\' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $target -Force | Out-Null
$pkg = 'ph.edu.itmsd.mobile'
function Read-AppScreen {
    Start-Sleep -Milliseconds 650
    $lines = (& $Adb exec-out uiautomator dump /dev/tty) -join ' '
    $xmlPart = [regex]::Match($lines,'<hierarchy.*?</hierarchy>')
    if (-not $xmlPart.Success) { throw 'Could not read the Android UI. Unlock your phone and close overlays.' }
    [xml]$doc = $xmlPart.Value
    $nodes = @($doc.SelectNodes("//node[@package='$pkg']"))
    if (!$nodes.Count) { throw 'Bring BaonBuddy to the foreground.' }
    return $nodes
}
function Get-LabelNode($nodes,[string]$pattern) {
    return ($nodes | Where-Object { $_.text -match $pattern -or $_.'content-desc' -match $pattern } | Select-Object -First 1)
}
function Invoke-AppTap([string]$pattern) {
    $node = Get-LabelNode (Read-AppScreen) $pattern
    if (!$node -or $node.bounds -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw "Cannot find $pattern. Use your phone's screenshot buttons if its UI differs." }
    $x = [int](([int]$Matches[1]+[int]$Matches[3])/2)
    $y = [int](([int]$Matches[2]+[int]$Matches[4])/2)
    & $Adb shell input tap $x $y
}
function Save-AppScreen([string]$name,[string]$expected) {
    $nodes = Read-AppScreen
    if (!(Get-LabelNode $nodes $expected)) { throw "Expected $expected. Check the phone before continuing." }
    if (!$Live -and !(Get-LabelNode $nodes '^Demo.*Exit$')) { throw 'Expected a demo screen. Stopped before capture.' }
    if (Get-LabelNode $nodes '^(Replacement key|API key|Save key)$') { throw 'Key screen excluded.' }
    $path = Join-Path $target "$name.png"
    $process = New-Object Diagnostics.Process
    $process.StartInfo.FileName = $Adb
    $process.StartInfo.Arguments = 'exec-out screencap -p'
    $process.StartInfo.UseShellExecute = $false
    $process.StartInfo.CreateNoWindow = $true
    $process.StartInfo.RedirectStandardOutput = $true
    [void]$process.Start()
    $file = [IO.File]::Create($path)
    try { $process.StandardOutput.BaseStream.CopyTo($file) } finally { $file.Dispose() }
    $process.WaitForExit()
    if ($process.ExitCode -ne 0 -or (Get-Item $path).Length -lt 500) { throw 'No screenshot returned.' }
    Write-Output "Captured $path"
}
if ($Live) {
    Save-AppScreen '06-live-review' '^SAVED.*GEMINI'
    return
}
& $Adb shell am start -W -n "$pkg/.MainActivity" | Out-Null
$initial = Read-AppScreen
$alreadyDemo = Get-LabelNode $initial '^Demo.*Exit$'
if (!$alreadyDemo) {
    if (!(Get-LabelNode $initial '^Explore demo$')) { Invoke-AppTap '^Settings$' }
    Invoke-AppTap '^Explore demo$'
}
Invoke-AppTap '^Today$'
Save-AppScreen '01-today' '^BaonBuddy$'
Invoke-AppTap 'Add expense$'
Save-AppScreen '02-add-expense' '^What did you buy'
Invoke-AppTap '^Back$'
Invoke-AppTap '^History$'
Save-AppScreen '03-history' '^Weekly spending$'
Invoke-AppTap '^Coach$'
Save-AppScreen '04-coach' '^DEMO.*OFFLINE RULES$'
Invoke-AppTap '^Settings$'
Save-AppScreen '05-settings' '^Demo mode$'
if (!$alreadyDemo) { Invoke-AppTap '^Demo.*Exit$' }
Write-Output 'Review captures for notifications and personal information before submission.'
