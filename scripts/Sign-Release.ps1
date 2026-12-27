# Run with Windows PowerShell after :app:assembleRelease.
param([switch]$Initialize,[string]$KeyDir="$env:LOCALAPPDATA\ShiguangSigning")
$ErrorActionPreference='Stop'
if (!$env:JAVA_HOME -or !$env:ANDROID_HOME) {throw 'Set JAVA_HOME and ANDROID_HOME first.'}
$root=Split-Path -Parent $PSScriptRoot
$store=Join-Path $KeyDir "shiguang.p12"
$secret=Join-Path $KeyDir "signing.dpapi"
$pinFile=Join-Path $root "signer.sha256"
if ($Initialize) {
    if ((Test-Path $store) -or (Test-Path $secret) -or (Test-Path $pinFile)) {throw 'Existing signing identity. Do not regenerate.'}
    [void](New-Item -ItemType Directory -Force $KeyDir)
    $bytes=New-Object byte[] 36
    $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    $pass=ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
    ConvertFrom-SecureString $pass | Set-Content -Encoding ascii -LiteralPath $secret
}
$pass=Get-Content -LiteralPath $secret | ConvertTo-SecureString
$env:SG_SIGN_PASS=[Net.NetworkCredential]::new('local',$pass).Password
try {
    $tool="$env:JAVA_HOME\bin\keytool.exe"
    if ($Initialize) {
        & $tool -genkeypair -keystore $store -storetype PKCS12 -alias shiguang -keyalg RSA -keysize 4096 -validity 15000 -dname 'CN=Shiguang Android, O=Shiguang' -storepass:env SG_SIGN_PASS -keypass:env SG_SIGN_PASS -noprompt
        if ($LASTEXITCODE) {throw 'Key generation failed'}
    }
    $cert=Join-Path $KeyDir "public-cert.der"
    & $tool -exportcert -keystore $store -alias shiguang -storepass:env SG_SIGN_PASS -file $cert
    if ($LASTEXITCODE) {throw 'Cannot read signing certificate'}
    $pin=(Get-FileHash -LiteralPath $cert -Algorithm SHA256).Hash
    if ($Initialize) { $pin | Set-Content -Encoding ascii $pinFile; Write-Output "Created signing identity $pin"; return }
    if ($pin -ne (Get-Content $pinFile -Raw).Trim()) {throw 'Wrong signing identity'}
    $dir="$root\app\build\outputs\apk\release"
    $meta=Get-Content "$dir\output-metadata.json" -Raw | ConvertFrom-Json
    $v=$meta.elements[0].versionName
    if ($v -notmatch '^\d+\.\d+\.\d+$' -or $meta.applicationId -ne 'io.github.yuguangtongchen06.shiguang') {throw 'Unexpected build metadata'}
    $out="$root\release-output"
    [void](New-Item -ItemType Directory -Force $out)
    $apk="$out\Shiguang-$v.apk"
    $signer="$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat"
    & $signer sign --ks $store --ks-key-alias shiguang --ks-pass env:SG_SIGN_PASS --key-pass env:SG_SIGN_PASS --v4-signing-enabled false --out $apk "$dir\app-release-unsigned.apk"
    if ($LASTEXITCODE) {throw 'Signing failed'}
    & $signer verify --verbose --print-certs $apk
    if ($LASTEXITCODE) {throw 'Signature verification failed'}
    "$((Get-FileHash $apk).Hash.ToLower())  Shiguang-$v.apk" | Set-Content -Encoding ascii "$apk.sha256"
} finally { Remove-Item Env:SG_SIGN_PASS -ErrorAction SilentlyContinue }
