# Commit files one by one (without committing `.local`)

Save the PowerShell block below as `commit-files.ps1` (or copy the one already at `C:\Users\Chaimae\commit-files.ps1`), then run it from inside the repository.

It commits **one file per commit** and explicitly excludes `application-local.properties`, `*.local*`, `.env*`, runtime data folders (`ebank-bot/data/`, `notification-service/data/`), and build output (`target/`, `node_modules/`, `dist/`, `.angular/`, `.idea/`).

## Usage

```powershell
cd "C:\Users\Chaimae\Desktop\S5\Distributed system and micro services\eBank-MicroServices-Application"

# 1. Check first (changes nothing)
powershell -ExecutionPolicy Bypass -File "C:\Users\Chaimae\commit-files.ps1" -DryRun

# 2. Commit file by file
powershell -ExecutionPolicy Bypass -File "C:\Users\Chaimae\commit-files.ps1"

# 3. Push when ready
git push origin HEAD
```

## Script (`commit-files.ps1`)

```powershell
param([switch]$DryRun)

$ErrorActionPreference = 'Stop'
$repoRoot = (git rev-parse --show-toplevel 2>$null)
if (-not $repoRoot) { throw "Run this script from inside the eBank git repository." }
Set-Location $repoRoot

# Files that must NEVER be committed (secrets, local profiles, generated data)
function Test-Excluded([string]$path) {
    $p = $path -replace '\\', '/'
    if ($p -match '(^|/)application-local\.properties$') { return $true }
    if ($p -match '\.local($|\.)') { return $true }
    if ($p -match '(^|/)\.env($|\.)' -and $p -notmatch '\.env\.example$') { return $true }
    if ($p -match '(^|/)ebank-bot/data/') { return $true }
    if ($p -match '(^|/)notification-service/data/') { return $true }
    if ($p -match '(^|/)target/') { return $true }
    if ($p -match '(^|/)node_modules/') { return $true }
    if ($p -match '(^|/)dist/') { return $true }
    if ($p -match '(^|/)\.angular/') { return $true }
    if ($p -match '(^|/)\.idea/') { return $true }
    return $false
}

# Safety check: abort if a protected file is already tracked
$trackedProtected = @(git ls-files | Where-Object { Test-Excluded $_ })
if ($trackedProtected.Count -gt 0) {
    Write-Host "ABORT: these protected files are already tracked:" -ForegroundColor Red
    $trackedProtected | ForEach-Object { Write-Host "  $_" -ForegroundColor Red }
    Write-Host 'Remove them from the index first: git rm --cached -- <file>' -ForegroundColor Yellow
    exit 1
}

$modified  = @(git -c core.safecrlf=false diff --name-only 2>$null | Where-Object { $_ })
$untracked = @(git ls-files --others --exclude-standard | Where-Object { $_ })
$files = @($modified + $untracked | Sort-Object -Unique | Where-Object { -not (Test-Excluded $_) })

if ($files.Count -eq 0) { Write-Host "Nothing to commit."; exit 0 }

function Get-CommitMessage([string]$file, [string]$statusChar) {
    $action = switch ($statusChar) { 'A' { 'add' } 'D' { 'remove' } default { 'update' } }
    if ($file -eq 'README.md') { return "docs: $action README" }
    if ($file -match '(^|/)src/test/') { return "test: $action $file" }
    if ($file -match '^credit-service/') { return "feat(credit-service): $action $file" }
    if ($file -match '^notification-service/') { return "feat(notification-service): $action $file" }
    if ($file -match '^ebank-bot/') { return "feat(ebank-bot): $action $file" }
    if ($file -match '^angular-front/') { return "feat(frontend): $action $file" }
    if ($file -match '^gateway-service/') { return "feat(gateway): $action $file" }
    if ($file -match '^Customer-Service/') { return "feat(customer-service): $action $file" }
    if ($file -match '^eBank-Service/') { return "chore(ebank-service): $action $file" }
    if ($file -match '^keycloak/' -or $file -eq 'docker-compose.yml') { return "chore(infra): $action $file" }
    return "chore: $action $file"
}

Write-Host "Files to commit one by one: $($files.Count)"

# Start with an empty index (unstages only, never deletes files)
if (-not $DryRun) { git reset -q }

$committed = 0
foreach ($file in $files) {
    if (Test-Excluded $file) { continue }

    if ($DryRun) {
        $isNew = $untracked -contains $file
        $msg = Get-CommitMessage $file ($(if ($isNew) { 'A' } else { 'M' }))
        Write-Host "[dry-run] $msg"
        continue
    }

    git --literal-pathspecs add -A -- "$file"
    if ($LASTEXITCODE -ne 0) { throw "git add failed for $file" }

    $statusLine = (git --literal-pathspecs status --porcelain -- "$file" | Select-Object -First 1)
    if (-not $statusLine) { continue }
    $statusChar = $statusLine.Substring(0, 1)
    if ($statusChar -eq '?') { continue }

    $message = Get-CommitMessage $file $statusChar
    git --literal-pathspecs commit -q -m $message -- "$file"
    if ($LASTEXITCODE -ne 0) { throw "git commit failed for $file" }

    $committed++
    Write-Host "[$committed/$($files.Count)] $message"
}

Write-Host "Done: $committed commit(s) created."
if (-not $DryRun) {
    git --no-pager log --oneline -n 5
    git status --short
}
```

## Notes

- `ebank-bot/src/main/resources/application-local.properties` is ignored by `.gitignore` and explicitly excluded by the script, so it stays local and is never committed.
- The script aborts if a protected file (`application-local.properties`, `.env*`, `*.local*`, data/build folders) is ever already tracked by git.
- The dry run on the current changes lists **130 files** (one commit per file).
- The script does not push; run `git push origin HEAD` afterwards if needed.
