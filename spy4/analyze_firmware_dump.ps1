# Firmware Dump Analysis for HAL Binaries
# If you have a firmware dump (.tar.md5, .zip, or extracted system.img)
# Run this script to extract and analyze HAL binaries

param(
    [Parameter(Mandatory=$true)]
    [string]$FirmwarePath,
    [string]$OutputPath = ".\firmware_hal_analysis"
)

Write-Host "=== Firmware Dump HAL Analysis ==="
Write-Host "Analyzing firmware dump at: $FirmwarePath"
Write-Host ""

# Create output directory
New-Item -ItemType Directory -Force -Path $OutputPath | Out-Null
Set-Location $OutputPath

Write-Host "1. Looking for HAL binaries in firmware dump..."

# Common HAL locations in firmware dumps
$halPaths = @(
    "$FirmwarePath\vendor\lib\hw\audio.primary.*.so",
    "$FirmwarePath\vendor\lib64\hw\audio.primary.*.so",
    "$FirmwarePath\vendor\lib\hw\audio_hw_primary.so",
    "$FirmwarePath\vendor\lib64\hw\audio_hw_primary.so",
    "$FirmwarePath\system\lib\hw\audio.primary.*.so",
    "$FirmwarePath\system\lib64\hw\audio.primary.*.so"
)

$foundFiles = @()
foreach ($path in $halPaths) {
    if (Test-Path $path) {
        $files = Get-ChildItem $path
        $foundFiles += $files
        Write-Host "Found HAL files at $path :"
        $files | ForEach-Object { Write-Host "  - $($_.Name)" }
    }
}

if ($foundFiles.Count -eq 0) {
    Write-Host "No HAL binaries found in common locations."
    Write-Host "Try searching manually for 'audio.primary' or 'audio_hw_primary'"
    exit 1
}

Write-Host ""
Write-Host "2. Copying HAL binaries for analysis..."
foreach ($file in $foundFiles) {
    $destName = "firmware_$($file.Name)"
    Copy-Item $file.FullName $destName
    Write-Host "Copied: $($file.Name) -> $destName"
}

Write-Host ""
Write-Host "3. Analyzing HAL binaries..."
foreach ($file in (Get-ChildItem firmware_*.so)) {
    Write-Host "=== Analyzing $($file.Name) ==="

    # Extract strings (requires strings.exe from MSYS2/MinGW)
    if (Get-Command strings.exe -ErrorAction SilentlyContinue) {
        Write-Host "Strings containing dual-recording keywords:"
        & strings.exe $file.Name | Select-String -Pattern "voice|mixer|call|dual|getInputForAttr|adev_open_input_stream" -CaseSensitive:$false | Select-Object -First 15
    } else {
        Write-Host "Install strings.exe (from MSYS2/MinGW) for string analysis"
    }

    # Check file size and basic info
    $size = (Get-Item $file.Name).Length
    Write-Host "File size: $([math]::Round($size/1024/1024, 2)) MB"

    Write-Host ""
}

Write-Host "4. Next steps:"
Write-Host "- Use IDA Pro, Ghidra, or Binary Ninja to reverse engineer the HAL"
Write-Host "- Look for functions: adev_open_input_stream, getInputForAttr"
Write-Host "- Search for strings: 'dual', 'mixer', 'call_audio'"
Write-Host "- Cross-reference with our log evidence of dual-source behavior"

Write-Host ""
Write-Host "Analysis saved in: $OutputPath"