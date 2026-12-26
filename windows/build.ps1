$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$cc = "$env:windir\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
& $cc /nologo /codepage:65001 /r:System.Management.dll /target:winexe /out:ZebraLabelPrint.exe /win32icon:PrintSticker.ico /resource:modulus.txt,modulus.txt PrintSticker.cs Updates.cs
if ($LASTEXITCODE) { throw "Build failed" }
