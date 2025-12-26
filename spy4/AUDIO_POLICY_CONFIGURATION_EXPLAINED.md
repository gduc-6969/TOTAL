# Explanation — audio_policy_configuration_sec.xml

This document explains the structure and important elements of `audio_policy_configuration_sec.xml` (the Samsung-sec variant of the Android audio policy configuration) and how the values in it relate to the device's audio routing and recording behavior (including Telephony Rx and call-recording implications).

Use this file as a reference when debugging HAL behavior, interpreting ABOX routing, or correlating `adb logcat` traces that mention routing, `Telephony Rx`, or `primary-in`.

---

## 1. High-level structure

The file is an XML audio policy configuration used by the vendor HAL (Audio HAL) to describe available audio resources and routing rules to the Android audio policy manager. The main top-level elements:

- `<globalConfiguration>`: global flags (e.g., speaker DRC enabled/disabled)
- `<modules>`: one or more audio modules (this file contains a `primary` module)
- Module child elements:
  - `<attachedDevices>`: logical devices recognized by the module
  - `<defaultOutputDevice>`: default output device (Speaker for this module)
  - `<mixPorts>`: defines input/output/role ports and profiles (capabilities)
  - `<devicePorts>`: concrete device entries describing role, type and supported formats
  - `<routes>`: mapping rules that connect source mixPorts or device ports to sinks

The configuration is vendor-supplied and tells the Android audio framework what devices the HAL supports and how it expects to route audio in various use cases.

---

## 2. Module: `primary` (summary)

This module is the main audio module (primary audio device). Key points:

- `halVersion="2.0"` indicates the HAL interface version expected by this policy.
- `attachedDevices` includes `Telephony Rx` as an attached source — crucial because it shows the HAL advertises a Telephony Rx input to the framework (important for call-recording and dual-source capture).
- `defaultOutputDevice` is `Speaker` (common for phone profiles).

The `primary` module contains several `mixPorts` and `devicePorts` that together describe how audio flows in/out of the HAL.

---

## 3. mixPorts explained (important for routing and recording)

`mixPorts` map logical audio roles to formats and channel masks. Notable entries in this file:

- `primary-out`, `deep-buffer`, `fast` — output mix ports used for normal playback, deep-buffer playback, and low-latency playback respectively. These are the sources for output routes.

- `mmap_no_irq_out`, `direct_pcm`, `compressed_offload` — direct and offload outputs used for specialized playback paths.

- `primary-in` — this is the key input mixPort (role="sink") that the framework will use for recording. Important features:
  - `format="AUDIO_FORMAT_PCM_16_BIT"` and sampling rates including 8000..48000
  - `channelMasks` include `AUDIO_CHANNEL_IN_VOICE_UPLINK` and `AUDIO_CHANNEL_IN_VOICE_DNLINK` — this indicates the input port can represent telephony uplink and downlink channels (i.e., the HAL exposes telephony-specific channel masks). That is central to any vendor dual-source recording behavior because it gives the framework a way to select telephony-specific input channels (e.g., Telephony Rx).

- The presence of `AUDIO_CHANNEL_IN_VOICE_DNLINK` signals the HAL is capable of handling (or at least advertising) “downlink” (remote party) audio as an input sink type.

---

## 4. devicePorts (what devices exist and their roles)

`devicePorts` list actual device types the HAL offers. Key devices that affect call recording:

- Output device ports: `Earpiece`, `Speaker`, `BT SCO`, `BT SCO Headset`, `BT A2DP Out`, etc. These drive playback routing for voice and media.

- Input device ports: `Built-In Mic`, `Built-In Back Mic`, `Built-In 2 Mic`, `BT SCO Headset Mic`, and crucially `Telephony Rx` (type `AUDIO_DEVICE_IN_TELEPHONY_RX`).

Why `Telephony Rx` matters:
- It is a logical input representing telephony downlink audio (remote party) as an input device for capture.
- When the audio policy advertises this device, the framework (and the HAL) can present or create input streams that include telephony Rx as a source to MediaRecorder/AudioRecord. This is the foundation for vendor HAL dual-source (both sides) capture.

Note: The `BT SCO Headset Mic` device indicates support for the remote BT microphone (SCO mic) as an input source.

---

## 5. routes (how sources map to sinks)

`<routes>` define which sources feed which sinks. Important routes:

- Output routes for device sinks (Earpiece, Speaker, BT SCO, etc.) specify the `sources` that can be used to drive those sinks (e.g., `primary-out, deep-buffer, fast`). This controls playback.

- The **primary-in route** is defined as a `mix` whose `sources` include:
  - Built-In Mic, Built-In Back Mic, Built-In 2 Mic
  - `BT SCO Headset Mic`
  - `Telephony Rx`  <-- this is crucial
  - FM Tuner, Aux Device In, USB Headset In

This list explicitly shows `Telephony Rx` is considered a source that can be mixed into `primary-in`. That matches our runtime evidence that the HAL/framework can create input streams referencing Telephony Rx — enabling dual-source capture when HAL and policy allow.

---

## 6. How this file maps to observed dual-recording behavior

Use the `mixPorts`, the presence of `Telephony Rx`, and the `primary-in` route to explain vendor dual-recording:

1. `Telephony Rx` exists in `devicePorts` and is listed as a source for `primary-in`. That means the vendor policy advertises telephony downlink as a capture-able input.

2. `primary-in` supports `AUDIO_CHANNEL_IN_VOICE_DNLINK` and `AUDIO_CHANNEL_IN_VOICE_UPLINK` in its profile, indicating telephony uplink/downlink channel semantics are supported. That directly enables the HAL to present dual channels (uplink & downlink) to the framework.

3. When the HAL (audio_hw_primary) creates a call-record input it can present two tracks or a telephony DNLINK channel in `primary-in` if the system allows access — this is consistent with log lines like `callrec_in-in_update_sink_metadata: This stream has 2 tracks` observed previously.

4. Access control in the HAL or system (native toggle, privileged system apps) can still gate whether third-party apps can open streams that include Telephony Rx. The policy file itself only advertises capability — the HAL binary and the vendor telephony integration decide actual availability at runtime.

---

## 7. Why BT SCO sometimes gives partial dual-record access even when toggle is OFF

This policy includes BT SCO related ports (`BT SCO`, `BT SCO Headset`, `BT SCO Headset Mic`) and includes `Telephony Rx` as a primary-in source. In practice:

- The HAL + audio policy may allow a **restricted** path when BT SCO is active: the system routes telephony downlink through SCO logic and the HAL may expose a limited Telephony Rx feed associated with the BT SCO route even when the full Telephony Rx capture is gated. This aligns with your tests showing quiet/attenuated remote audio with BT earpiece when the native toggle is OFF.

- The presence of `Telephony Rx` in `primary-in` combined with BT SCO devicePorts makes it possible for the HAL vendor implementation to provide a graduated access level: full Telephony Rx capture only when system toggle is ON (full access), and limited/attenuated Telephony Rx via BT SCO routing when toggle is OFF (partial access).

---

## 8. Practical debugging / test commands

Run these while reproducing a call recording test to observe how routing and policy interact.

- Show runtime routing and audio policy (framework):

```powershell
adb shell dumpsys media.audio_policy
adb shell dumpsys media.audio_flinger
```

- Watch HAL logs (filter for routing/callrec messages):

```powershell
adb logcat -v time -s audio_hw_primary AudioFlinger AudioTrack AudioRecord | Select-String "callrec_in|input_source|routing|Telephony|bt-sco"
```

- Confirm device capabilities via the policy file (already in workspace):

```powershell
# local: view the file
Get-Content d:\Mobile\spy4\audio_policy_configuration_sec.xml -Raw | Select-String "Telephony Rx" -Context 2,2
```

---

## 9. Key takeaways for call-recording implementers

- `Telephony Rx` being listed in `devicePorts` and `primary-in` is a strong indicator that the HAL and vendor policy *can* support telephony downlink capture. This is the vendor-level capability required for clean dual-source recording.

- The policy advertises capability, but **runtime availability** is governed by the HAL implementation and possibly by privileged system services or toggles (e.g., Samsung's native auto-record toggle). Policy presence ≠ guaranteed access.

- BT SCO ports and Telephony Rx together allow the vendor to implement graduated access levels (partial access via SCO, full access via system toggle). This explains your observed behaviors.

- If you need to test or enable dual capture in your app, correlate `adb logcat` routing messages and `dumpsys media.audio_policy` with the policy file to infer whether Telephony Rx is being exposed at runtime.

---

## 10. References and next steps

- File in workspace: `d:\Mobile\spy4\audio_policy_configuration_sec.xml`
- Example HAL logs: `d:\Mobile\spy4\hal_bt_live_corrected.txt`
- To go deeper: inspect the vendor HAL binary (`audio_hw_primary.so`) for code paths that gate `Telephony Rx` access, or instrument the HAL (requires root or vendor debug builds).

If you want, I can:
- Produce a short checklist for runtime log grep patterns to detect when Telephony Rx is exposed,
- Draft a compact troubleshooting script that runs `adb` commands and pulls the relevant log lines during a call, or
- Attempt to map specific element values to ABOX scenario names (`cp_call-bt`, `cp_call-spk`, etc.) to match the policy to the firmware scenarios.

Which of those would you like next?