# Windows release build. Keep the signing identity between updates, outside the project.
param([switch]$Bundle)

$ErrorActionPreference = 'Stop'
$previousJava = $env:JAVA_HOME
$previousSdk = $env:ANDROID_HOME
Push-Location $PSScriptRoot
try {
    if (!$env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }
    if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
    $tools = "$env:ANDROID_HOME\build-tools\36.1.0"
    $target = if ($Bundle) { ':app:bundleRelease' } else { ':app:assembleRelease' }
    & .\gradlew.bat $target --console=plain
    if ($LASTEXITCODE) { throw 'Release build failed.' }

    $homeDir = "$env:LOCALAPPDATA\NotiNone"
    $store = "$homeDir\release.p12"
    $protected = "$homeDir\signing.dpapi"
    if (!(Test-Path -LiteralPath $protected)) {
        if (Test-Path -LiteralPath $store) { throw 'Restore the original signing.dpapi before signing.' }
        [void][IO.Directory]::CreateDirectory($homeDir)
        $random = [byte[]]::new(32)
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($random)
        $encrypted = [Security.Cryptography.ProtectedData]::Protect($random, $null, 'CurrentUser')
        [IO.File]::WriteAllBytes($protected, $encrypted)
    }
    $secret = [Security.Cryptography.ProtectedData]::Unprotect(
        [IO.File]::ReadAllBytes($protected), $null, 'CurrentUser')
    $env:NOTINONE_SIGNING_PASS = [Convert]::ToBase64String($secret)
    if (!(Test-Path -LiteralPath $store)) {
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $store -alias notinone `
            -storepass:env NOTINONE_SIGNING_PASS -storetype PKCS12 -keyalg RSA -keysize 3072 `
            -validity 10000 -dname 'CN=NotiNone'
        if ($LASTEXITCODE) { throw 'Could not create the signing key.' }
    }
    if ($Bundle) {
        $output = "$PSScriptRoot\app\build\outputs\bundle\release"
        $bundleFile = "$output\NotiNone.aab"
        $jarsigner = "$env:JAVA_HOME\bin\jarsigner.exe"
        & $jarsigner -keystore $store -storetype PKCS12 -storepass:env NOTINONE_SIGNING_PASS `
            -signedjar $bundleFile "$output\app-release.aab" notinone
        if ($LASTEXITCODE) { throw 'Could not sign the Android App Bundle.' }
        & $jarsigner -verify -strict -keystore $store -storetype PKCS12 `
            -storepass:env NOTINONE_SIGNING_PASS $bundleFile notinone
        if ($LASTEXITCODE) { throw 'Android App Bundle verification failed.' }
        Get-Item -LiteralPath $bundleFile
        return
    }

    $output = "$PSScriptRoot\app\build\outputs\apk\release"
    $apk = "$output\NotiNone.apk"
    & "$tools\apksigner.bat" sign --ks $store --ks-key-alias notinone --ks-pass env:NOTINONE_SIGNING_PASS `
        --v4-signing-enabled false --out $apk "$output\app-release-unsigned.apk"
    if ($LASTEXITCODE) { throw 'Could not sign the APK.' }
    & "$tools\apksigner.bat" verify --verbose $apk
    if ($LASTEXITCODE) { throw 'APK verification failed.' }
    Get-Item -LiteralPath $apk
} finally {
    $env:NOTINONE_SIGNING_PASS = $null
    $env:JAVA_HOME = $previousJava
    $env:ANDROID_HOME = $previousSdk
    Pop-Location
}
