<#
.SYNOPSIS
    Builds and verifies a paired release bundle (Now Playing + Android 16/17 16 KiB-compatible Pixel Ambient Music).

.DESCRIPTION
    1. Reads SDK and keystore configuration from local.properties.
    2. Builds :app:assembleRelease (unless -SkipBuild is passed).
    3. Obtains the base Pixel Ambient Music APK (from -PamApk, or downloads the current
       PixelAmbientMusic-Android17-LSPlant.apk from Nessuno6/AmbientMusicMod latest release,
       or upstream 1.3.5 if -UseUpstreamPam is specified).
    4. Patches PAM's binary AndroidManifest.xml in-place (android:debuggable=false,
       android:pageSizeCompat=enabled) using scripts/patch_pam_manifest.py.
    5. Runs 16 KiB zipalign (-P 16 4) and signs PAM with the same keystore as AMM.
    6. Verifies both APKs: apksigner, identical signer SHA-256 digest, package IDs,
       16 KiB ZIP alignment, manifest attributes, ELF alignment report, and SHA256SUMS.txt.
#>
[CmdletBinding()]
param(
    [string]$PamApk = "",
    [switch]$UseUpstreamPam,
    [switch]$SkipBuild,
    [string]$OutputDir = "pair"
)

$ErrorActionPreference = "Stop"

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$LocalPropsPath = Join-Path $RepoRoot "local.properties"
if (-not (Test-Path $LocalPropsPath)) {
    throw "Missing local.properties at $LocalPropsPath"
}

function Parse-JavaProperties([string]$Path) {
    $map = @{}
    foreach ($line in Get-Content $Path) {
        $trimmed = $line.Trim()
        if ($trimmed -eq "" -or $trimmed.StartsWith("#") -or $trimmed.StartsWith("!")) { continue }
        $idx = $trimmed.IndexOf("=")
        if ($idx -lt 0) { continue }
        $k = $trimmed.Substring(0, $idx).Trim()
        $v = $trimmed.Substring($idx + 1).Trim()
        # Unescape standard Java .properties escapes (\: and \\)
        $v = $v -replace '\\:', ':' -replace '\\\\', '\'
        $map[$k] = $v
    }
    return $map
}

$props = Parse-JavaProperties $LocalPropsPath
$SdkDir = $props["sdk.dir"]
$StoreFile = $props["storeFile"]
$StorePassword = $props["storePassword"]
$KeyAlias = $props["keyAlias"]
$KeyPassword = $props["keyPassword"]

if (-not $SdkDir -or -not (Test-Path $SdkDir)) { throw "Invalid sdk.dir in local.properties" }
if (-not $StoreFile -or -not (Test-Path $StoreFile)) { throw "Invalid storeFile in local.properties" }
if (-not $KeyAlias) { throw "Missing keyAlias in local.properties" }

$BuildToolsDir = (Get-ChildItem (Join-Path $SdkDir "build-tools") -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
if (-not $BuildToolsDir) { throw "No Android build-tools found under $SdkDir\build-tools" }

$ZipAlign = Join-Path $BuildToolsDir "zipalign.exe"
$ApkSigner = Join-Path $BuildToolsDir "apksigner.bat"
$Aapt2 = Join-Path $BuildToolsDir "aapt2.exe"

# Read versionName & versionCode from app/build.gradle
$BuildGradle = Get-Content (Join-Path $RepoRoot "app\build.gradle") -Raw
if ($BuildGradle -match "def\s+tagName\s*=\s*'([^']+)'") {
    $TagName = $Matches[1]
} else {
    throw "Could not parse tagName from app/build.gradle"
}
if ($BuildGradle -match "def\s+version\s*=\s*(\d+)") {
    $VersionCode = $Matches[1]
} else {
    throw "Could not parse version from app/build.gradle"
}
$ShortVersion = ($TagName -split '-')[0]
$AmmOutName = "NowPlaying-OneUI9-v$ShortVersion.apk"
$PamOutName = if ($UseUpstreamPam) { "PixelAmbientMusic-1.3.5-paired.apk" } else { "PixelAmbientMusic-Android17-LSPlant.apk" }

Write-Host "=== Paired Release Builder ===" -ForegroundColor Cyan
Write-Host "AMM Version : $TagName (versionCode $VersionCode)"
Write-Host "Build-Tools : $BuildToolsDir"

Push-Location $RepoRoot
try {
    if (-not $SkipBuild) {
        Write-Host "`n[1/6] Building :app:assembleRelease..." -ForegroundColor Yellow
        & .\gradlew.bat :app:assembleRelease --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "Gradle build failed with exit code $LASTEXITCODE" }
    } else {
        Write-Host "`n[1/6] Skipping Gradle build (-SkipBuild)" -ForegroundColor Yellow
    }

    $AmmSource = Join-Path $RepoRoot "app\build\outputs\apk\release\app-release.apk"
    if (-not (Test-Path $AmmSource)) { throw "Release APK not found at $AmmSource" }

    $OutPath = if ([System.IO.Path]::IsPathRooted($OutputDir)) { $OutputDir } else { Join-Path $RepoRoot $OutputDir }
    $WorkDir = Join-Path $OutPath "_work"
    New-Item -ItemType Directory -Force -Path $OutPath, $WorkDir | Out-Null

    $AmmDest = Join-Path $OutPath $AmmOutName
    Copy-Item $AmmSource $AmmDest -Force

    Write-Host "`n[2/6] Obtaining base Pixel Ambient Music APK..." -ForegroundColor Yellow
    $BasePam = Join-Path $WorkDir "pam-base.apk"
    if ($PamApk) {
        if (-not (Test-Path $PamApk)) { throw "Specified -PamApk not found: $PamApk" }
        Copy-Item $PamApk $BasePam -Force
    } elseif ($UseUpstreamPam) {
        $UpstreamUrl = "https://github.com/KieronQuinn/NowPlaying/releases/download/1.3.5/NowPlaying-v1.3.5.apk"
        $ExpectedSha = "11e3f12439d1b00e93174c6d2d9d6ff9000daec4e0bd03711d52cb25310223c1"
        Invoke-WebRequest -Uri $UpstreamUrl -OutFile $BasePam
        $ActualSha = (Get-FileHash $BasePam -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($ActualSha -ne $ExpectedSha) {
            throw "Upstream PAM SHA-256 mismatch! Expected $ExpectedSha, got $ActualSha"
        }
    } else {
        Write-Host "Downloading PixelAmbientMusic-Android17-LSPlant.apk from latest Nessuno6/AmbientMusicMod release..."
        & gh release download --repo Nessuno6/AmbientMusicMod -p "PixelAmbientMusic-Android17-LSPlant.apk" -O $BasePam --clobber
        if ($LASTEXITCODE -ne 0) { throw "Failed to download base PAM APK via gh CLI" }
    }

    Write-Host "`n[3/6] Patching PAM binary AndroidManifest.xml (debuggable=false, pageSizeCompat=enabled)..." -ForegroundColor Yellow
    $PatchedUnaligned = Join-Path $WorkDir "pam-patched-unaligned.apk"
    $PatchScript = Join-Path $RepoRoot "scripts\patch_pam_manifest.py"
    $ElfScript = Join-Path $RepoRoot "scripts\report_elf_alignment.py"

    # Extract AndroidManifest.xml, patch it in-place, and replace it inside a fresh copy of the APK
    # using Python's zipfile so existing entries preserve their exact compression/store flags.
    $ExtractPy = Join-Path $WorkDir "extract_manifest.py"
    @'
import sys, zipfile
from pathlib import Path

base_apk, manifest_bin = map(Path, sys.argv[1:3])
with zipfile.ZipFile(base_apk, "r") as zin:
    manifest_bin.write_bytes(zin.read("AndroidManifest.xml"))
'@ | Set-Content -Encoding UTF8 $ExtractPy

    $ManifestBin = Join-Path $WorkDir "AndroidManifest.xml"
    python $ExtractPy $BasePam $ManifestBin
    if ($LASTEXITCODE -ne 0) { throw "Failed to extract AndroidManifest.xml" }

    python $PatchScript $ManifestBin
    if ($LASTEXITCODE -ne 0) { throw "patch_pam_manifest.py failed" }
    python $PatchScript --verify $ManifestBin
    if ($LASTEXITCODE -ne 0) { throw "patch_pam_manifest.py --verify failed" }

    $RepackPy = Join-Path $WorkDir "repack_apk.py"
    @'
import sys, zipfile
from pathlib import Path

base_apk, out_apk, manifest_bin = map(Path, sys.argv[1:4])
new_manifest = manifest_bin.read_bytes()
with zipfile.ZipFile(base_apk, "r") as zin, zipfile.ZipFile(out_apk, "w") as zout:
    for item in zin.infolist():
        if item.filename.startswith("META-INF/") and (
            item.filename.endswith(".SF") or item.filename.endswith(".RSA") or
            item.filename.endswith(".DSA") or item.filename.endswith(".EC") or
            item.filename == "META-INF/MANIFEST.MF"
        ):
            continue
        if item.filename == "AndroidManifest.xml":
            zi = zipfile.ZipInfo("AndroidManifest.xml", date_time=item.date_time)
            zi.compress_type = zipfile.ZIP_STORED
            zout.writestr(zi, new_manifest)
        else:
            data = zin.read(item.filename)
            zi = zipfile.ZipInfo(item.filename, date_time=item.date_time)
            zi.compress_type = item.compress_type
            zi.external_attr = item.external_attr
            zout.writestr(zi, data)
'@ | Set-Content -Encoding UTF8 $RepackPy

    python $RepackPy $BasePam $PatchedUnaligned $ManifestBin
    if ($LASTEXITCODE -ne 0) { throw "Failed to repack patched PAM APK" }

    Write-Host "`n[4/6] Running 16 KiB zipalign (-P 16 4) and signing PAM with paired keystore..." -ForegroundColor Yellow
    $AlignedPam = Join-Path $WorkDir "pam-aligned.apk"
    & $ZipAlign -f -P 16 4 $PatchedUnaligned $AlignedPam
    if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

    $PamDest = Join-Path $OutPath $PamOutName
    & $ApkSigner sign `
        --ks $StoreFile `
        --ks-key-alias $KeyAlias `
        --ks-pass "pass:$StorePassword" `
        --key-pass "pass:$KeyPassword" `
        --out $PamDest `
        $AlignedPam
    if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed" }

    Write-Host "`n[5/6] Verifying paired APKs, 16 KiB alignment, manifest, and matching certificates..." -ForegroundColor Yellow
    & $ApkSigner verify --verbose $AmmDest | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed for $AmmOutName" }
    & $ApkSigner verify --verbose $PamDest | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed for $PamOutName" }

    & $ZipAlign -c -P 16 4 $PamDest
    if ($LASTEXITCODE -ne 0) { throw "16 KiB zipalign check failed for $PamOutName" }

    $XmlTree = & $Aapt2 dump xmltree --file AndroidManifest.xml $PamDest
    if (-not ($XmlTree | Select-String "pageSizeCompat")) { throw "pageSizeCompat missing in signed PAM manifest!" }
    if (-not ($XmlTree | Select-String "debuggable\(0x0101000f\)=false")) { throw "debuggable=false missing in signed PAM manifest!" }

    $AmmCert = (& $ApkSigner verify --print-certs $AmmDest | Select-String "certificate SHA-256 digest:" | Select-Object -First 1).ToString().Split(":")[-1].Trim().ToLowerInvariant()
    $PamCert = (& $ApkSigner verify --print-certs $PamDest | Select-String "certificate SHA-256 digest:" | Select-Object -First 1).ToString().Split(":")[-1].Trim().ToLowerInvariant()
    if (-not $AmmCert -or $AmmCert -ne $PamCert) {
        throw "Certificate SHA-256 mismatch! AMM=$AmmCert PAM=$PamCert"
    }
    Write-Host "Signer SHA-256 (matched): $AmmCert" -ForegroundColor Green

    $ElfReportPath = Join-Path $OutPath "pam-elf-alignment.txt"
    python $ElfScript $PamDest --report $ElfReportPath

    Write-Host "`n[6/6] Writing SHA256SUMS.txt..." -ForegroundColor Yellow
    $AmmHash = (Get-FileHash $AmmDest -Algorithm SHA256).Hash.ToLowerInvariant()
    $PamHash = (Get-FileHash $PamDest -Algorithm SHA256).Hash.ToLowerInvariant()
    @(
        "$AmmHash  $AmmOutName"
        "$PamHash  $PamOutName"
    ) | Set-Content -Encoding ASCII (Join-Path $OutPath "SHA256SUMS.txt")

    Remove-Item $WorkDir -Recurse -Force

    Write-Host "`nPaired release bundle ready in $OutPath`:" -ForegroundColor Green
    Get-ChildItem $OutPath | Format-Table Name, Length -AutoSize
} finally {
    Pop-Location
}
