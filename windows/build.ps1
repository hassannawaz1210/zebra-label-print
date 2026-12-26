$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$cc = "$env:windir\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
$zip = Join-Path $env:TEMP "zxing-0.16.11.zip"
Invoke-WebRequest -UseBasicParsing "https://api.nuget.org/v3-flatcontainer/zxing.net/0.16.11/zxing.net.0.16.11.nupkg" -OutFile $zip
if ((Get-FileHash $zip).Hash -ne "7d39234d668e558b3d374d18116ed57021d7c0df482801f1e1db4f1db9314ec3") { throw "Unexpected barcode reader package" }
Expand-Archive $zip -DestinationPath "$zip-files" -Force
$reader = "$zip-files/lib/net48/zxing.dll"
$labels = Get-ChildItem ../labels/premio/*.png | ForEach-Object { "/resource:$($_.FullName),premio/$($_.Name)" }
if (-not $labels) { throw "Built-in labels are missing" }
& $cc /r:$reader "/resource:$reader,zxing.dll" /nologo /codepage:65001 /r:System.Management.dll /target:winexe /out:ZebraLabelPrint.exe /win32icon:PrintSticker.ico /resource:modulus.txt,modulus.txt PrintSticker.cs Updates.cs Editor.cs Placement.cs BuiltInLabels.cs $labels
if ($LASTEXITCODE) { throw "Build failed" }
