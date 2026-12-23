#!/usr/bin/env bash
# =============================================================================
# Tab5a Local Dev Runner (Linux / Bash)
#
# Performs pre-flight checks for Docker and required untracked local/secret
# files, starts Docker Compose services (tab5a-minio + minio-init), configures
# adb reverse port forwarding (8080 -> backend, 9000 -> MinIO), safely exports
# variables from backend/.env, and starts the Spring Boot backend via ./mvnw.
#
# First-time setup:
#   chmod +x scripts/run-dev.sh
# =============================================================================
set -euo pipefail

# -----------------------------------------------------------------------------
# Default CLI options
# -----------------------------------------------------------------------------
CLEAN=false
RESET_DB=false
SKIP_ADB=false
DEVICE_ID=""

# -----------------------------------------------------------------------------
# Color-coded logging helpers
# -----------------------------------------------------------------------------
if [[ -t 1 && -z "${NO_COLOR:-}" ]]; then
    C_RESET='\033[0m'
    C_CYAN='\033[0;36m'
    C_GREEN='\033[0;32m'
    C_YELLOW='\033[1;33m'
    C_RED='\033[0;31m'
    C_GRAY='\033[0;90m'
else
    C_RESET=''
    C_CYAN=''
    C_GREEN=''
    C_YELLOW=''
    C_RED=''
    C_GRAY=''
fi

log_step() { printf '\n%b==> %s%b\n' "$C_CYAN" "$1" "$C_RESET"; }
log_ok()   { printf '  %b[OK]%b   %s\n' "$C_GREEN" "$C_RESET" "$1"; }
log_info() { printf '  %b[INFO]%b %s\n' "$C_GRAY" "$C_RESET" "$1"; }
log_warn() { printf '  %b[WARN]%b %s\n' "$C_YELLOW" "$C_RESET" "$1"; }
log_fail() { printf '  %b[FAIL]%b %s\n' "$C_RED" "$C_RESET" "$1"; }

# -----------------------------------------------------------------------------
# Usage / Help
# -----------------------------------------------------------------------------
usage() {
    cat <<'EOF'
Usage: ./scripts/run-dev.sh [OPTIONS]

Starts the Tab5a local development stack (Docker MinIO + ADB reverse + Spring Boot backend).

Options:
  --clean           Run './mvnw clean spring-boot:run' to wipe stale target/ files
  --reset-db        Run 'docker compose down -v' before 'docker compose up -d'
  --skip-adb        Skip automatic 'adb reverse' setup for ports 8080 and 9000
  --device <id>     Target a specific ADB device serial (passes '-s <id>' to adb)
  -h, --help        Show this help message and exit

Examples:
  ./scripts/run-dev.sh
  ./scripts/run-dev.sh --clean --device emulator-5554
  ./scripts/run-dev.sh --reset-db --skip-adb
EOF
}

# -----------------------------------------------------------------------------
# Parse arguments
# -----------------------------------------------------------------------------
while [[ $# -gt 0 ]]; do
    case "$1" in
        --clean)
            CLEAN=true
            shift
            ;;
        --reset-db)
            RESET_DB=true
            shift
            ;;
        --skip-adb)
            SKIP_ADB=true
            shift
            ;;
        --device)
            if [[ $# -lt 2 || -z "${2:-}" ]]; then
                log_fail "Option '--device' requires a device ID argument."
                usage
                exit 1
            fi
            DEVICE_ID="$2"
            shift 2
            ;;
        --device=*)
            DEVICE_ID="${1#*=}"
            if [[ -z "$DEVICE_ID" ]]; then
                log_fail "Option '--device=' requires a non-empty device ID."
                usage
                exit 1
            fi
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            log_fail "Unknown option: $1"
            usage
            exit 1
            ;;
    esac
done

# -----------------------------------------------------------------------------
# Resolve repository paths relative to this script
# -----------------------------------------------------------------------------
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd)"
BACKEND_DIR="$REPO_ROOT/backend"
ENV_FILE="$BACKEND_DIR/.env"
FIREBASE_KEY_FILE="$REPO_ROOT/secrets/firebase-key.json"
GOOGLE_SERVICES_FILE="$REPO_ROOT/mobile/app/google-services.json"
LOCAL_PROPERTIES_FILE="$REPO_ROOT/mobile/local.properties"
MVNW_SCRIPT="$BACKEND_DIR/mvnw"

printf '%b============================================================%b\n' "$C_CYAN" "$C_RESET"
printf '%b  Tab5a Local Dev Runner (Linux / Bash)%b\n' "$C_CYAN" "$C_RESET"
printf '%b  Repo: %s%b\n' "$C_CYAN" "$REPO_ROOT" "$C_RESET"
printf '%b============================================================%b\n' "$C_CYAN" "$C_RESET"

# -----------------------------------------------------------------------------
# Helper: Trim leading and trailing whitespace (pure Bash)
# -----------------------------------------------------------------------------
trim() {
    local s="$1"
    s="${s#"${s%%[![:space:]]*}"}"
    s="${s%"${s##*[![:space:]]}"}"
    printf '%s' "$s"
}

# -----------------------------------------------------------------------------
# Helper: Locate adb binary
# -----------------------------------------------------------------------------
find_adb() {
    if command -v adb >/dev/null 2>&1; then
        command -v adb
        return 0
    fi

    local candidates=()
    if [[ -n "${ANDROID_HOME:-}" ]]; then
        candidates+=("$ANDROID_HOME/platform-tools/adb")
    fi
    if [[ -n "${ANDROID_SDK_ROOT:-}" ]]; then
        candidates+=("$ANDROID_SDK_ROOT/platform-tools/adb")
    fi
    if [[ -n "${HOME:-}" ]]; then
        candidates+=("$HOME/Android/Sdk/platform-tools/adb")
    fi

    # Fallback: read sdk.dir from mobile/local.properties
    if [[ -f "$LOCAL_PROPERTIES_FILE" ]]; then
        local line raw_dir
        while IFS= read -r line || [[ -n "$line" ]]; do
            line="${line%$'\r'}"
            if [[ "$line" =~ ^[[:space:]]*sdk\.dir[[:space:]]*=[[:space:]]*(.+)$ ]]; then
                raw_dir="$(trim "${BASH_REMATCH[1]}")"
                raw_dir="${raw_dir//\\:/:}"
                raw_dir="${raw_dir//\\\\/\\}"
                candidates+=("$raw_dir/platform-tools/adb")
                break
            fi
        done < "$LOCAL_PROPERTIES_FILE"
    fi

    local candidate
    if [[ ${#candidates[@]} -gt 0 ]]; then
        for candidate in "${candidates[@]}"; do
            if [[ -x "$candidate" ]]; then
                printf '%s' "$candidate"
                return 0
            fi
        done
    fi

    return 1
}

# -----------------------------------------------------------------------------
# 1. Pre-flight checks
# -----------------------------------------------------------------------------
log_step "Running pre-flight checks..."
PREFLIGHT_FAILURES=0

# Check 1: Docker CLI & daemon
if ! command -v docker >/dev/null 2>&1; then
    log_fail "Docker CLI not found in PATH."
    printf '         %bFix: Install Docker Engine + Docker Compose v2 and start the Docker daemon.%b\n' "$C_YELLOW" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
elif ! docker info >/dev/null 2>&1; then
    log_fail "Docker daemon is not running (or current user lacks Docker socket permission)."
    printf '         %bFix: Start Docker (e.g. '\''sudo systemctl start docker'\'') and ensure your user is in the '\''docker'\'' group.%b\n' "$C_YELLOW" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
else
    log_ok "Docker daemon is running."
fi

# Check 2: backend/.env
if [[ ! -f "$ENV_FILE" ]]; then
    log_fail "Missing required file: backend/.env"
    printf '         %bFix: cp backend/.env.example backend/.env%b\n' "$C_YELLOW" "$C_RESET"
    printf '              %bThen set DB_PASSWORD and MinIO credentials (AWS_ACCESS_KEY_ID=minioadmin, AWS_SECRET_ACCESS_KEY=minioadmin).%b\n' "$C_YELLOW" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
else
    log_ok "Found backend/.env"
fi

# Check 3: secrets/firebase-key.json
if [[ ! -f "$FIREBASE_KEY_FILE" ]]; then
    log_fail "Missing required file: secrets/firebase-key.json"
    printf '         %bFix: Firebase Console -> Project Settings -> Service accounts -> Generate new private key%b\n' "$C_YELLOW" "$C_RESET"
    printf '              %bSave the downloaded JSON file to: %s%b\n' "$C_YELLOW" "$FIREBASE_KEY_FILE" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
else
    log_ok "Found secrets/firebase-key.json"
fi

# Check 4: mobile/app/google-services.json
if [[ ! -f "$GOOGLE_SERVICES_FILE" ]]; then
    log_fail "Missing required file: mobile/app/google-services.json"
    printf '         %bFix: Firebase Console -> Project Settings -> Your apps -> com.tab5a.mobile -> Download google-services.json%b\n' "$C_YELLOW" "$C_RESET"
    printf '              %bSave it to: %s%b\n' "$C_YELLOW" "$GOOGLE_SERVICES_FILE" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
else
    log_ok "Found mobile/app/google-services.json"
fi

# Check 5: mobile/local.properties
if [[ ! -f "$LOCAL_PROPERTIES_FILE" ]]; then
    log_fail "Missing required file: mobile/local.properties"
    printf '         %bFix: printf '\''sdk.dir=%%s/Android/Sdk\\n'\'' "$HOME" > mobile/local.properties%b\n' "$C_YELLOW" "$C_RESET"
    PREFLIGHT_FAILURES=$((PREFLIGHT_FAILURES + 1))
else
    log_ok "Found mobile/local.properties"
fi

if [[ "$PREFLIGHT_FAILURES" -gt 0 ]]; then
    printf '\n'
    log_fail "Pre-flight check failed ($PREFLIGHT_FAILURES issue(s) found). Fix the items above and retry."
    printf '         %bSee RUN_GUIDE.md for complete setup instructions.%b\n' "$C_YELLOW" "$C_RESET"
    exit 1
fi

# -----------------------------------------------------------------------------
# 2. Start Docker Compose services (MinIO + bucket init)
# -----------------------------------------------------------------------------
log_step "Starting Docker Compose services..."
(
    cd "$REPO_ROOT"

    if [[ "$RESET_DB" == true ]]; then
        log_warn "--reset-db enabled: wiping Docker Compose volumes ('docker compose down -v')..."
        log_info "Note: If MySQL runs locally outside Docker, drop/recreate the 'tab5a' DB manually if schema reset is also needed."
        docker compose down -v
    fi

    docker compose up -d

    # Verify tab5a-minio container is actually running
    MINIO_RUNNING=false
    for _ in 1 2 3 4 5; do
        state="$(docker inspect -f '{{.State.Running}}' tab5a-minio 2>/dev/null || true)"
        if [[ "$state" == "true" ]]; then
            MINIO_RUNNING=true
            break
        fi
        sleep 1
    done

    docker compose ps

    if [[ "$MINIO_RUNNING" != true ]]; then
        log_fail "Container 'tab5a-minio' is not running. Check logs with: docker compose logs minio"
        exit 1
    fi
)
log_ok "Docker services are up (MinIO API: http://localhost:9000 | Console: http://localhost:9001)."

# -----------------------------------------------------------------------------
# 3. Configure ADB reverse port forwarding (8080 & 9000)
# -----------------------------------------------------------------------------
if [[ "$SKIP_ADB" == true ]]; then
    log_step "Skipping ADB reverse setup (--skip-adb specified)."
else
    log_step "Configuring ADB reverse port forwarding (8080 -> backend, 9000 -> MinIO)..."
    if ! ADB_BIN="$(find_adb)"; then
        log_warn "Could not find 'adb' in PATH or '\$HOME/Android/Sdk/platform-tools/adb'."
        log_warn "Continuing without adb reverse. See RUN_GUIDE.md Troubleshooting #6 if running on a device."
    else
        log_info "Using adb: $ADB_BIN"
        ONLINE_DEVICES=()
        OTHER_DEVICES=()

        while IFS= read -r line; do
            line="${line%$'\r'}"
            if [[ "$line" =~ ^[[:space:]]*([^[:space:]]+)[[:space:]]+device[[:space:]]*$ ]]; then
                ONLINE_DEVICES+=("${BASH_REMATCH[1]}")
            elif [[ "$line" =~ ^[[:space:]]*([^[:space:]]+)[[:space:]]+(unauthorized|offline)[[:space:]]*$ ]]; then
                OTHER_DEVICES+=("${BASH_REMATCH[1]} (${BASH_REMATCH[2]})")
            fi
        done < <("$ADB_BIN" devices 2>/dev/null || true)

        if [[ ${#OTHER_DEVICES[@]} -gt 0 ]]; then
            log_warn "Detected non-ready ADB device(s): ${OTHER_DEVICES[*]}. Accept the USB/Wireless debugging prompt on the device."
        fi

        TARGET_DEVICE=""
        if [[ -n "$DEVICE_ID" ]]; then
            TARGET_DEVICE="$DEVICE_ID"
            found_specified=false
            if [[ ${#ONLINE_DEVICES[@]} -gt 0 ]]; then
                for dev in "${ONLINE_DEVICES[@]}"; do
                    if [[ "$dev" == "$DEVICE_ID" ]]; then
                        found_specified=true
                        break
                    fi
                done
            fi
            if [[ "$found_specified" != true ]]; then
                log_warn "Specified --device '$DEVICE_ID' was not listed as online in 'adb devices'; attempting reverse anyway..."
            fi
        elif [[ ${#ONLINE_DEVICES[@]} -eq 0 ]]; then
            log_warn "No online Android device/emulator detected. Skipping adb reverse."
            log_info "Once connected, run: adb reverse tcp:8080 tcp:8080 && adb reverse tcp:9000 tcp:9000"
        elif [[ ${#ONLINE_DEVICES[@]} -gt 1 ]]; then
            log_warn "Multiple ADB devices detected (${ONLINE_DEVICES[*]}) and --device was not specified."
            log_warn "Skipping adb reverse to avoid ambiguity. Re-run with --device <id>, or run manually:"
            log_info "  adb -s <DEVICE_ID> reverse tcp:8080 tcp:8080"
            log_info "  adb -s <DEVICE_ID> reverse tcp:9000 tcp:9000"
        else
            TARGET_DEVICE="${ONLINE_DEVICES[0]}"
        fi

        if [[ -n "$TARGET_DEVICE" ]]; then
            REVERSE_OK=true
            for port in 8080 9000; do
                if ! "$ADB_BIN" -s "$TARGET_DEVICE" reverse "tcp:$port" "tcp:$port" >/dev/null 2>&1; then
                    log_warn "Failed to forward port $port on device '$TARGET_DEVICE'."
                    REVERSE_OK=false
                fi
            done
            if [[ "$REVERSE_OK" == true ]]; then
                log_ok "Forwarded tcp:8080 and tcp:9000 to device '$TARGET_DEVICE'."
            fi
        fi
    fi
fi

# -----------------------------------------------------------------------------
# 4. Safely export environment variables from backend/.env
#    (Line-by-line parsing avoids breaking on unquoted '&' in JDBC DB_URL)
# -----------------------------------------------------------------------------
log_step "Loading environment variables from backend/.env..."
LOADED_COUNT=0
PLACEHOLDER_WARNINGS=()

while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    line="$(trim "$line")"

    # Ignore blank lines and comments
    if [[ -z "$line" || "$line" == \#* ]]; then
        continue
    fi

    # Allow optional leading 'export ' prefix
    if [[ "$line" =~ ^export[[:space:]]+(.+)$ ]]; then
        line="$(trim "${BASH_REMATCH[1]}")"
    fi

    # Require an '=' separator and split strictly on the first '='
    if [[ "$line" != *=* ]]; then
        continue
    fi

    key="$(trim "${line%%=*}")"
    val="$(trim "${line#*=}")"

    # Strip matching surrounding double or single quotes
    if [[ ${#val} -ge 2 ]]; then
        if [[ "$val" == \"*\" ]]; then
            val="${val:1:${#val}-2}"
        elif [[ "$val" == \'*\' ]]; then
            val="${val:1:${#val}-2}"
        fi
    fi

    if [[ "$key" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]]; then
        export "$key=$val"
        LOADED_COUNT=$((LOADED_COUNT + 1))

        case "$val" in
            your_mysql_password_here|your-access-key-here|your-secret-key-here)
                PLACEHOLDER_WARNINGS+=("$key")
                ;;
        esac
    fi
done < "$ENV_FILE"

log_ok "Loaded $LOADED_COUNT environment variable(s) from backend/.env."
if [[ ${#PLACEHOLDER_WARNINGS[@]} -gt 0 ]]; then
    log_warn "Placeholder value(s) detected in backend/.env for: ${PLACEHOLDER_WARNINGS[*]}."
    log_warn "For local Docker MinIO, set AWS_ACCESS_KEY_ID=minioadmin and AWS_SECRET_ACCESS_KEY=minioadmin."
fi

# -----------------------------------------------------------------------------
# 5. Start Spring Boot backend
# -----------------------------------------------------------------------------
if [[ ! -f "$MVNW_SCRIPT" ]]; then
    log_fail "Maven wrapper not found at: $MVNW_SCRIPT"
    exit 1
fi

MAVEN_ARGS=("spring-boot:run")
if [[ "$CLEAN" == true ]]; then
    MAVEN_ARGS=("clean" "spring-boot:run")
fi

log_step "Starting Tab5a Spring Boot backend (./mvnw ${MAVEN_ARGS[*]})..."
log_info "Press Ctrl+C to stop the backend."

cd "$BACKEND_DIR"
if [[ ! -x "./mvnw" ]]; then
    chmod +x ./mvnw 2>/dev/null || true
fi

if [[ -x "./mvnw" ]]; then
    exec ./mvnw "${MAVEN_ARGS[@]}"
else
    exec sh ./mvnw "${MAVEN_ARGS[@]}"
fi
