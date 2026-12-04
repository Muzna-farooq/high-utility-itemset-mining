$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force out/classes | Out-Null
$sources = Get-ChildItem src/main/java,src/test/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& javac --release 17 -encoding UTF-8 -d out/classes $sources
if ($LASTEXITCODE -ne 0) { throw "Compilation failed" }
$classes = @("HUIMValidation", "SPMFHarnessValidation", "mains.MainMilestone4", "mains.MainMilestone5")
foreach ($entry in $classes) {
    & java -cp out/classes "fr.parissaclay.dkai.mining.$entry"
    if ($LASTEXITCODE -ne 0) { throw "Failed: $entry" }
}
