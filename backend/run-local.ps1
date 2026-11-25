$ErrorActionPreference = 'Stop'
$workspaceRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $workspaceRoot

$maven = $env:MAVEN_CMD
if ([string]::IsNullOrWhiteSpace($maven)) {
    $maven = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
}
if ([string]::IsNullOrWhiteSpace($maven)) {
    $maven = Join-Path $env:TEMP 'skillswap-maven-3.9.9\apache-maven-3.9.9\bin\mvn.cmd'
}
if (-not (Test-Path $maven)) {
    throw 'Maven was not found. Install Maven or set MAVEN_CMD to the path of mvn.cmd.'
}

$securePassword = Read-Host 'Enter your local MySQL root password (input is hidden)' -AsSecureString
$secureAdminSetupKey = Read-Host 'Choose an admin sign-up setup key (input is hidden; leave blank to disable admin sign-up)' -AsSecureString
$passwordPointer = [IntPtr]::Zero
$adminSetupKeyPointer = [IntPtr]::Zero
try {
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    if ($secureAdminSetupKey.Length -gt 0) {
        $adminSetupKeyPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureAdminSetupKey)
        $env:SKILLSWAP_ADMIN_SETUP_KEY = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($adminSetupKeyPointer)
    } else {
        Remove-Item Env:SKILLSWAP_ADMIN_SETUP_KEY -ErrorAction SilentlyContinue
    }
    $env:DB_HOST = 'localhost'
    $env:DB_PORT = '3306'
    $env:DB_NAME = 'SkillSwap'
    $env:DB_USERNAME = 'root'
    $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    $env:SKILLSWAP_SEED_DEMO_DATA = 'true'

    & $maven -f 'backend\pom.xml' spring-boot:run
    exit $LASTEXITCODE
}
finally {
    if ($passwordPointer -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }
    if ($adminSetupKeyPointer -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($adminSetupKeyPointer)
    }
    $securePassword.Dispose()
    $secureAdminSetupKey.Dispose()
    Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:SKILLSWAP_ADMIN_SETUP_KEY -ErrorAction SilentlyContinue
    Remove-Item Env:SKILLSWAP_SEED_DEMO_DATA -ErrorAction SilentlyContinue
}
