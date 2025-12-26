# Spy4 - Phone Monitoring Application with Call Recording

A comprehensive Flutter application with Android native code that provides phone monitoring functionality including SMS access, call logs, installed applications list, system-level call blocking, and **automatic call recording using Cube ACR's proven techniques**.

## 🎯 Key Features

### Core Functionalities
- 📱 **SMS Messages**: Read and display all SMS messages from the device
- 📞 **Call Logs**: Access and view complete call history with details
- 📦 **Installed Apps**: List all installed applications (system and user apps)
- 🚫 **Call Blocking**: Block incoming calls at system level with phone number management
- 🎙️ **Call Recording**: Automatic high-quality call recording (both sides) using Cube ACR's software audio source method

### 🎙️ Call Recording Implementation

This app implements **Cube ACR's proven recording architecture** for capturing both sides of phone calls on non-root Android devices.

#### How It Works

**Cube ACR Method:**
- Uses **VOICE_RECOGNITION** audio source (software-based)
- Taps into Android's speech-to-text pipeline
- Captures system audio output (caller's voice) + microphone (your voice)
- Works on Android 10-14 without root or speakerphone
- No user notification required

**Audio Source Priority:**
1. **VOICE_RECOGNITION (6)** - Software source, accesses system audio pipeline ⭐
2. **VOICE_COMMUNICATION (7)** - Software source, VoIP optimized
3. **MIC (1)** - Hardware fallback (requires speakerphone for both sides)

**Key Techniques:**
- ✅ Audio mode configuration (`MODE_IN_COMMUNICATION`)
- ✅ Pre-testing audio sources before use
- ✅ Stereo recording for software sources
- ✅ Silent recording (no speakerphone unless using MIC)
- ✅ Automatic audio restoration after recording

## 📁 Project Structure

```
lib/
├── main.dart                          # Flutter UI with method channels

android/app/src/main/java/com/example/spy4/
├── MainActivity.java                  # Main Activity with method channels
│
├── models/                            # Data models (OOP)
│   ├── SmsMessage.java               # SMS message model
│   ├── CallLogEntry.java             # Call log entry model
│   └── AppInfo.java                  # App information model
│
├── managers/                          # Business logic managers (OOP)
│   ├── SmsManager.java               # SMS access manager
│   ├── CallLogManager.java           # Call log access manager
│   ├── AppManager.java               # Installed apps manager
│   ├── CallBlockManager.java         # Call blocking logic
│   └── VoiceRecordingManager.java    # ⭐ Call recording manager (Cube ACR method)
│
├── services/                          # Android Service components
│   ├── CallManagementService.java    # Foreground service for call blocking
│   └── CallRecordingService.java     # ⭐ Foreground service for call recording
│
├── receivers/                         # BroadcastReceiver components
│   ├── CallReceiver.java             # Handles incoming call/SMS events
│   └── InstallResultReceiver.java    # Handles installation results
│
└── providers/                         # ContentProvider components
    └── DataContentProvider.java      # Provides data access interface
```

## 🎙️ Call Recording Architecture

### Files Created/Modified for Recording

#### **1. VoiceRecordingManager.java** ⭐ (Core Implementation)
**Location:** `android/app/src/main/java/com/example/spy4/managers/`

**Purpose:** Manages MediaRecorder lifecycle using Cube ACR's software audio source method

**Key Features:**
- **Audio Source Testing**: Pre-tests VOICE_RECOGNITION → VOICE_COMMUNICATION → MIC
- **Smart Speakerphone**: Only enables for MIC (hardware source), not needed for software sources
- **Audio Mode Management**: Sets MODE_IN_COMMUNICATION for proper audio routing
- **Stereo Recording**: 2 channels for software sources, 1 for hardware
- **Format Configuration**: M4A/AAC @ 44.1kHz, 128kbps (high quality)
- **Automatic Restoration**: Restores audio mode, speakerphone, and volume after recording

**Cube ACR Techniques Implemented:**
```java
// 1. Audio mode configuration
audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);

// 2. Test audio sources before use
private boolean testAudioSource(int source) {
    MediaRecorder testRecorder = new MediaRecorder();
    testRecorder.setAudioSource(source);
    testRecorder.prepare();  // If succeeds, source works
    return true;
}

// 3. Select best software source
VOICE_RECOGNITION → VOICE_COMMUNICATION → MIC

// 4. Conditional speakerphone (only for MIC)
if (audioSource == MIC && !speakerWasOn) {
    audioManager.setSpeakerphoneOn(true);
} else {
    // Software sources don't need speakerphone!
}

// 5. Stereo for software sources
if (audioSource == VOICE_RECOGNITION || VOICE_COMMUNICATION) {
    mediaRecorder.setAudioChannels(2);  // Stereo
}
```

**Methods:**
- `startRecording(String phoneNumber)` - Starts recording with best available audio source
- `stopRecording()` - Stops recording and returns file path
- `selectBestAudioSource()` - Tests and selects optimal audio source
- `testAudioSource(int source)` - Validates if audio source works
- `restoreAudioMode()` - Restores original audio settings

---

#### **2. CallRecordingService.java** ⭐ (Foreground Service)
**Location:** `android/app/src/main/java/com/example/spy4/services/`

**Purpose:** Manages recording lifecycle as a foreground service

**Key Features:**
- Runs as foreground service with notification
- Listens to phone state changes (RINGING, OFFHOOK, IDLE)
- Automatically starts recording when call connects
- Automatically stops recording when call ends
- Saves recordings to `/Android/data/com.example.spy4/files/CallRecordings/`

**Lifecycle:**
```
RINGING → OFFHOOK (Call Connected) → Start Recording
IDLE (Call Ended) → Stop Recording → Save File
```

**File Naming:**
- With phone number: `call_1234567890_20251026_143022.m4a`
- Without number: `call_20251026_143022.m4a`

---

#### **3. CallReceiver.java** (Modified)
**Location:** `android/app/src/main/java/com/example/spy4/receivers/`

**Modifications:**
- Starts `CallRecordingService` on incoming/outgoing calls
- Passes phone number to service for file naming

---

#### **4. MainActivity.java** (Modified)
**Location:** `android/app/src/main/java/com/example/spy4/`

**Additions:**
- Binds to `CallRecordingService`
- Method channel for manual recording control (future)

---

#### **5. AndroidManifest.xml** (Modified)
**Location:** `android/app/src/main/`

**Changes:**
```xml
<!-- Recording permissions -->
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.CAPTURE_AUDIO_OUTPUT" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />

<!-- Foreground service for recording -->
<service
    android:name=".services.CallRecordingService"
    android:enabled="true"
    android:exported="false"
    android:foregroundServiceType="phoneCall|microphone" />
```

**Note:** DualRecordingAccessibilityService disabled (was causing conflicts)

---

## 🔊 Audio Source Comparison

| Audio Source | Type | Access | Both Sides? | Root? | Speakerphone? | Quality |
|--------------|------|--------|-------------|-------|---------------|---------|
| **VOICE_RECOGNITION** | Software | System audio pipeline | ✅ Yes | ❌ No | ❌ No | ⭐⭐⭐⭐⭐ |
| **VOICE_COMMUNICATION** | Software | VoIP optimized | ✅ Yes | ❌ No | ❌ No | ⭐⭐⭐⭐ |
| **MIC** | Hardware | Microphone only | ⚠️ With speaker | ❌ No | ✅ Yes | ⭐⭐⭐ |
| **VOICE_CALL** | Hardware | Call audio stream | ✅ Yes | ✅ Yes | ❌ No | ⭐⭐⭐⭐⭐ |

**Our Implementation Uses:** VOICE_RECOGNITION (best non-root option)

---

## 📊 Recording Process Flow

```
1. Call Detected (CallReceiver)
   ↓
2. Start CallRecordingService
   ↓
3. Call State: OFFHOOK (Connected)
   ↓
4. VoiceRecordingManager.startRecording()
   ↓
5. Test Audio Sources:
   - Try VOICE_RECOGNITION ✅ (Works!)
   - Skip VOICE_COMMUNICATION (already have better)
   - Skip MIC (fallback only)
   ↓
6. Configure MediaRecorder:
   - Audio Source: VOICE_RECOGNITION
   - Format: M4A/AAC stereo
   - Sample Rate: 44.1kHz
   - Bitrate: 128kbps
   - Audio Mode: MODE_IN_COMMUNICATION
   - Speakerphone: OFF (not needed)
   ↓
7. Start Recording (Silent, no user notification)
   ↓
8. Call in Progress... (both sides captured)
   ↓
9. Call State: IDLE (Ended)
   ↓
10. VoiceRecordingManager.stopRecording()
    ↓
11. Restore Audio Settings:
    - Audio mode restored
    - Speakerphone state restored (if changed)
    - Volume restored (if changed)
    ↓
12. Save File:
    /Android/data/com.example.spy4/files/CallRecordings/
    call_1234567890_20251026_143022.m4a (366KB for 22 sec call)
```

---

## 🚀 Installation & Usage

### Prerequisites
- Flutter SDK
- Android SDK (API 26+)
- Android device (API 26+ / Android 8.0+)

### Build & Install

```bash
# Build release APK
flutter build apk --release

# Install on device
adb install build/app/outputs/flutter-apk/app-release.apk
```

### First Run

1. **Grant Permissions** (automatically requested):
   - SMS access
   - Call log access
   - Phone state access
   - Storage access
   - **Microphone access** (for recording)
   - **Audio modification** (for audio mode)

2. **Start Call Recording Service**:
   - Service starts automatically on first call
   - Runs as foreground service with notification

3. **Make a Test Call**:
   - Call will be recorded automatically
   - Both sides captured using VOICE_RECOGNITION
   - Recording saved to app directory

### Access Recordings

```bash
# List recordings
adb shell ls /storage/emulated/0/Android/data/com.example.spy4/files/CallRecordings/

# Pull recording to PC
adb pull /storage/emulated/0/Android/data/com.example.spy4/files/CallRecordings/call_20251026_200959.m4a

# Play with VLC, Windows Media Player, etc.
```

---

## 📱 Permissions Required

### Storage & Data Access
- `READ_SMS` - Access SMS messages
- `RECEIVE_SMS` - Monitor incoming SMS
- `READ_CALL_LOG` - Access call history
- `READ_PHONE_STATE` - Monitor phone state
- `READ_CONTACTS` - Access contact names
- `READ_EXTERNAL_STORAGE` - Read files (Android ≤ 12)
- `WRITE_EXTERNAL_STORAGE` - Write files (Android ≤ 12)
- `MANAGE_EXTERNAL_STORAGE` - Broad file access (Android 11+)

### Phone & Call Management
- `CALL_PHONE` - Make phone calls
- `MANAGE_OWN_CALLS` - Call management
- `ANSWER_PHONE_CALLS` - Answer calls programmatically

### Call Recording (⭐ New)
- `RECORD_AUDIO` - Microphone access for recording
- `CAPTURE_AUDIO_OUTPUT` - System audio access (for VOICE_CALL on root)
- `MODIFY_AUDIO_SETTINGS` - Change audio mode/routing

### Services & Notifications
- `FOREGROUND_SERVICE` - Run foreground services
- `FOREGROUND_SERVICE_PHONE_CALL` - Foreground service for calls
- `FOREGROUND_SERVICE_MICROPHONE` - Foreground service for recording
- `POST_NOTIFICATIONS` - Show notifications (Android 13+)

### Other
- `INTERNET` - Export data to PC
- `ACCESS_NETWORK_STATE` - Check network status
- `REQUEST_INSTALL_PACKAGES` - Install APKs
- `QUERY_ALL_PACKAGES` - List installed apps

---

## 🔧 Testing & Debugging

### Check Recording Status

```bash
# View logcat for recording events
adb logcat | grep -E "VoiceRecordingManager|CallRecordingService"
```

### Expected Log Output

```
🎤 Starting recording for: 18008098
Audio mode set to MODE_IN_COMMUNICATION
Output file created: /storage/.../call_18008098_20251026_200959.m4a

🔍 Testing audio sources (Cube ACR method - software sources first)...
✅ Audio source VOICE_RECOGNITION (Software) is available
🎙️ Configuring MediaRecorder with VOICE_RECOGNITION (Software)
Format: M4A/AAC stereo @ 44.1kHz, 128kbps (Cube ACR method)
✨ Using software audio source - no speakerphone needed!
MediaRecorder prepared
✅ Recording started with VOICE_RECOGNITION (Software)

[... call in progress ...]

Recording stopped. Duration: 22774ms, File: .../call_18008098_20251026_200959.m4a
✅ Recording saved: 366801 bytes
Audio mode restored to: 2
```

### Verify Recording Quality

```bash
# Pull recording
adb pull /storage/emulated/0/Android/data/com.example.spy4/files/CallRecordings/call_20251026_200959.m4a

# Check file info
ffprobe call_20251026_200959.m4a
```

**Expected Output:**
- Format: M4A (MPEG-4 Audio)
- Codec: AAC
- Channels: 2 (Stereo)
- Sample Rate: 44100 Hz
- Bitrate: 128 kbps
- Duration: ~22 seconds
- Size: ~366 KB

---

## ⚠️ Troubleshooting

### No Audio in Recording

**Check audio source used:**
```bash
adb logcat | grep "Audio source"
```

**If using MIC instead of VOICE_RECOGNITION:**
- VOICE_RECOGNITION might not be available on your device
- App will use MIC + speakerphone as fallback
- Check if speakerphone was enabled in logs

**If using VOICE_COMMUNICATION:**
- Should work, but quality may vary
- Some devices don't support caller audio with this source

### Recording Not Starting

**Check permissions:**
```bash
adb shell dumpsys package com.example.spy4 | grep permission
```

**Check service status:**
```bash
adb shell dumpsys activity services | grep CallRecordingService
```

### Speakerphone Turns On

**This is normal if:**
- Using MIC audio source (VOICE_RECOGNITION failed)
- Required for MIC to capture both sides
- Will restore after call

**To avoid:**
- Ensure VOICE_RECOGNITION is available
- Check device compatibility

---

## 📈 Performance

### Memory Usage
- Idle: ~50 MB
- Recording: ~60 MB (MediaRecorder overhead)

### Storage Usage
- ~16 KB/second (128 kbps)
- 1 minute call: ~960 KB (~1 MB)
- 10 minute call: ~9.6 MB (~10 MB)
- 1 hour call: ~57.6 MB (~58 MB)

### Battery Impact
- Minimal during recording (MediaRecorder is optimized)
- Foreground service keeps app alive

---

## 🛡️ Privacy & Legal

### Important Notes
- **Recording calls without consent may be illegal** in your jurisdiction
- Always inform participants that call is being recorded
- Check local laws before using this app
- This app is for educational/monitoring purposes only

### Recommendations
- Use only on devices you own
- Get consent from all call participants
- Comply with local recording laws
- Store recordings securely

---

## 🔄 Future Enhancements

### Planned Features
- [ ] Manual recording toggle in UI
- [ ] Recording playback in app
- [ ] Cloud backup integration
- [ ] Recording encryption
- [ ] Auto-delete old recordings
- [ ] Recording quality selector
- [ ] VoIP call support (WhatsApp, Telegram, etc.)

### Potential Improvements
- [ ] Audio enhancement (noise reduction)
- [ ] Speaker identification (separate tracks)
- [ ] Transcription integration
- [ ] Selective recording by contact
- [ ] Recording search/filter

---

## 📚 Technical References

### Cube ACR Architecture
This implementation is based on Cube ACR's proven recording method:
- Software audio sources (VOICE_RECOGNITION, VOICE_COMMUNICATION)
- Speech-to-text pipeline access for system audio
- No root required for basic functionality
- Silent recording without user notification

### Android Audio Sources
- [MediaRecorder.AudioSource Documentation](https://developer.android.com/reference/android/media/MediaRecorder.AudioSource)
- VOICE_RECOGNITION (6): Software source for speech recognition
- VOICE_COMMUNICATION (7): Software source for VoIP
- MIC (1): Hardware microphone
- VOICE_CALL (4): Hardware call audio (requires system app)

### Audio Recording Best Practices
- Always test audio sources before use
- Use MODE_IN_COMMUNICATION for call recording
- Restore audio settings after recording
- Handle MediaRecorder lifecycle properly
- Use foreground service for recording

---

## 📄 License

This project is for educational purposes. Use responsibly and in compliance with local laws.

---

## 🙏 Credits

**Recording Implementation:**
- Based on Cube ACR's software audio source architecture
- VOICE_RECOGNITION technique for system audio access
- Automatic audio source testing and fallback

**Developer:**
- Spy4 Team

---

## 📞 Support

For issues or questions:
1. Check troubleshooting section
2. Review logcat output
3. Verify permissions granted
4. Test with different audio sources

---

**Last Updated:** October 26, 2025  
**Version:** 1.0.0  
**Recording Engine:** Cube ACR Method (VOICE_RECOGNITION)
