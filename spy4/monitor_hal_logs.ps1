# Enhanced Logcat Monitoring for HAL Dual-Source Analysis
# This script captures detailed audio HAL logs during recording sessions
# Run this while reproducing the recording process to gather evidence

Write-Host "=== Enhanced HAL Logcat Monitoring ==="
Write-Host "Capturing audio HAL traces for dual-source recording analysis"
Write-Host "Press Ctrl+C to stop monitoring"
Write-Host ""

$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$outputFile = "hal_logs_$timestamp.txt"

Write-Host "Saving logs to: $outputFile"
Write-Host "Starting logcat monitoring..."
Write-Host ""

# Start logcat with comprehensive audio filtering
$logcatCommand = "adb logcat -v threadtime -s AudioFlinger,W AudioPolicyService,W audio_hw_primary,I MediaRecorderJNI,I AudioRecord,I AudioSystem,I AudioTrack,I"

try {
    # Run logcat and filter for relevant patterns
    & cmd /c "adb logcat -v threadtime | findstr /R /C:`"getInputForAttr`" /C:`"audio_hw_primary`" /C:`"AudioFlinger.*Track`" /C:`"MediaRecorderJNI`" /C:`"source.*[46]`" /C:`"adev_open`" /C:`"open_input`" /C:`"mixer`" /C:`"dual`" /C:`"voice_call`" /C:`"voice_recognition`" > `"$outputFile`""

    Write-Host "Logcat monitoring stopped. Logs saved to $outputFile"
}
catch {
    Write-Host "Error occurred: $_"
}

Write-Host ""
Write-Host "=== Analysis of captured logs ==="
Write-Host "Look for these patterns in $outputFile :"
Write-Host "- getInputForAttr() source 4 (VOICE_CALL)"
Write-Host "- getInputForAttr() source 6 (VOICE_RECOGNITION)"
Write-Host "- AudioFlinger: 1 Track has Source(6), 2 Track has Source(4)"
Write-Host "- audio_hw_primary: [function calls]"
Write-Host ""
Write-Host "If you see both source 4 and 6 being opened simultaneously,"
Write-Host "that's evidence of HAL-level dual-source mixing."