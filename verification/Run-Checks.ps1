param([string]$Sdk = "$env:LOCALAPPDATA\Android\Sdk",[string]$JsonJar)
$ErrorActionPreference='Stop'
if (!$JsonJar) {
    $JsonJar = Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\org.json\json" -Recurse -Filter '*.jar' -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
}
if (!$JsonJar) {throw 'Pass -JsonJar pointing to org.json:json:20180813 from Maven Central.'}
$cp="$JsonJar;$Sdk\platforms\android-35\android.jar"
$src = Join-Path $PSScriptRoot '..\app\src\main\java\ph\edu\itmsd\mobile'
$out = Join-Path $PSScriptRoot '..\build\checks'
New-Item -ItemType Directory -Force -Path $out | Out-Null
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -cp $cp -d $out "$PSScriptRoot\Checks.java" "$src\Passwords.java" "$src\Ledger.java" "$src\WeekStore.java" "$src\Coach.java"
if ($LASTEXITCODE) { throw 'Compilation failed.' }
& "$env:JAVA_HOME\bin\java.exe" '-Dfile.encoding=UTF-8' -cp "$out;$cp" ph.edu.itmsd.mobile.Checks
if ($LASTEXITCODE) { throw 'Verification failed.' }
