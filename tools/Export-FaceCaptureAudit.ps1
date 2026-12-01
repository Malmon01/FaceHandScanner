param(
    [Parameter(Mandatory = $true)][string[]]$LogPaths,
    [Parameter(Mandatory = $true)][string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
function Field([string]$Line, [string]$Key) {
    $match = [regex]::Match($Line, '(?:^|\s)' + [regex]::Escape($Key) + '=([^\s]+)')
    if ($match.Success) { return $match.Groups[1].Value }
    return $null
}
function Number([string]$Value) {
    if ($Value) { return [double]::Parse($Value, [cultureinfo]::InvariantCulture) }
    return $null
}
$captures = [System.Collections.Generic.List[object]]::new()
$timings = [System.Collections.Generic.List[object]]::new()
foreach ($path in $LogPaths) {
    $groups = [ordered]@{}
    foreach ($line in Get-Content -LiteralPath $path) {
        $id = Field $line 'capture'
        if (!$id) { continue }
        if (!$groups.Contains($id)) { $groups[$id] = [System.Collections.Generic.List[string]]::new() }
        $groups[$id].Add($line)
        if ((Field $line 'stage') -eq 'timing' -and (Field $line 'work') -and (Field $line 'durationMs')) {
            $timings.Add([pscustomobject]@{
                source = $path; captureId = $id; work = Field $line 'work'
                durationMs = Number (Field $line 'durationMs'); outcome = Field $line 'outcome'
            })
        }
    }
    foreach ($id in $groups.Keys) {
        $lines = $groups[$id]
        function Stage([string]$Name) {
            return $lines | Where-Object { (Field $_ 'stage') -eq $Name } | Select-Object -Last 1
        }
        $final = Stage 'final'; $shutter = Stage 'shutter'; $eyes = Stage 'eye_mlkit'
        $gate = Stage 'eye_gate'; $hat = Stage 'parser_hat'; $hand = Stage 'hand_jpeg_decision'
        $memory = $lines | Where-Object { (Field $_ 'stage') -eq 'memory' } | Select-Object -Last 1
        $policy = Stage 'faceocc_jpeg_policy'
        $captures.Add([pscustomobject]@{
            source = $path; captureId = $id; token = Field $final 'token'
            shutterWallTime = if ($shutter) { $shutter.Substring(0,23) } else { $null }
            finalWallTime = if ($final) { $final.Substring(0,23) } else { $null }
            outcome = if ($final) { Field $final 'outcome' } else { 'incomplete' }
            shutterToFinalMs = Number (Field $final 'elapsedMs')
            rejectionRule = Field $gate 'finalRule'; handState = Field $hand 'result'
            mlkitLeftOpen = Number (Field $eyes 'left'); mlkitRightOpen = Number (Field $eyes 'right')
            parserEyes = Field $gate 'parserVisibility'; eyeCorroborated = Field $gate 'eyeCorroborated'
            hatRatio = Number (Field $hat 'hatRatio'); parserHat = Field $hat 'hat'; effectiveIncidentalHat = Field $hat 'incidentalHat'
            faceOccEnabled = Field $policy 'enabled'; vmRssMb = Number (Field $memory 'vmRssMb'); vmHwmMb = Number (Field $memory 'vmHwmMb')
            expectedOutcome = $null; jpegEyeStateVerified = $false
            evidence = @($lines | Where-Object { (Field $_ 'stage') -in @('shutter','jpeg_input','final','eye_mlkit','eye_gate','eye_corroboration','parser_hat','parser_hat_layout','head_cover_wording','hand_jpeg_near_geometry','faceocc_jpeg_policy','memory') })
        })
    }
}
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$captures.ToArray() | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'captures.json') -Encoding utf8
$summary = foreach ($group in $timings | Where-Object { $_.outcome -eq 'completed' } | Group-Object work) {
    $values = @($group.Group.durationMs | Sort-Object)
    $n = $values.Count
    $median = if ($n % 2) { $values[[int][math]::Floor($n/2)] } else { ($values[$n/2-1]+$values[$n/2])/2 }
    [pscustomobject]@{ work=$group.Name; samples=$n; medianMs=[math]::Round($median,2); minMs=$values[0]; maxMs=$values[-1] }
}
$summary | Sort-Object medianMs -Descending | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $OutputDirectory 'timings.json') -Encoding utf8
Write-Output "Captures=$($captures.Count); saved=$(@($captures | Where-Object outcome -eq 'saved').Count); rejected=$(@($captures | Where-Object outcome -eq 'rejected').Count)"
Write-Output 'Durations are inclusive and must not be added together. Saved/rejected counts are not accuracy scores. Expected outcomes and actual JPEG eye state require independent verification.'
