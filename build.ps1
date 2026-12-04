# Rumbland APK Build - manuelle Toolchain (kein Gradle noetig)
# Aufruf: powershell -File build.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk = Join-Path $root 'android-sdk'
$bt = Join-Path $sdk 'build-tools\34.0.0'
$plat = Join-Path $sdk 'platforms\android-34\android.jar'
$aarClasses = Join-Path $root 'app\libs\aar-x\classes'
$media3Jar = Join-Path $root 'app\libs\media3-all.jar'
$okhttpJar = Join-Path $root 'app\libs\okhttp-3.12.13.jar'
$okioJar = Join-Path $root 'app\libs\okio-1.17.2.jar'
$hevAar = Join-Path $root 'app\libs\hev-socks5-tunnel.aar'
$src = Join-Path $root 'app\src'
$assets = Join-Path $root 'app\assets'
$out = Join-Path $root 'out'
$classes = Join-Path $out 'classes'
$dexdir = Join-Path $out 'dex'

New-Item -ItemType Directory -Force -Path $classes, $dexdir, $assets | Out-Null

Write-Host '[1/6] aapt2 link (Manifest -> base.apk)' -ForegroundColor Cyan
& (Join-Path $bt 'aapt2.exe') link -o (Join-Path $out 'base.apk') -I $plat `
    --manifest (Join-Path $root 'app\AndroidManifest.xml') --min-sdk-version 26 --target-sdk-version 34
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Write-Host '[2/6] javac' -ForegroundColor Cyan
$javaFiles = Get-ChildItem -Recurse -Filter *.java $src | ForEach-Object { $_.FullName }
& 'C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot\bin\javac.exe' `
    -source 8 -target 8 -nowarn -encoding UTF-8 `
    -cp "$plat;$aarClasses;$media3Jar;$okhttpJar;$okioJar" -d $classes @javaFiles
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

Write-Host '[3/6] d8 (dex)' -ForegroundColor Cyan
$classFiles = Get-ChildItem -Recurse -Filter *.class $classes | ForEach-Object { $_.FullName }
# Argfile noetig: cmd-Zeilenlimit (8191) sonst bei vielen Klassen
$d8args = Join-Path $out 'd8.args'
$lines = @('--release', '--min-api', '26', '--lib', $plat, '--output', $dexdir,
           '--classpath', $plat)
$lines += $classFiles
$lines += $hevAar
$lines += $media3Jar
$lines += $okhttpJar
$lines += $okioJar
Set-Content -Path $d8args -Value $lines -Encoding ASCII
& 'C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot\bin\java.exe' `
    -cp (Join-Path $bt 'lib\d8.jar') com.android.tools.r8.D8 "@$d8args"
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

Write-Host '[4/6] APK zusammenstellen' -ForegroundColor Cyan
$unsigned = Join-Path $out 'rumbland-unsigned.apk'
Copy-Item (Join-Path $out 'base.apk') $unsigned -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unsigned, 'Update')
try {
    Get-ChildItem (Join-Path $dexdir 'classes*.dex') | ForEach-Object {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $zip, $_.FullName, $_.Name,
            [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
    # native libs (uncompressed - Android braucht sie so fuer extractNativeLibs=false)
    $jniDir = Join-Path $root 'app\libs\aar-x\jni'
    if (Test-Path $jniDir) {
        Get-ChildItem -Recurse -File $jniDir | ForEach-Object {
            $rel = 'lib/' + $_.FullName.Substring($jniDir.Length + 1).Replace('\', '/')
            $e = $zip.CreateEntry($rel, [System.IO.Compression.CompressionLevel]::NoCompression)
            $es = $e.Open()
            $fs = [System.IO.File]::OpenRead($_.FullName)
            $fs.CopyTo($es)
            $fs.Close(); $es.Close()
        }
    }
    if (Test-Path $assets) {
        Get-ChildItem -Recurse -File $assets | ForEach-Object {
            $rel = 'assets/' + $_.FullName.Substring($assets.Length + 1).Replace('\', '/')
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                $zip, $_.FullName, $rel, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
    }
} finally { $zip.Dispose() }

Write-Host '[5/6] zipalign' -ForegroundColor Cyan
$aligned = Join-Path $out 'rumbland-aligned.apk'
& (Join-Path $bt 'zipalign.exe') -f -p 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '[6/6] signieren' -ForegroundColor Cyan
$ks = Join-Path $out 'debug.keystore'
if (-not (Test-Path $ks)) {
    cmd /c "`"C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot\bin\keytool.exe`" -genkeypair -keystore `"$ks`" -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname `"CN=Rumbland Debug,O=Rumbland,C=DE`" 2>nul"
}
$signed = Join-Path $root 'Rumbland.apk'
& (Join-Path $bt 'apksigner.bat') sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out $signed $aligned
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }
& (Join-Path $bt 'apksigner.bat') verify --print-certs $signed | Select-Object -First 2

Write-Host ''
Write-Host "FERTIG: $signed" -ForegroundColor Green
(Get-Item $signed).Length / 1MB
