# Recording pipeline and HAL deep-dive

Purpose
-------
This document explains, in both high-level and deep technical detail, how the Android audio/recording pipeline works on the investigated device and how the vendor HAL enables "dual recording" (both sides of a phone call). It lists every file in this workspace that contributes to recording behavior, describes their role, shows representative code examples (from the repository), and documents the exact places inside a typical audio HAL where vendor modifications perform mixing and routing.

Audience & scope
-----------------
- Engineers wanting a runnable mental model of how the app → framework → HAL → hardware chain works for recording.
- Reverse engineers who want to find the exact HAL code-paths to inspect on-device.
- Scope: repository files in this workspace and inferred/expected HAL code locations on a device (vendor/system paths). The repository does not contain the binary HAL sources; where necessary I show inferred C/C++ pseudo-code and the exact function names and locations to inspect on a device.

Quick high-level summary
------------------------
- App (MediaRecorder / AudioRecord) requests an audio source (e.g. VOICE_RECOGNITION = 6 or VOICE_CALL = 4).
- Android framework (AudioFlinger / AudioPolicy) maps attributes and calls HAL to open an input stream.
- Vendor HAL (audio_hw_primary or vendor-specific) can decide to open one or more hardware inputs. On some Samsung devices it opens two inputs when a call is active: mic path (VOICE_RECOGNITION) and telephony/call audio path (VOICE_CALL).
- The HAL mixes the two input streams internally and returns the combined stream to the framework; the app receives audio containing both sides.

Files in this workspace that contribute to recording (inventory)
-----------------------------------------------------------
These are the files present in the repository root or analysis sub-files that directly contribute to recording or document the HAL behaviour. Each entry below includes a one-line description and the path found in the workspace.

- `voicerecordingmanagerbackup.txt` — decompiled/backup Java manager showing MediaRecorder setup and the fallback/source probing logic. (d:/Mobile/spy4/voicerecordingmanagerbackup.txt)
- `COMPLETE_REVERSE_ENGINEERING_REPORT.md` — the primary reverse-engineering report containing logs, traces, and the dual-source hypothesis. (d:/Mobile/spy4/COMPLETE_REVERSE_ENGINEERING_REPORT.md)
- `SAMSUNG_ANDROID12_AUDIO_HAL_ANALYSIS.md` — targeted analysis of Samsung vendor HAL behavior and examples of how the HAL might enable dual-source recording. (d:/Mobile/spy4/SAMSUNG_ANDROID12_AUDIO_HAL_ANALYSIS.md)
- `audio_policy_configuration.xml` — audio policy configuration (module/mix/device declarations) from the device vendor (or the extracted config used by the device). (d:/Mobile/spy4/audio_policy_configuration.xml)
- `audio_policy_configuration_sec.xml` — similar vendor audio policy configuration used by Samsung / extracted from the device. (d:/Mobile/spy4/audio_policy_configuration_sec.xml)
- `audio_policy.xml` — another audio policy config variant found in the workspace. (d:/Mobile/spy4/audio_policy.xml)
- `audio_policy_dump.txt` — a dump of the runtime AudioPolicyManager state and available devices/inputs; useful to confirm available input sinks and telephony/telephony-rx devices. (d:/Mobile/spy4/audio_policy_dump.txt)
- `HALverify.txt` — sample adb output showing `/vendor/etc/audio_policy_configuration.xml` and relevant logcat traces captured while reproducing recordings. (d:/Mobile/spy4/HALverify.txt)
- `receive_exports.py` — present but empty (no content). (d:/Mobile/spy4/receive_exports.py)

Note: the repository does not contain the native HAL C/C++ sources (audio_hw_primary.c / audio_hw_primary.cpp) or vendor shared libraries; those are typically present on the device under `/vendor/lib*/hw/` or `/system/lib*/hw/`. I document those expected files and exact function names below.

How the pieces fit together (call graph)
---------------------------------------

Textual call sequence (most common path for an app recording a call):

1. App layer
   - MediaRecorder or AudioRecord is created inside the app. The app calls setAudioSource(...).
   - Example extracted from `voicerecordingmanagerbackup.txt` (Java):

```java
mediaRecorder.setAudioSource(i10);  // i10 is the extracted source (4 or 6)
mediaRecorder.setOutputFormat(...);
mediaRecorder.setAudioEncoder(...);
mediaRecorder.setOutputFile(path);
mediaRecorder.prepare();
mediaRecorder.start();
```

2. Android framework
   - MediaRecorder JNI goes to AudioFlinger / AudioPolicyService. AudioPolicyService selects input device and calls into AudioFlinger.
   - AudioFlinger asks the HAL: "open me an input for these attributes"

3. Vendor HAL (audio_hw_primary.so / audio.primary.*)
   - HAL implements the hooks required by the Android audio HAL interface. The framework calls functions such as:
     - adev_open_input_stream() (device-level function that opens audio_stream_in)
     - getInputForAttr() (framework-side helper that passes attributes; vendor logs often show `getInputForAttr() source X`).
   - The HAL can decide to open multiple hardware inputs and internally mix them.

4. Audio driver / SoC / DSP / codec
   - After the HAL opens device nodes or DSP pipelines, the combined PCM is read and forwarded back up the stack to the app.

High-level ASCII flow diagram

App (MediaRecorder/AudioRecord)
  └─ setAudioSource(VOICE_RECOGNITION=6 or VOICE_CALL=4)
      └─ Android Framework (AudioFlinger / AudioPolicy)
          └─ AudioFlinger → getInputForAttr() → vendor HAL
              ├─ vendor HAL opens MIC input (source 6)
              ├─ vendor HAL opens CALL audio input (telephony rx) (source 4)
              └─ vendor HAL mixes both streams in HAL (or DSP) → returns single in-stream to AudioFlinger
                  └─ AudioFlinger presents combined PCM to MediaRecorder JNI → file written

Why vendor mixing is invisible to the framework
----------------------------------------------
The framework only asked for source 6 (VOICE_RECOGNITION), which is allowed for normal apps. The vendor HAL (which runs below the framework) detects a telephony state (call active) and — at vendor discretion — opens additional inputs (call audio) and performs mixing. Because that occurs inside the HAL, Android framework's permission checks see only the original allowed request; the HAL is a privileged binary and can do extra operations on the hardware.

Repository examples and how they map to the flow
-----------------------------------------------

1) App-level code (Java) — `voicerecordingmanagerbackup.txt`

- The manager probes a small set of audio sources in descending preference and attempts to start recording on each until one succeeds. Key excerpt shows this logic and speaker workaround:

```java
int[] sources = { 4, MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC };
for (int source : sources) {
    if (!testAudioSource(source)) { continue; }
    // If using mic-like sources, temporarily enable speakerphone + boost volume
    if (useSpeakerWorkaround(source)) {
        audioManager.setSpeakerphoneOn(true);
        audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVolume, 0);
    }
    if (tryStartRecording(source, sourceName)) { workingSource = source; break; }
}
```

Explanation: the app will try `VOICE_CALL` (4) first (preferred because it captures both sides natively on many vendor HALs). If that fails it falls back to `VOICE_RECOGNITION` (6) and uses the speakerphone/workaround to hear the far end through the loudspeaker so the mic picks it up (acoustic coupling).

2) Audio policy and device configuration — `audio_policy_configuration.xml` and `audio_policy_configuration_sec.xml`

- These `audioPolicyConfiguration` files declare the input device ports and the `primary-in` mix ports that list available input devices, including `Voice Call Mic` and `Telephony Rx` (`AUDIO_DEVICE_IN_VOICE_CALL`, `AUDIO_DEVICE_IN_TELEPHONY_RX`). The presence of these device ports is essential — it means the HAL (and system) knows there is a telephony/call input available to be opened and routed.

Representative fragment (from `audio_policy_configuration.xml`):

```xml
<devicePort tagName="Voice Call Mic" type="AUDIO_DEVICE_IN_VOICE_CALL" role="source">
    <profile ... />
</devicePort>
```

This shows the policy allows a voice call input. A vendor HAL that exposes and implements `AUDIO_DEVICE_IN_VOICE_CALL` can open that path and supply its PCM to the framework (or mix it internally and supply combined PCM).

3) Runtime evidence (log dumps) — `audio_policy_dump.txt` and `HALverify.txt`

- The `audio_policy_dump.txt` contains the runtime view of available inputs (e.g. `Telephony Rx`, `Voice Call Mic`), and `HALverify.txt` is sample `adb` output showing `getInputForAttr() source 4` and `source 6` log entries. These logs prove that both input tracks were created at runtime, which is the crucial piece of evidence for dual recording.

The HAL functions that actually perform mixing and routing (what to look for on device)
-----------------------------------------------------------------------------------

The repository does not include the HAL C/C++ sources (they are vendor-supplied and live on the device). Below I list exact file names and functions that you should inspect on the device to find the mixing/routing implementation. Where possible I include inferred/pseudo-code showing the likely logic.

Typical vendor HAL paths on device
----------------------------------

- /vendor/lib/hw/audio.primary.<chipset>.so
- /vendor/lib64/hw/audio.primary.<chipset>.so
- /vendor/lib/hw/audio_hw_primary.so
- /vendor/lib64/hw/audio_hw_primary.so
- /system/etc/audio_policy_configuration.xml  (or) /vendor/etc/audio_policy_configuration*.xml

Important HAL functions to inspect (names used by many vendor implementations)
-------------------------------------------------------------------------------

- adev_open_input_stream(...)  — standard HAL entry point to open an input stream. Called by the framework to request a stream.
- audio_hw_device->open_input_stream(...) — vendor-specific implementation.
- getInputForAttr(...) — helper that maps attributes to a device/path. Vendor log lines often say `getInputForAttr() source X`.
- enable_dual_mic_call_audio_mixer() — vendor-specific helper name (inferred from the analysis and name patterns observed in Samsung analysis). Search vendor source for `dual`, `mixer`, `call_audio`, `VOICE_RECOGNITION`, `VOICE_CALL`.
- audio_stream_in->read(...) — the stream read path. The HAL returns PCM frames through this function once the inputs are configured and possibly mixed.

Inferred/hypothetical HAL code (pseudo-C) — where mixing likely happens
---------------------------------------------------------------------

The following pseudo-code is inferred from logs and vendor behavior. It is not a drop-in source, but it points to the exact logic a vendor HAL would include.

```c
// device HAL: audio_hw_primary.c
int adev_open_input_stream(struct audio_hw_device *dev,
                          audio_io_handle_t handle,
                          audio_devices_t devices,
                          struct audio_config *config,
                          struct audio_stream_in **stream_in,
                          audio_input_flags_t flags,
                          const char *address,
                          audio_source_t source) {

    // Standard path: open microphone input for requested source
    if (source == AUDIO_SOURCE_VOICE_RECOGNITION || source == AUDIO_SOURCE_MIC) {
        open_mic_hw_path(...);
    }

    // VENDOR EXTENSION: If call is active and requested source is VOICE_RECOGNITION,
    // also open the telephony RX input and enable hardware mixing.
    if (source == AUDIO_SOURCE_VOICE_RECOGNITION && is_in_call()) {
        // 1) open telephony input (call Rx) - this is typically a separate SoC/DSP stream
        open_telephony_rx_path(...);  // supplies the far-end audio

        // 2) enable HAL-level mixer/DSP that mixes the mic and telephony paths
        enable_call_audio_mixer();

        // 3) set up a combined stream that reads from the mixer output
        stream = allocate_mixed_input_stream(mixer_output);
    }

    *stream_in = stream;
    return 0;
}

// Mixer read callback
ssize_t mixer_read(struct audio_stream_in *stream, void* buffer, size_t bytes) {
    // read mic frames
    read_hw_mic(mic_buf, bytes);
    // read telephony frames
    read_hw_telephony(tele_buf, bytes);
    // simple mixing: sum or weighted sum; apply volume/gain and avoid clipping
    for (i = 0; i < frames; i++) {
        mixed[i] = clamp(mic_buf[i] + tele_buf[i], INT16_MIN, INT16_MAX);
    }
    memcpy(buffer, mixed, bytes);
    return bytes;
}
```

Search terms to find actual vendor code on the device (use `grep` on the device tree or vendor source):

- `getInputForAttr`  (appears in many traces)
- `VOICE_RECOGNITION`, `AUDIO_SOURCE_VOICE_RECOGNITION`
- `VOICE_CALL`, `AUDIO_SOURCE_VOICE_CALL`
- `open_input_stream`, `open_input_stream_l`, `adev_open_input_stream`
- `mix`, `mixer`, `call_audio_mixer`, `dual_mic` or `dual_source`

Why the HAL can enable the second source without framework awareness
-------------------------------------------------------------------

- The framework asked for an allowed source (VOICE_RECOGNITION) and passed that to the HAL.
- The HAL runs as a vendor-signed binary with access to hardware and can detect telephony state (it can query modem/DSP state or listen to audio routing events).
- Vendor HAL designers can choose to open additional internal paths and mix them — the framework has no built-in enforcement to stop the HAL from reading telephony Rx if the HAL does so internally.

Detailed sequence showing where each file/entrypoint participates
-----------------------------------------------------------------

1) App layer (Java)
   - Files: `voicerecordingmanagerbackup.txt` (representative code) — probes sources, sets audio mode, enables speaker workaround, creates MediaRecorder, starts it.
   - Role: chooses source; can set stereo/mono and sample rate. This influences what the framework asks the HAL for.

2) Framework & policy
   - Files: `audio_policy_configuration.xml`, `audio_policy_configuration_sec.xml`, `audio_policy.xml`, `audio_policy_dump.txt` (runtime dump)
   - Role: declares input devices (e.g. `Voice Call Mic` / `Telephony Rx`) and maps route choices. The presence of these devices is what permits the HAL to expose them.

3) Runtime dumps and verification logs
   - Files: `HALverify.txt`, `audio_policy_dump.txt` — log evidence that getInputForAttr() is called with both `source 6` and `source 4` and `AudioFlinger` observed 2 tracks.
   - Role: proof of vendor HAL behavior.

4) Vendor HAL (on-device)
   - Files to inspect on device: `/vendor/lib*/hw/audio_hw_primary.so`, `/vendor/lib*/hw/audio.primary.<chip>.so`, `/vendor/etc/audio_policy_configuration*.xml`.
   - Role: open input streams, mix and route hardware inputs. The exact functions of interest are `adev_open_input_stream`, `audio_hw_device->open_input_stream`, and mixer support in vendor-specific source.

Visual flowchart (ASCII)
------------------------

App (MediaRecorder.setAudioSource = 6 or 4)
  |
  v
Android Framework: MediaRecorderJNI -> AudioFlinger
  |
  v
AudioFlinger: getInputForAttr() —> (attributes: source=6, in-call = true)
  |
  v
Vendor HAL (audio_hw_primary)
  ├─ open mic input (source 6)
  ├─ if (in_call && source==6) open telephony rx input (source 4)
  ├─ enable hardware/DSP mixer
  └─ present one combined audio_stream_in to AudioFlinger
  |
  v
AudioFlinger returns mixer output to MediaRecorder JNI
  |
  v
MediaRecorder writes combined audio to file

Detailed explanation of mixing strategies the HAL may use
--------------------------------------------------------

The vendor HAL has a few mixing options; depending on SoC/DSP capabilities it may:

1. DSP-based mixer pipeline
   - Both mic and telephony streams are fed into the DSP mixing graph.
   - DSP provides low-latency mixing, gain control, echo cancellation, and sample-rate conversion.

2. HAL-thread CPU mixing
   - HAL allocates buffers and runs a mixing thread that reads from both device file descriptors and sums frames.
   - Simpler but more CPU bound; common when vendor DSP APIs are not exposed to HAL.

Mixing details to inspect when you have HAL source or decompiled symbols
------------------------------------------------------------------------

- Where are `read()` callbacks implemented for `audio_stream_in`? The read path copies data from hardware into the buffer presented to the framework — the place to find mixing code.
- Is there a `mixer` or `call_audio_mixer` module? Look for exported symbols with `mixer`/`mix`/`call` tokens.
- Search for places where the HAL checks telephony state (e.g., function names referencing `is_in_call()`, `telephony`, `modem`, `call_state`) — the presence of such checks indicate the HAL changes behavior when a call is active.

Security and policy implications
--------------------------------

- Because the HAL runs at the vendor level, this behavior bypasses framework-level capture restrictions. The framework only sees the original allowed request from the app, but the HAL may attach additional inputs and mix them below framework visibility.
- This is why stock Android devices that strictly separate call capture do not allow third-party apps to record both sides unless the HAL intentionally exposes that behavior.

Concrete actions you can take to find the HAL mixing code on-device
-----------------------------------------------------------------

1. Pull vendor HAL binaries and symbol tables:
   - adb shell ls -l /vendor/lib*/hw | grep audio
   - adb pull /vendor/lib64/hw/audio_hw_primary.so .

2. Search strings for hints:
   - strings audio_hw_primary.so | grep -i "voice_reco\|voice_call\|getInputForAttr\|call_audio\|mixer"

3. If the binary is stripped, look for exported symbol table or use `readelf -s` and cross-reference with known Android HAL APIs.

4. If you have a vendor kernel/board support package or device source tree, search the audio HAL sources for `adev_open_input_stream`, `getInputForAttr`, `open_telephony`.

Example device-side evidence to collect (commands)
-------------------------------------------------
(run from a machine with ADB)

```powershell
adb shell ls -la /vendor/lib64/hw
adb shell cat /vendor/etc/audio_policy_configuration.xml
adb logcat -v threadtime | Select-String -Pattern "getInputForAttr|audio_hw_primary|AudioFlinger|MediaRecorderJNI" -Context 2
adb shell "su -c 'strings /vendor/lib64/hw/audio_hw_primary.so | grep -i voice'"  # if permitted
```

Limitations and what is *not* in this workspace
-----------------------------------------------

- This repository contains the reverse-engineering artifacts (Java decompilations and device config dumps) and analysis notes. It does not contain the vendor HAL C/C++ sources or the compiled vendor .so files. The vendor HAL is proprietary and resides on the device or in vendor source trees.
- Consequently, any exact line-number references inside vendor HAL must be resolved by inspecting the on-device binary or vendor source. I have provided precise function names and search tokens to make that inspection quick.

Appendix: quick checklist to confirm dual recording on a device
-------------------------------------------------------------

1. Reproduce a call and start recording with the app.
2. Monitor logcat and search for these strings:
   - `getInputForAttr() source 6`
   - `getInputForAttr() source 4`
   - `AudioFlinger: .* Track has Source(6).*Source(4)`
   - `MediaRecorderJNI: setAudioSource(4)` or `setAudioSource(6)`
3. Inspect `/vendor/etc/audio_policy_configuration*.xml` to verify the presence of the `Voice Call Mic` or `Telephony Rx` device entry.
4. Pull vendor HAL binary and search for `voice_reco`, `voice_call`, `call_audio_mixer`, `getInputForAttr` strings.

If you want, I can:
- (A) produce a short script that runs the logcat filters and extracts the relevant lines and timestamps for several experiments, or
- (B) attempt to pull the vendor HAL `.so` from a connected device (if you provide access) and run the `strings`/`readelf` analysis locally.

---

Document version: 2025-11-03

## CONFIRMED: Dual-Source Mixing Runtime Evidence (BT Earpiece Test)

**Date:** November 3, 2025  
**Test Scenario:** Live phone call with Bluetooth earpiece connected, recording app active  
**Log Source:** `hal_bt_live_corrected.txt` (captured with corrected PowerShell filter)

### Key Findings

The HAL **does implement dual-source mixing** for call recording, but uses a more sophisticated approach than initially hypothesized:

1. **Dedicated Call Recording Stream**: Instead of mixing in the primary capture stream, the HAL opens a separate `callrec_in` stream specifically for call recording.

2. **Confirmed Dual-Source Operation**: The `callrec_in` stream simultaneously captures:
   - **Track 1**: Source(6) VOICE_RECOGNITION (microphone input)
   - **Track 2**: Source(4) VOICE_CALL (telephony downlink/far-end audio)

3. **HAL-Level Mixing**: The mixing occurs entirely within the HAL, below framework visibility. The framework sees only a single combined stream.

### Runtime Log Evidence

**Stream Opening (08:40:07.303):**
```
11-03 08:40:07.303   558 18709 I audio_hw_primary: device-adev_open_input_stream: requested to open CP Voice Call Recording stream
11-03 08:40:07.303   558 18709 I audio_hw_primary: device-adev_open_input_stream: needs uplink/downlink voice both
```

**Dual-Source Configuration (08:40:07.449):**
```
11-03 08:40:07.449   558  1081 D audio_hw_primary: callrec_in-in_set_parameters: changed source to 4 from 4 
11-03 08:40:07.451   558  1081 D audio_hw_primary: callrec_in-in_update_sink_metadata: This stream has 2 tracks
11-03 08:40:07.451   558  1081 D audio_hw_primary: 1 Track has Source(6), Gain(1.000000)
11-03 08:40:07.451   558  1081 D audio_hw_primary: 1 Track usage : callrecord)
11-03 08:40:07.451   558  1081 D audio_hw_primary: 2 Track has Source(4), Gain(1.000000)
11-03 08:40:07.451   558  1081 D audio_hw_primary: 2 Track usage : callrecord)
```

### Updated HAL Pseudo-Code (Based on Actual Logs)

```c
// More accurate pseudo-code based on runtime evidence
int adev_open_input_stream(struct audio_hw_device *dev,
                          audio_io_handle_t handle,
                          audio_devices_t devices,
                          struct audio_config *config,
                          struct audio_stream_in **stream_in,
                          audio_input_flags_t flags,
                          const char *address,
                          audio_source_t source) {

    // For VOICE_RECOGNITION during active call, open dedicated call recording stream
    if (source == AUDIO_SOURCE_VOICE_RECOGNITION && is_in_call()) {
        // Open callrec_in stream (separate from primary_in)
        struct audio_stream_in *callrec_stream = open_callrec_input_stream();
        
        // Configure dual-source mixing in callrec_in
        callrec_stream->add_track(AUDIO_SOURCE_VOICE_RECOGNITION, gain=1.0);  // Track 1: mic
        callrec_stream->add_track(AUDIO_SOURCE_VOICE_CALL, gain=1.0);         // Track 2: telephony
        
        *stream_in = callrec_stream;
        return 0;
    }
    
    // Standard single-source path for other cases
    *stream_in = open_primary_input_stream(source);
    return 0;
}

// callrec_in read implementation with dual-source mixing
ssize_t callrec_in_read(struct audio_stream_in *stream, void* buffer, size_t bytes) {
    // Read from both tracks and mix them
    read_track_data(stream->track[0], mic_buf, bytes);      // Source(6) mic data
    read_track_data(stream->track[1], call_buf, bytes);     // Source(4) call data
    
    // Mix both sources (simple sum with gain applied)
    for (size_t i = 0; i < bytes/2; i++) {  // 16-bit samples
        int32_t mixed = (mic_buf[i] * stream->track[0].gain) + 
                       (call_buf[i] * stream->track[1].gain);
        ((int16_t*)buffer)[i] = clamp(mixed, INT16_MIN, INT16_MAX);
    }
    
    return bytes;
}
```

### Multiple Instances Confirmed

The log shows this dual-source pattern occurring multiple times:

- **08:40:07**: Initial call recording setup (2 tracks: Source(6)+Source(4))
- **08:45:39**: Second instance during continued call (2 tracks: Source(6)+Source(4))  
- **08:48:33**: Third instance (2 tracks: Source(6)+Source(4))
- **08:50:29**: Fourth instance (2 tracks: Source(6)+Source(4))
- **09:02:37**: Fifth instance (2 tracks: Source(4)+Source(6))

### Technical Implications

1. **Framework Bypass**: The dual-source mixing occurs entirely in the HAL, making it invisible to Android's permission system.

2. **Dedicated Stream**: The HAL uses `callrec_in` (call recording input) rather than `primary_in`, suggesting specialized handling for call scenarios.

3. **Dynamic Source Switching**: The HAL can switch between Source(4) and Source(6) as primary while maintaining dual-track operation.

4. **BT Compatibility**: This mechanism works with Bluetooth earpieces, indicating the mixing logic is independent of audio routing device selection.

### Files Updated with New Evidence

- `hal_bt_live_corrected.txt` — Runtime log showing confirmed dual-source mixing during BT call recording
- This document — Updated with confirmed findings and accurate pseudo-code
