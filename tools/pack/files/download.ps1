# Fills "game folder\mods" with every mod, each from its official page, and checks that nothing is broken. Run it again any time: it only gets what's missing.
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$mods = Join-Path $here 'game folder\mods'
[IO.Directory]::CreateDirectory($mods) | Out-Null
$list = Get-Content -LiteralPath (Join-Path $here 'list.json') -Raw -Encoding UTF8 | ConvertFrom-Json
function Good($f) {
    $p = Join-Path $mods $f.file
    if (-not [IO.File]::Exists($p)) { return $false }
    if ((New-Object IO.FileInfo $p).Length -ne $f.size) { return $false }
    $sha = [Security.Cryptography.SHA512]::Create(); $s = [IO.File]::OpenRead($p)
    try { $h = ([BitConverter]::ToString($sha.ComputeHash($s)) -replace '-', '').ToLower() } finally { $s.Close(); $sha.Dispose() }
    return $h -eq $f.sha512
}
for ($try = 1; $try -le 4; $try++) {
    $todo = @($list | Where-Object { -not (Good $_) })
    if ($todo.Count -eq 0) { break }
    $mb = [math]::Round(($todo | Measure-Object size -Sum).Sum / 1MB)
    Write-Host "Getting $($todo.Count) of $($list.Count) mods ($mb MB). This can take a while..."
    $conf = New-Object Text.StringBuilder
    foreach ($f in $todo) { [void]$conf.AppendLine('url = "' + $f.url + '"'); [void]$conf.AppendLine('output = "' + (Join-Path $mods $f.file).Replace('\', '/') + '"') }
    $c = Join-Path $here 'downloads.tmp'
    [IO.File]::WriteAllText($c, $conf.ToString(), (New-Object Text.UTF8Encoding $false))
    $ErrorActionPreference = 'Continue'
    & "$env:SystemRoot\System32\curl.exe" --globoff --location --fail --retry 4 --parallel --parallel-max 8 --user-agent 'MyloTheMaker/stick-craft modpack' --config $c
    $ErrorActionPreference = 'Stop'
    [IO.File]::Delete($c)
}
$bad = @($list | Where-Object { -not (Good $_) })
Write-Host ''
if ($bad.Count -gt 0) { Write-Host "$($bad.Count) mods didn't arrive. Check your internet and start this again:"; $bad | ForEach-Object { Write-Host "  $($_.file)" }; exit 1 }
Write-Host "All $($list.Count) mods are there. Next: step 2 in READ ME FIRST."
if (-not $env:CI) { Start-Process explorer.exe (Join-Path $here 'game folder') }
