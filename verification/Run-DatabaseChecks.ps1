param([string]$JsonJar)
$ErrorActionPreference='Stop'
if (!$JsonJar) {
    $JsonJar = Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\org.json\json" -Recurse -Filter '*.jar' -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
}
if (!$JsonJar) {throw 'Pass -JsonJar pointing to org.json:json:20180813.'}
$JsonJar=(Resolve-Path $JsonJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $src = 'app\src\main\java\ph\edu\itmsd\mobile'
    $adapters=(Get-ChildItem verification/dbtest -Recurse -Filter '*.java').FullName
    $out='build\database-checks'
    New-Item -ItemType Directory -Force -Path $out | Out-Null
    & "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -cp $JsonJar -d $out $adapters "$src\BaonDatabase.java" "$src\Ledger.java" "$src\WeekStore.java" "$src\Passwords.java" "$src\Coach.java" verification/Checks.java
    if ($LASTEXITCODE) {throw 'Compilation failed.'}
    & "$env:JAVA_HOME\bin\java.exe" '-Dfile.encoding=UTF-8' -cp "$out;$JsonJar" ph.edu.itmsd.mobile.DbTest
    if ($LASTEXITCODE) {throw 'Database tests failed.'}
} finally {
    Pop-Location
}
