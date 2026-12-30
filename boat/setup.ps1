# Run from the folder containing boat/ in PowerShell 7 with JDK 25 and Python 3.11+.
$ErrorActionPreference='Stop'
function Get-VerifiedFile($url,$path,$digest) {
    if (!(Test-Path -LiteralPath $path)) {
        & curl.exe -fsSL --retry 2 $url -o $path
        if ($LASTEXITCODE) { throw $url }
    }
    if ($digest -and (Get-FileHash $path).Hash -ne $digest) { throw "Mismatch: $path" }
}
Get-VerifiedFile https://github.com/PojavLauncherTeam/PojavLauncher/releases/download/gladiolus/PojavLauncher.apk pj.apk CC8479E1600E3A094D2184BBB88B19809CE41A0F8F7882AEFD4527C9D032FC56
Get-VerifiedFile https://dl.google.com/android/repository/build-tools_r35_windows.zip bt.zip 5753C679A1B90BCF6FBC9945A2CE39DFB9E74F1DF0831A1E1866AE5B594326F0
Get-VerifiedFile https://dl.google.com/android/repository/platform-36_r02.zip plat36.zip 37607369A28C5B640B3A7998868D45898EBCB777565A0E85F9ACF36F29631D2E
Get-VerifiedFile https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.7.18/r8-8.7.18.jar r8.jar 58366F77067207C39A17D469DE7B05701D2877212A9C55201BCB0AF43E59E903
Get-VerifiedFile https://repo.maven.apache.org/maven2/com/bytedance/bytehook/1.0.9/bytehook-1.0.9.aar bh.aar 9862A13C2669F22BFD91DF0F109A7687F74585EDC7772E90ED19C89FD0A905D5
Get-VerifiedFile https://github.com/FCL-Team/FoldCraftLauncher/releases/download/1.3.5.5/FCL-release-1.3.5.5-arm64-v8a.apk fcl.apk 92F09B7FDC61C18C58D2133B076A66C86E0BB09D50AD6C14D4A0AE9DF36E57B5
Get-VerifiedFile https://github.com/adoptium/temurin8-binaries/releases/download/jdk8u514-b01/OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip unpack.zip 24C1162DA5716DC261A57544A9A97AB302F5B3BD425EBEA68769A39A29AF3EFE
Get-VerifiedFile https://repo.maven.apache.org/maven2/org/tukaani/xz/1.10/xz-1.10.jar xz14.jar 95C63C1A55B22DD6453890A419CC1A640F790BBF7D8AE82DB1E30AEFEFB08888
tar.exe -xf unpack.zip
tar.exe -xf bt.zip
tar.exe -xf plat36.zip
tar.exe -xf bh.aar classes.jar
if (!(Test-Path test.p12)) {
    keytool -genkeypair -alias demo -keyalg RSA -keysize 2048 -validity 3650 -keystore test.p12 -storepass android -dname 'CN=Local Menu Test'
    if ($LASTEXITCODE) { throw 'keytool' }
}
javac --release 17 -d bootclasses boat/boot/org/mcpel/launcher/h2so4/boot/Start.java
if ($LASTEXITCODE) { throw 'bridge' }
if ($env:BOAT_SLIM -eq '1') {
    # Pin the exact published archives, including ZIP metadata, for import verification.
    $release = Get-Content -Raw boat/runtime-release.json | ConvertFrom-Json
    New-Item -Type Directory -Force runtime-archives | Out-Null
    foreach ($level in 8,17,21,25) {
        $name = "java$level.zip"
        Get-VerifiedFile "https://github.com/ChlorineAya2/Boat-H2SO4-Runtimes/releases/download/$($release.tag)/$name" "runtime-archives/$name" $release.files.$name.sha256
    }
} else {
    python boat/runtimes.py
    if ($LASTEXITCODE) { throw 'prepare' }
}
& ./boat/build.ps1

