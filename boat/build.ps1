param([string]$KeyStore = 'test.p12')
$ErrorActionPreference = 'Stop'
function Invoke-BuildStep($exe, [string[]]$params) {
    & $exe @params
    if ($LASTEXITCODE -ne 0) { throw "$exe failed" }
}
$jar = 'android-36/android.jar'
New-Item -Type Directory -Force dex,boatboot15 | Out-Null
Invoke-BuildStep javac @('-encoding','UTF-8','--release','8','-Xlint:-options','-d','boatboot15','boat/boot/org/mcpel/launcher/h2so4/boot/SessionStart.java','boat/boot/org/mcpel/launcher/h2so4/boot/Crosshair.java','boat/boot/org/mcpel/launcher/h2so4/boot/TextFocus.java')
Invoke-BuildStep jar @('cf','session-entry.jar','-C','boatboot15','.')
Invoke-BuildStep javac @('-encoding','UTF-8','--release','17','-d','boatglfw','boat/boot/org/mcpel/launcher/h2so4/boot/GlfwInit.java')
Invoke-BuildStep python @('boat/java_sources.py')
Invoke-BuildStep java @('-cp','r8.jar','com.android.tools.r8.D8','--min-api','28','--lib',$jar,'--output','dex','boat-code.jar','classes.jar','xz14.jar')
Invoke-BuildStep .\android-15\aapt2.exe @('compile','--dir','boat/res','-o','boat-res.zip')
Invoke-BuildStep .\android-15\aapt2.exe @('link','-I',$jar,'--manifest','boat/AndroidManifest.xml','-o','unsigned.apk','boat-res.zip')
Invoke-BuildStep python @('boat/assemble.py')
Invoke-BuildStep .\android-15\zipalign.exe @('-f','4','unsigned.apk','align.apk')
Invoke-BuildStep java @('-jar','android-15/lib/apksigner.jar','sign','--ks',$KeyStore,'--ks-pass','pass:android','--out','Boat_H2SO4.apk','align.apk')
Invoke-BuildStep java @('-jar','android-15/lib/apksigner.jar','verify','--verbose','--print-certs','Boat_H2SO4.apk')
Invoke-BuildStep .\android-15\zipalign.exe @('-c','4','Boat_H2SO4.apk')



