<#
.SYNOPSIS
    Starts the Tab5a local development stack on Windows (Docker MinIO + ADB reverse + Spring Boot backend).

.DESCRIPTION
    Performs pre-flight validation of Docker and required untracked local/secret files,
    starts Docker Compose services (tab5a-minio + minio-init), configures adb reverse
    port forwarding for ports 8080 (backend) and 9000 (MinIO), loads backend/.env into
    the current PowerShell process environment, and starts the Spring Boot backend via mvnw.cmd.

.PARAMETER Clean
    Runs '.\mvnw.cmd clean spring-boot:run' to wipe stale target/ files (e.g., old Flyway migrations).

.PARAMETER ResetDb
    Runs 'docker compose down -v' before 'docker compose up -d' to wipe Docker volumes.

.PARAMETER SkipAdb
    Skips automatic 'adb reverse' port forwarding for ports 8080 and 9000.

.PARAMETER DeviceId
    Optional ADB device serial passed to 'adb -s <DeviceId>' when multiple devices/emulators are connected.

.EXAMPLE
    .\scripts\run-dev.ps1

.EXAMPLE
    .\scripts\run-dev.ps1 -Clean -DeviceId "emulator-5554"

.EXAMPLE
    .\scripts\run-dev.ps1 -ResetDb -SkipAdb
#>
[CmdletBinding()]
param(
    [switch]$Clean,
    [switch]$ResetDb,
    [switch]$SkipAdb,
    [string]$DeviceId
)

# Keep native command stderr from raising terminating errors in Windows PowerShell 5.1;
# every native command checks $LASTEXITCODE explicitly.
$ErrorActionPreference = 'Continue'

# ---------------------------------------------------------------------------
# Color-coded logging helpers
# ---------------------------------------------------------------------------
function Write-Step {
    param([string]$Message)
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Write-Ok {
    param([string]$Message)
    Write-Host "  [OK]   $Message" -ForegroundColor Green
}

function Write-Info {
    param([string]$Message)
    Write-Host "  [INFO] $Message" -ForegroundColor Gray
}

function Write-Warn {
    param([string]$Message)
    Write-Host "  [WARN] $Message" -ForegroundColor Yellow
}

function Write-Fail {
    param([string]$Message)
    Write-Host "  [FAIL] $Message" -ForegroundColor Red
}

# ---------------------------------------------------------------------------
# Resolve repository paths relative to this script
# ---------------------------------------------------------------------------
$RepoRoot          = Split-Path -Parent $PSScriptRoot
$BackendDir        = Join-Path $RepoRoot 'backend'
$EnvFile           = Join-Path $BackendDir '.env'
$FirebaseKeyFile   = Join-Path $RepoRoot 'secrets\firebase-key.json'
$GoogleServices    = Join-Path $RepoRoot 'mobile\app\google-services.json'
$LocalProperties   = Join-Path $RepoRoot 'mobile\local.properties'
$MvnwCmd           = Join-Path $BackendDir 'mvnw.cmd'

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  Tab5a Local Dev Runner (Windows PowerShell)" -ForegroundColor Cyan
Write-Host "  Repo: $RepoRoot" -ForegroundColor DarkCyan
Write-Host "============================================================" -ForegroundColor Cyan

# ---------------------------------------------------------------------------
# Helper: Locate adb.exe
# ---------------------------------------------------------------------------
function Find-AdbExecutable {
    $fromPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($fromPath -and (Test-Path -LiteralPath $fromPath.Source)) {
        return $fromPath.Source
    }

    $candidates = @()
    if ($env:ANDROID_HOME) {
        $candidates += (Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe')
    }
    if ($env:ANDROID_SDK_ROOT) {
        $candidates += (Join-Path $env:ANDROID_SDK_ROOT 'platform-tools\adb.exe')
    }
    if ($env:LOCALAPPDATA) {
        $candidates += (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe')
    }

    # Fallback: read sdk.dir from mobile/local.properties
    if (Test-Path -LiteralPath $LocalProperties) {
        $sdkLine = Get-Content -LiteralPath $LocalProperties |
            Where-Object { $_ -match '^\s*sdk\.dir\s*=\s*(.+)$' } |
            Select-Object -First 1
        if ($sdkLine -and $sdkLine -match '^\s*sdk\.dir\s*=\s*(.+)$') {
            $rawSdkDir = $matches[1].Trim()
            $unescaped = $rawSdkDir -replace '\\:', ':' -replace '\\\\', '\'
            $candidates += (Join-Path $unescaped 'platform-tools\adb.exe')
        }
    }

    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) {
            return $candidate
        }
    }

    return $null
}

# ---------------------------------------------------------------------------
# 1. Pre-flight checks
# ---------------------------------------------------------------------------
Write-Step "Running pre-flight checks..."
$preflightFailures = 0

# Check 1: Docker CLI & daemon
$dockerCmd = Get-Command docker -ErrorAction SilentlyContinue
if (-not $dockerCmd) {
    Write-Fail "Docker CLI not found in PATH."
    Write-Host "         Fix: Install Docker Desktop for Windows and start it before running this script." -ForegroundColor DarkYellow
    $preflightFailures++
} else {
    & docker info *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Fail "Docker daemon is not running."
        Write-Host "         Fix: Open Docker Desktop, wait until the engine is running, then re-run this script." -ForegroundColor DarkYellow
        $preflightFailures++
    } else {
        Write-Ok "Docker daemon is running."
    }
}

# Check 2: backend/.env
if (-not (Test-Path -LiteralPath $EnvFile)) {
    Write-Fail "Missing required file: backend\.env"
    Write-Host "         Fix: Copy-Item backend\.env.example backend\.env" -ForegroundColor DarkYellow
    Write-Host "              Then edit backend\.env with your local MySQL password and MinIO credentials (minioadmin / minioadmin)." -ForegroundColor DarkYellow
    $preflightFailures++
} else {
    Write-Ok "Found backend\.env"
}

# Check 3: secrets/firebase-key.json
if (-not (Test-Path -LiteralPath $FirebaseKeyFile)) {
    Write-Fail "Missing required file: secrets\firebase-key.json"
    Write-Host "         Fix: Firebase Console -> Project Settings -> Service accounts -> Generate new private key" -ForegroundColor DarkYellow
    Write-Host "              Save the downloaded JSON file to: $FirebaseKeyFile" -ForegroundColor DarkYellow
    $preflightFailures++
} else {
    Write-Ok "Found secrets\firebase-key.json"
}

# Check 4: mobile/app/google-services.json
if (-not (Test-Path -LiteralPath $GoogleServices)) {
    Write-Fail "Missing required file: mobile\app\google-services.json"
    Write-Host "         Fix: Firebase Console -> Project Settings -> Your apps -> com.tab5a.mobile -> Download google-services.json" -ForegroundColor DarkYellow
    Write-Host "              Save it to: $GoogleServices" -ForegroundColor DarkYellow
    $preflightFailures++
} else {
    Write-Ok "Found mobile\app\google-services.json"
}

# Check 5: mobile/local.properties
if (-not (Test-Path -LiteralPath $LocalProperties)) {
    Write-Fail "Missing required file: mobile\local.properties"
    Write-Host "         Fix: Open mobile/ in Android Studio/IntelliJ, OR run:" -ForegroundColor DarkYellow
    Write-Host '              $p = ($env:LOCALAPPDATA + "\Android\Sdk") -replace "\\", "\\" -replace ":", "\:"' -ForegroundColor DarkYellow
    Write-Host '              Set-Content -Path mobile\local.properties -Value "sdk.dir=$p" -Encoding ASCII' -ForegroundColor DarkYellow
    $preflightFailures++
} else {
    Write-Ok "Found mobile\local.properties"
}

if ($preflightFailures -gt 0) {
    Write-Host ""
    Write-Fail "Pre-flight check failed ($preflightFailures issue(s) found). Fix the items above and retry."
    Write-Host "         See RUN_GUIDE.md for complete setup instructions." -ForegroundColor DarkYellow
    exit 1
}

# ---------------------------------------------------------------------------
# 2. Start Docker Compose services (MinIO + bucket init)
# ---------------------------------------------------------------------------
Write-Step "Starting Docker Compose services..."
Push-Location $RepoRoot
try {
    if ($ResetDb) {
        Write-Warn "-ResetDb enabled: wiping Docker Compose volumes ('docker compose down -v')..."
        Write-Info "Note: If MySQL runs locally outside Docker, drop/recreate the 'tab5a' DB manually if schema reset is also needed."
        & docker compose down -v
        if ($LASTEXITCODE -ne 0) {
            Write-Fail "'docker compose down -v' failed with exit code $LASTEXITCODE."
            exit $LASTEXITCODE
        }
    }

    & docker compose up -d
    if ($LASTEXITCODE -ne 0) {
        Write-Fail "'docker compose up -d' failed with exit code $LASTEXITCODE."
        exit $LASTEXITCODE
    }

    # Verify tab5a-minio container is actually running
    $minioRunning = $false
    for ($attempt = 1; $attempt -le 5; $attempt++) {
        $runningState = (& docker inspect -f '{{.State.Running}}' tab5a-minio 2>$null)
        if ($LASTEXITCODE -eq 0 -and ($runningState -join '').Trim() -eq 'true') {
            $minioRunning = $true
            break
        }
        Start-Sleep -Seconds 1
    }

    & docker compose ps

    if (-not $minioRunning) {
        Write-Fail "Container 'tab5a-minio' is not running. Check logs with: docker compose logs minio"
        exit 1
    }

    Write-Ok "Docker services are up (MinIO API: http://localhost:9000 | Console: http://localhost:9001)."
} finally {
    Pop-Location
}

# ---------------------------------------------------------------------------
# 3. Configure ADB reverse port forwarding (8080 & 9000)
# ---------------------------------------------------------------------------
if ($SkipAdb) {
    Write-Step "Skipping ADB reverse setup (-SkipAdb specified)."
} else {
    Write-Step "Configuring ADB reverse port forwarding (8080 -> backend, 9000 -> MinIO)..."
    $adbPath = Find-AdbExecutable

    if (-not $adbPath) {
        Write-Warn "Could not find adb.exe in PATH or '$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe'."
        Write-Warn "Continuing without adb reverse. See RUN_GUIDE.md Troubleshooting #6 if running on a device."
    } else {
        Write-Info "Using adb: $adbPath"
        $rawDevices = @(& $adbPath devices 2>$null)

        $onlineDevices = @()
        $otherDevices  = @()
        foreach ($line in $rawDevices) {
            if ($line -match '^\s*(\S+)\s+device\s*$') {
                $onlineDevices += $matches[1]
            } elseif ($line -match '^\s*(\S+)\s+(unauthorized|offline)\s*$') {
                $otherDevices += "$($matches[1]) ($($matches[2]))"
            }
        }

        if ($otherDevices.Count -gt 0) {
            Write-Warn "Detected non-ready ADB device(s): $($otherDevices -join ', '). Accept the USB/Wireless debugging prompt on the device."
        }

        $targetDevice = $null
        if ($DeviceId) {
            $targetDevice = $DeviceId
            if ($onlineDevices -notcontains $DeviceId) {
                Write-Warn "Specified -DeviceId '$DeviceId' was not listed as online in 'adb devices'; attempting reverse anyway..."
            }
        } elseif ($onlineDevices.Count -eq 0) {
            Write-Warn "No online Android device/emulator detected. Skipping adb reverse."
            Write-Info "Once connected, run: adb reverse tcp:8080 tcp:8080; adb reverse tcp:9000 tcp:9000"
        } elseif ($onlineDevices.Count -gt 1) {
            Write-Warn "Multiple ADB devices detected ($($onlineDevices -join ', ')) and -DeviceId was not specified."
            Write-Warn "Skipping adb reverse to avoid ambiguity. Re-run with -DeviceId <id>, or run manually:"
            Write-Info "  adb -s <DEVICE_ID> reverse tcp:8080 tcp:8080"
            Write-Info "  adb -s <DEVICE_ID> reverse tcp:9000 tcp:9000"
        } else {
            $targetDevice = $onlineDevices[0]
        }

        if ($targetDevice) {
            $reverseOk = $true
            foreach ($port in @(8080, 9000)) {
                & $adbPath -s $targetDevice reverse "tcp:$port" "tcp:$port" *> $null
                if ($LASTEXITCODE -ne 0) {
                    Write-Warn "Failed to forward port $port on device '$targetDevice'."
                    $reverseOk = $false
                }
            }
            if ($reverseOk) {
                Write-Ok "Forwarded tcp:8080 and tcp:9000 to device '$targetDevice'."
            }
        }
    }
}

# ---------------------------------------------------------------------------
# 4. Load backend/.env into current PowerShell process environment
# ---------------------------------------------------------------------------
Write-Step "Loading environment variables from backend\.env..."
$loadedCount = 0
$placeholderWarnings = @()

Get-Content -LiteralPath $EnvFile | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith('#')) {
        return
    }

    # Allow optional leading 'export ' prefix
    if ($line -match '^export\s+(.+)$') {
        $line = $matches[1].Trim()
    }

    # Split on the FIRST '=' only so JDBC URLs containing '=' stay intact
    if ($line -match '^([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
        $key = $matches[1].Trim()
        $val = $matches[2].Trim()

        # Strip matching surrounding single or double quotes
        if (($val.Length -ge 2) -and (
                ($val.StartsWith('"') -and $val.EndsWith('"')) -or
                ($val.StartsWith("'") -and $val.EndsWith("'"))
            )) {
            $val = $val.Substring(1, $val.Length - 2)
        }

        [Environment]::SetEnvironmentVariable($key, $val, 'Process')
        $loadedCount++

        if ($val -in @('your_mysql_password_here', 'your-access-key-here', 'your-secret-key-here')) {
            $placeholderWarnings += $key
        }
    }
}

Write-Ok "Loaded $loadedCount environment variable(s) from backend\.env."
if ($placeholderWarnings.Count -gt 0) {
    Write-Warn "Placeholder value(s) detected in backend\.env for: $($placeholderWarnings -join ', ')."
    Write-Warn "For local Docker MinIO, set AWS_ACCESS_KEY_ID=minioadmin and AWS_SECRET_ACCESS_KEY=minioadmin."
}

# ---------------------------------------------------------------------------
# 5. Start Spring Boot backend
# ---------------------------------------------------------------------------
if (-not (Test-Path -LiteralPath $MvnwCmd)) {
    Write-Fail "Maven wrapper not found at: $MvnwCmd"
    exit 1
}

# Strongly type as [string[]] so PowerShell does not unwrap the single-element array
# into a scalar [string] (which splatting '@mavenArgs' would split into individual characters).
[string[]]$mavenArgs = if ($Clean) { @('clean', 'spring-boot:run') } else { @('spring-boot:run') }
Write-Step "Starting Tab5a Spring Boot backend (.\mvnw.cmd $($mavenArgs -join ' '))..."
Write-Info "Press Ctrl+C to stop the backend."

Push-Location $BackendDir
try {
    & .\mvnw.cmd @mavenArgs
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
}

exit $exitCode
