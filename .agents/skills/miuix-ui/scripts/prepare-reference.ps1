[CmdletBinding()]
param(
    [ValidateSet('0.9.4', '0.9.5-rc05')]
    [string]$Version = '0.9.4'
)

$ErrorActionPreference = 'Stop'
$upstream = 'https://github.com/compose-miuix-ui/miuix.git'
$commits = @{
    '0.9.4' = '39c40f99844227b853f0049a0933b1f3ae6c00ba'
    '0.9.5-rc05' = 'a5e9370f2d553ff5c5c2c559df088a4312b0eced'
}
$tag = "v$Version"
$tagRef = "refs/tags/$tag"
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../../../..')).Path
$reference = Join-Path $repoRoot 'reference/miuix'

if (-not (Test-Path -LiteralPath $reference)) {
    & git clone --config core.longpaths=true --depth 1 --branch $tag $upstream $reference
    if ($LASTEXITCODE -ne 0) {
        throw "Could not clone $tag into $reference. See references/source-lookup.md for tagged source links."
    }
} elseif (-not (Test-Path -LiteralPath (Join-Path $reference '.git'))) {
    throw "Existing path is not a Git checkout: $reference. Use the tagged source links or move it aside before preparing a new checkout."
}

$commit = & git -C $reference rev-parse --verify --quiet "$tagRef^{commit}"
if ($LASTEXITCODE -ne 0) {
    $origin = & git -C $reference config --get remote.origin.url
    if ($LASTEXITCODE -ne 0 -or $origin -notmatch '^(https://github\.com/|git@github\.com:|ssh://git@github\.com/)compose-miuix-ui/miuix(\.git)?/?$') {
        throw "The existing checkout lacks $tag and its origin is not the official Miuix repository. Use the tagged source links or fetch the official tag after inspecting the checkout."
    }

    & git -c core.longpaths=true -C $reference fetch --depth 1 --no-tags $upstream "${tagRef}:$tagRef"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not fetch $tag in $reference. See references/source-lookup.md for tagged source links."
    }
    $commit = & git -C $reference rev-parse --verify --quiet "$tagRef^{commit}"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not resolve $tag in $reference."
    }
}

if ($commit -ne $commits[$Version]) {
    throw "$tag in $reference points to $commit. Expected $($commits[$Version]). Inspect this tag before using it."
}

Write-Output "Miuix $tag verified at $commit in $reference. Read it with git show ${tag}:<path>."
