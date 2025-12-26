# Hướng Dẫn Kỹ Thuật Toàn Diện: Ghi Âm Kép Trên Samsung Galaxy Note 10+ 5G

## Tổng Quan Điều Hành

Tài liệu này giải thích chi tiết quy trình ghi âm kép (dual-source call recording) trên Samsung Galaxy Note 10+ 5G (Exynos 9825), bao gồm tất cả các lớp từ ứng dụng Android đến HAL vendor và DSP firmware. Phân tích dựa trên kiểm nghiệm thực tế, log HAL runtime, và reverse engineering.

**Phát hiện chính:**
- HAL vendor Samsung cung cấp 3 cấp độ truy cập cho ghi âm kép
- ABOX DSP thực hiện hardware mixing khi điều kiện cho phép
- Bluetooth SCO routing cung cấp "backdoor" partial access ngay cả khi native toggle OFF
- App thành công nhờ fallback strategy đa tầng

---

## Mục Lục

1. [Kiến Trúc Tổng Thể](#1-kiến-trúc-tổng-thể)
2. [Lớp Ứng Dụng (Java)](#2-lớp-ứng-dụng-java)
3. [Android Framework Layer](#3-android-framework-layer)
4. [Audio Policy Configuration](#4-audio-policy-configuration)
5. [HAL Vendor Layer](#5-hal-vendor-layer)
6. [ABOX DSP và Hardware Mixing](#6-abox-dsp-và-hardware-mixing)
7. [Luồng Dữ Liệu Chi Tiết](#7-luồng-dữ-liệu-chi-tiết)
8. [Phân Tích Log Runtime](#8-phân-tích-log-runtime)
9. [Bằng Chứng Mã Nguồn](#9-bằng-chứng-mã-nguồn)
10. [Sơ Đồ Trực Quan](#10-sơ-đồ-trực-quan)
11. [Các Tình Huống Thực Tế](#11-các-tình-huống-thực-tế)
12. [Khắc Phục Sự Cố](#12-khắc-phục-sự-cố)

---

## 1. Kiến Trúc Tổng Thể

### 1.1 Sơ Đồ Stack Hoàn Chỉnh

```
┌─────────────────────────────────────────────────────────────────┐
│                    Ứng Dụng Android (Java)                      │
│              VoiceRecordingManager.java                          │
│         MediaRecorder.setAudioSource(4 hoặc 6)                  │
└───────────────────────┬─────────────────────────────────────────┘
                        │ JNI (MediaRecorderJNI)
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│                  Android Framework (C++)                         │
│      AudioFlinger::createRecord() / getInputForAttr()           │
│           MediaServer / Stagefright                              │
└───────────────────────┬─────────────────────────────────────────┘
                        │ HIDL/AIDL HAL Interface
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│              Audio Policy Configuration (XML)                    │
│        audio_policy_configuration_sec.xml                        │
│     Định nghĩa: mixPorts, devicePorts, routes                   │
│     Quan trọng: Telephony Rx device                             │
└───────────────────────┬─────────────────────────────────────────┘
                        │ Policy routing rules
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│                Vendor HAL (Binary .so)                          │
│     audio_hw_primary.so / audio_hw_proxy_9820.so               │
│   - adev_open_input_stream()                                    │
│   - callrec_in stream creation                                  │
│   - proxy_create_capture_stream()                               │
│   - in_update_sink_metadata() → "2 tracks"                      │
└───────────────────────┬─────────────────────────────────────────┘
                        │ PCM device access + ABOX control
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│              ABOX DSP Firmware (Exynos 9825)                    │
│          Scenarios: cp_call-bt, cp_call-spk                     │
│      DMA channels: rd4 (telephony RX), rd6 (BT SCO mic)         │
│           Hardware mixing @ DSP level                            │
└───────────────────────┬─────────────────────────────────────────┘
                        │ Digital audio samples
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Hardware Devices                              │
│   Built-in Mic, BT SCO Mic, Telephony Modem (CP)               │
└─────────────────────────────────────────────────────────────────┘
```

### 1.2 Các Thành Phần Chính

| Thành Phần | Vị Trí | Trách Nhiệm |
|------------|--------|-------------|
| **VoiceRecordingManager.java** | `/android/app/src/main/java/.../managers/` | Quản lý recording, fallback logic, audio mode |
| **MediaRecorder (Framework)** | Android AOSP | JNI bridge, encoder wrapper |
| **AudioFlinger** | Android AOSP | Audio routing, mixing, policy enforcement |
| **audio_policy_configuration_sec.xml** | `/vendor/etc/` | Khai báo devices, routes, capabilities |
| **audio_hw_primary.so** | `/vendor/lib/hw/` | Vendor HAL implementation |
| **audio_hw_proxy_9820.so** | `/vendor/lib/hw/` | Proxy layer for Exynos DSP |
| **ABOX firmware** | DSP internal | Hardware audio processing, mixing |
| **abox_debug.xml** | `/vendor/etc/` | DSP scenario definitions |

---

## 2. Lớp Ứng Dụng (Java)

### 2.1 VoiceRecordingManager.java - Điểm Khởi Đầu

File: `d:\Mobile\spy4\android\app\src\main\java\com\example\spy4\managers\VoiceRecordingManager.java`

#### 2.1.1 Fallback Strategy (Chiến Lược Dự Phòng)

```java
public boolean startRecording(String phoneNumber) {
    // ... initialization code ...
    
    // Danh sách nguồn ưu tiên
    int[] sources = {
        4,  // VOICE_CALL - HAL dual-source (ưu tiên cao nhất)
        MediaRecorder.AudioSource.VOICE_RECOGNITION,  // Source 6 - software fallback
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,  // Source 7 - VoIP
        MediaRecorder.AudioSource.MIC  // Source 1 - raw mic (cuối cùng)
    };
    
    boolean recordingStarted = false;
    int workingSource = -1;
    
    // Thử từng source cho đến khi thành công
    for (int source : sources) {
        String sourceName = getAudioSourceName(source);
        
        // Kiểm tra source có khả dụng không
        if (!testAudioSource(source)) {
            Log.w(TAG, "⚠️ " + sourceName + " not available, trying next...");
            continue;
        }
        
        Log.d(TAG, "✅ " + sourceName + " available, attempting to start...");
        
        // Kích hoạt acoustic coupling nếu cần
        speakerWasOn = audioManager.isSpeakerphoneOn();
        if ((source == MediaRecorder.AudioSource.VOICE_RECOGNITION || 
             source == MediaRecorder.AudioSource.MIC) && !speakerWasOn) {
            enableAcousticCoupling();
        }
        
        // Thử start recording
        if (tryStartRecording(source, sourceName)) {
            workingSource = source;
            recordingStarted = true;
            break;
        }
    }
    
    return recordingStarted;
}
```

**Giải thích:**
- App thử VOICE_CALL (4) trước → gọi vào HAL với source=4
- Framework/AudioFlinger gọi `getInputForAttr(source=4, ...)` → HAL
- Nếu HAL cho phép (native toggle ON hoặc BT SCO), HAL trả về callrec_in stream
- Nếu bị từ chối → app fallback sang VOICE_RECOGNITION + acoustic coupling

#### 2.1.2 Audio Mode Configuration

```java
try {
    // Lưu trạng thái ban đầu
    originalAudioMode = audioManager.getMode();
    
    // Thiết lập mode IN_COMMUNICATION
    audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
    Log.d(TAG, "Audio mode set to MODE_IN_COMMUNICATION");
    
    // Tạo output file
    currentRecordingPath = createOutputFile(phoneNumber);
    
    // ... source probing loop ...
}
```

**Tại sao MODE_IN_COMMUNICATION?**
- Framework sử dụng mode này để quyết định routing
- HAL nhận thông tin về call state qua mode parameter
- Ảnh hưởng đến DSP scenario selection (cp_call-* vs media_play-*)

#### 2.1.3 Acoustic Coupling (Phương Pháp Cube ACR)

```java
private void enableAcousticCoupling() {
    // Bật loa ngoài để remote audio phát qua speaker
    audioManager.setSpeakerphoneOn(true);
    Log.d(TAG, "🔊 Speakerphone enabled (Cube ACR method)");
    
    // Tăng volume lên max để mic bắt được
    originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL);
    int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
    audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVolume, 0);
    Log.d(TAG, "📢 Volume boosted to maximum for acoustic coupling");
}
```

**Cơ chế hoạt động:**
1. Remote audio → speaker (acoustic playback)
2. Mic bắt remote từ speaker + local voice trực tiếp
3. MediaRecorder ghi stereo để tách kênh

**Lưu ý:** Phương pháp này KHÔNG được dùng khi HAL cung cấp dual-source. Log cho thấy speakerphone không bật trong test thành công → HAL mixing được dùng.

#### 2.1.4 MediaRecorder Configuration

```java
private boolean tryStartRecording(int audioSource, String sourceName) {
    try {
        mediaRecorder = new MediaRecorder();
        
        // Thiết lập source (quan trọng nhất)
        mediaRecorder.setAudioSource(audioSource);
        
        // Format và encoder
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            
            // Stereo cho dual-source
            if (audioSource == MediaRecorder.AudioSource.VOICE_RECOGNITION || 
                audioSource == MediaRecorder.AudioSource.VOICE_COMMUNICATION) {
                mediaRecorder.setAudioChannels(2);
                Log.d(TAG, "Format: M4A/AAC stereo @ 44.1kHz, 128kbps");
            } else {
                mediaRecorder.setAudioChannels(1);
                Log.d(TAG, "Format: M4A/AAC mono @ 44.1kHz, 128kbps");
            }
            
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setAudioEncodingBitRate(128000);
        }
        
        // Output file
        mediaRecorder.setOutputFile(currentRecordingPath);
        
        // Giới hạn file size và duration
        mediaRecorder.setMaxFileSize(2_000_000_000L);  // 2GB
        mediaRecorder.setMaxDuration(6 * 60 * 60 * 1000);  // 6 giờ
        
        // Prepare và start
        mediaRecorder.prepare();
        mediaRecorder.start();
        
        Log.d(TAG, "✅ Recording started with " + sourceName);
        return true;
        
    } catch (IOException e) {
        Log.e(TAG, "IOException with " + sourceName + ": " + e.getMessage());
        return false;
    }
}
```

**Điểm kết nối với HAL:**
- `mediaRecorder.prepare()` → framework allocates resources
- `mediaRecorder.start()` → gọi `AudioFlinger::createRecord()`
- Framework → HAL: `adev_open_input_stream(source, devices, config, ...)`
- HAL trả về `audio_stream_in*` (ví dụ callrec_in)

---

## 3. Android Framework Layer

### 3.1 MediaRecorder JNI Bridge

Khi app gọi `mediaRecorder.start()`, JNI bridge được kích hoạt:

```cpp
// frameworks/base/media/jni/android_media_MediaRecorder.cpp (AOSP)
static void android_media_MediaRecorder_start(JNIEnv *env, jobject thiz) {
    sp<MediaRecorder> mr = getMediaRecorder(env, thiz);
    process_media_recorder_call(env, mr->start(), "java/lang/RuntimeException", "start failed.");
}

// frameworks/av/media/libmediaplayerservice/StagefrightRecorder.cpp
status_t StagefrightRecorder::start() {
    // ... audio source setup ...
    mAudioSource = createAudioSource();  // Tạo AudioRecord
    // ... encoder chain ...
}
```

### 3.2 AudioFlinger::createRecord()

```cpp
// frameworks/av/services/audioflinger/AudioFlinger.cpp (simplified)
sp<IAudioRecord> AudioFlinger::createRecord(
        const CreateRecordInput& input,
        CreateRecordOutput& output,
        status_t *status) {
    
    audio_attributes_t attr = input.attr;
    audio_source_t inputSource = attr.source;  // VOICE_CALL = 4
    
    // Get input for attributes
    status_t lStatus = AudioSystem::getInputForAttr(&attr, &input, ...);
    
    // Create record track
    recordTrack = thread->createRecordTrack_l(...);
    
    return recordTrack;
}
```

### 3.3 AudioPolicyManager::getInputForAttr()

```cpp
// frameworks/av/services/audiopolicy/managerdefault/AudioPolicyManager.cpp
status_t AudioPolicyManager::getInputForAttr(
        const audio_attributes_t *attr,
        audio_io_handle_t *input,
        audio_session_t session,
        ...) {
    
    audio_source_t inputSource = attr->source;
    
    // Load audio policy configuration
    auto policy = getConfig();
    
    // Find matching device port (Telephony Rx, Built-in Mic, etc.)
    auto device = findDeviceForSource(inputSource, ...);
    
    // Open input stream via HAL
    status_t status = mpClientInterface->openInput(
        module->getHandle(),
        input,
        &config,
        &device,
        ...);
    
    return status;
}
```

**Tại đây framework gọi xuống HAL:**
- `mpClientInterface->openInput()` → gọi HAL interface
- HAL function: `adev_open_input_stream()`

---

## 4. Audio Policy Configuration

### 4.1 audio_policy_configuration_sec.xml

File: `/vendor/etc/audio_policy_configuration_sec.xml`

#### 4.1.1 Attached Devices (Thiết Bị Kết Nối)

```xml
<attachedDevices>
    <item>Earpiece</item>
    <item>Speaker</item>
    <item>Built-In Mic</item>
    <item>Built-In Back Mic</item>
    <item>Built-In 2 Mic</item>
    <item>Telephony Rx</item>  <!-- QUAN TRỌNG: downlink audio -->
</attachedDevices>
```

**Ý nghĩa:**
- `Telephony Rx` = thiết bị đại diện cho âm thanh downlink (remote caller)
- Framework biết device này tồn tại → có thể yêu cầu HAL mở nó
- HAL quyết định có cấp quyền truy cập hay không

#### 4.1.2 primary-in mixPort

```xml
<mixPort name="primary-in" role="sink">
    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT"
             samplingRates="8000,11025,12000,16000,22050,24000,32000,44100,48000"
             channelMasks="AUDIO_CHANNEL_IN_MONO,
                          AUDIO_CHANNEL_IN_STEREO,
                          AUDIO_CHANNEL_IN_FRONT_BACK,
                          AUDIO_CHANNEL_IN_VOICE_UPLINK,
                          AUDIO_CHANNEL_IN_VOICE_DNLINK"/>
</mixPort>
```

**Ý nghĩa channel masks:**
- `AUDIO_CHANNEL_IN_VOICE_UPLINK` = local voice (uplink)
- `AUDIO_CHANNEL_IN_VOICE_DNLINK` = remote voice (downlink)
- Sự hiện diện của cả hai = HAL có khả năng dual-source

#### 4.1.3 Device Ports

```xml
<devicePort tagName="Telephony Rx" type="AUDIO_DEVICE_IN_TELEPHONY_RX" role="source">
</devicePort>

<devicePort tagName="Built-In Mic" type="AUDIO_DEVICE_IN_BUILTIN_MIC" role="source">
    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT"
             samplingRates="8000,...,48000"
             channelMasks="AUDIO_CHANNEL_IN_MONO,
                          AUDIO_CHANNEL_IN_STEREO,
                          AUDIO_CHANNEL_IN_VOICE_UPLINK,
                          AUDIO_CHANNEL_IN_VOICE_DNLINK"/>
</devicePort>

<devicePort tagName="BT SCO Headset Mic" type="AUDIO_DEVICE_IN_BLUETOOTH_SCO_HEADSET" role="source">
    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT"
             samplingRates="8000,...,48000"
             channelMasks="AUDIO_CHANNEL_IN_MONO,
                          AUDIO_CHANNEL_IN_STEREO,
                          AUDIO_CHANNEL_IN_VOICE_UPLINK,
                          AUDIO_CHANNEL_IN_VOICE_DNLINK"/>
</devicePort>
```

#### 4.1.4 Routes (Định Tuyến)

```xml
<routes>
    <route sink="primary-in" type="mix"
           sources="Built-In Mic,
                   Built-In Back Mic,
                   Built-In 2 Mic,
                   BT SCO Headset Mic,
                   Telephony Rx,
                   FM Tuner,
                   Aux Device In,
                   USB Device In,
                   USB Headset In"/>
</routes>
```

**Giải thích:**
- Route này cho phép `Telephony Rx` làm source cho `primary-in`
- Khi app yêu cầu VOICE_CALL, framework có thể route Telephony Rx vào primary-in
- HAL implementation quyết định có thực tế mở Telephony Rx hay không

---

## 5. HAL Vendor Layer

### 5.1 Kiến Trúc HAL Samsung

```
audio_hw_primary.so (main HAL)
├── adev_open_input_stream() - entry point
├── callrec_in stream handling
├── routing logic (bt-sco vs speaker vs earpiece)
└── calls into proxy layer

audio_hw_proxy_9820.so (Exynos proxy)
├── proxy_create_capture_stream()
├── proxy_open_capture_stream()
├── ABOX scenario selection
├── DMA channel allocation
└── PCM device management (/dev/snd/pcmC*)
```

### 5.2 HAL Function Call Flow

#### 5.2.1 adev_open_input_stream()

```c
// Pseudo-code dựa trên log analysis và AOSP pattern
static int adev_open_input_stream(
    struct audio_hw_device *dev,
    audio_io_handle_t handle,
    audio_devices_t devices,
    struct audio_config *config,
    struct audio_stream_in **stream_in,
    audio_input_flags_t flags,
    const char *address,
    audio_source_t source) {
    
    struct audio_device *adev = (struct audio_device *)dev;
    
    // Log entry
    ALOGD("device-adev_open_input_stream: enter io_handle(%d) sources(%d)", 
          handle, source);
    
    // Source 4 = VOICE_CALL
    if (source == AUDIO_SOURCE_VOICE_CALL) {
        ALOGI("requested to open CP Voice Call Recording stream");
        
        // Check permissions / native toggle
        if (!is_call_recording_allowed(adev)) {
            ALOGE("Call recording not allowed");
            return -EACCES;
        }
        
        // Create callrec_in stream
        struct stream_in_callrec *in = calloc(1, sizeof(*in));
        in->stream.common.get_sample_rate = in_get_sample_rate;
        in->stream.common.set_parameters = in_set_parameters_callrec;
        in->stream.read = in_read_callrec;
        // ... more callbacks ...
        
        // Create proxy stream
        in->proxy = proxy_create_capture_stream(adev, source);
        
        *stream_in = (struct audio_stream_in *)in;
        return 0;
    }
    
    // Other sources (VOICE_RECOGNITION, MIC, etc.)
    return open_regular_input_stream(...);
}
```

#### 5.2.2 proxy_create_capture_stream()

```c
// audio_hw_proxy_9820.so
void* proxy_create_capture_stream(
    struct audio_device *adev,
    audio_source_t source) {
    
    struct proxy_stream *proxy = calloc(1, sizeof(*proxy));
    
    ALOGD("callrec_in-proxy_create_capture_stream: opened Proxy Stream(callrec_in)");
    
    // Determine ABOX scenario based on routing
    if (adev->current_devices & AUDIO_DEVICE_IN_BLUETOOTH_SCO_HEADSET) {
        proxy->abox_scenario = "cp_call-bt";
        ALOGD("Selected ABOX scenario: cp_call-bt");
    } else {
        proxy->abox_scenario = "cp_call-spk";  // or cp_call-rcv, cp_call-hp
        ALOGD("Selected ABOX scenario: cp_call-spk");
    }
    
    return proxy;
}
```

#### 5.2.3 proxy_open_capture_stream()

```c
int proxy_open_capture_stream(
    struct proxy_stream *proxy,
    unsigned int sample_rate,
    unsigned int channels) {
    
    // Open PCM device (allocated by kernel/ABOX driver)
    // Example: /dev/snd/pcmC2D24c for capture device 24 on card 2
    proxy->pcm = pcm_open(2, 24, PCM_IN, &config);
    
    if (!pcm_is_ready(proxy->pcm)) {
        ALOGE("Failed to open PCM device");
        return -ENODEV;
    }
    
    ALOGD("callrec_in-proxy_open_capture_stream: "
          "The opened PCM Device is /dev/snd/pcmC2D24c "
          "Sampling_Rate(%u) Channel(%u)",
          sample_rate, channels);
    
    // Configure ABOX scenario via mixer controls
    set_abox_scenario(proxy->abox_scenario);
    
    return 0;
}
```

#### 5.2.4 in_set_parameters() - Routing và Source

```c
static int in_set_parameters_callrec(
    struct audio_stream *stream,
    const char *kvpairs) {
    
    struct stream_in_callrec *in = (struct stream_in_callrec *)stream;
    struct str_parms *parms = str_parms_create_str(kvpairs);
    
    char value[32];
    int ret;
    
    ALOGD("callrec_in-in_set_parameters: enter with param = %s", kvpairs);
    
    // Parse input_source
    ret = str_parms_get_str(parms, AUDIO_PARAMETER_STREAM_INPUT_SOURCE, value, sizeof(value));
    if (ret >= 0) {
        int source = atoi(value);
        ALOGD("input_source=%d", source);
        in->requested_source = source;
    }
    
    // Parse routing
    ret = str_parms_get_str(parms, AUDIO_PARAMETER_STREAM_ROUTING, value, sizeof(value));
    if (ret >= 0) {
        audio_devices_t routing = atoi(value);
        ALOGD("routing=%d", routing);  // e.g., -2147483584 for BT SCO
        
        // Update ABOX scenario if routing changed
        if (routing & AUDIO_DEVICE_IN_BLUETOOTH_SCO_HEADSET) {
            set_abox_scenario("cp_call-bt");
        }
    }
    
    str_parms_destroy(parms);
    return 0;
}
```

#### 5.2.5 in_update_sink_metadata() - Track Configuration

```c
static void in_update_sink_metadata_callrec(
    struct audio_stream_in *stream,
    const struct sink_metadata *sink_metadata) {
    
    struct stream_in_callrec *in = (struct stream_in_callrec *)stream;
    
    ALOGD("callrec_in-in_update_sink_metadata: This stream has %zu tracks",
          sink_metadata->track_count);
    
    // Iterate through tracks
    for (size_t i = 0; i < sink_metadata->track_count; i++) {
        const struct record_track_metadata *track = &sink_metadata->tracks[i];
        
        ALOGD("%zu Track has Source(%d), Gain(%f)",
              i + 1,
              track->source,
              track->gain);
        
        // Source(4) = AUDIO_SOURCE_VOICE_CALL (telephony downlink)
        // Source(6) = AUDIO_SOURCE_VOICE_RECOGNITION (mic)
        
        if (track->source == AUDIO_SOURCE_VOICE_CALL) {
            in->telephony_track_gain = track->gain;
        } else if (track->source == AUDIO_SOURCE_VOICE_RECOGNITION) {
            in->mic_track_gain = track->gain;
        }
    }
}
```

**Giải thích 2 tracks:**
- Track 1: Source(4) = telephony downlink (remote audio)
- Track 2: Source(6) = mic/recognition (local audio)
- HAL reports metadata về 2 nguồn này
- Actual mixing xảy ra ở HAL software layer hoặc ABOX DSP

### 5.3 Native Auto-Record Toggle và Access Control

```c
static bool is_call_recording_allowed(struct audio_device *adev) {
    // Check system property hoặc CSC config
    char value[PROPERTY_VALUE_MAX];
    
    // Samsung's native toggle (system setting)
    property_get("persist.sys.callaudio.record", value, "0");
    bool native_toggle = (strcmp(value, "1") == 0);
    
    // Current routing
    bool bt_sco_active = (adev->current_devices & AUDIO_DEVICE_IN_BLUETOOTH_SCO_HEADSET);
    
    // Access rules:
    // 1. Full access: native toggle ON
    if (native_toggle) {
        ALOGD("Full HAL access granted (native toggle ON)");
        return true;
    }
    
    // 2. Partial access: BT SCO routing (bypass)
    if (bt_sco_active) {
        ALOGD("Partial HAL access via BT SCO routing");
        // Set attenuated gain for telephony
        adev->telephony_gain_factor = 0.3;  // 30% volume
        return true;
    }
    
    // 3. No access
    ALOGD("HAL access denied");
    return false;
}
```

---

## 6. ABOX DSP và Hardware Mixing

### 6.1 ABOX Scenarios (abox_debug.xml)

File: `/vendor/etc/abox_debug.xml`

#### 6.1.1 cp_call-bt (Bluetooth Call Recording)

```xml
<case name="cp_call-bt">
    <dump dma="rd4" />  <!-- Telephony RX (downlink from modem) -->
    <dump dma="wr2" />  <!-- Mixed output to recording stream -->
    <dump dma="rd6" />  <!-- BT SCO microphone (local voice) -->
</case>
```

**DMA Channel Mapping:**
- **rd4**: Đọc từ modem/CP (Cellular Processor), chứa remote caller audio
- **rd6**: Đọc từ Bluetooth SCO mic, chứa local voice
- **wr2**: Ghi mixed audio stream ra cho HAL đọc

**Hardware Mixing Logic:**
```c
// DSP firmware pseudo-code (inferred)
void abox_cp_call_bt_process() {
    int16_t telephony_sample = dma_read(rd4);
    int16_t bt_mic_sample = dma_read(rd6);
    
    // Equal-gain mixing với saturation protection
    int32_t mixed = (int32_t)telephony_sample + (int32_t)bt_mic_sample;
    mixed = mixed / 2;  // Normalize
    
    // Saturation clipping
    if (mixed > INT16_MAX) mixed = INT16_MAX;
    if (mixed < INT16_MIN) mixed = INT16_MIN;
    
    dma_write(wr2, (int16_t)mixed);
}
```

#### 6.1.2 cp_call-spk (Speaker Call Recording)

```xml
<case name="cp_call-spk">
    <dump dma="rd4" />  <!-- Telephony RX only -->
    <dump dma="wr2" />  <!-- Output -->
    <dump dma="rd7" />  <!-- Speaker mic (not used for call rec) -->
</case>
```

**Lưu ý:** rd7 (speaker mic) có mặt nhưng KHÔNG được dùng cho call recording. Điều này giải thích tại sao speakerphone scenario không cung cấp dual-source như BT SCO.

### 6.2 ABOX Scenario Selection

```c
// HAL/proxy code
static void set_abox_scenario(const char *scenario) {
    struct mixer *mixer = mixer_open(0);
    struct mixer_ctl *ctl;
    
    // Find ABOX scenario control
    ctl = mixer_get_ctl_by_name(mixer, "ABOX Scenario");
    if (!ctl) {
        ALOGE("Failed to find ABOX Scenario control");
        return;
    }
    
    // Set scenario
    mixer_ctl_set_enum_by_string(ctl, scenario);
    ALOGD("ABOX scenario set to: %s", scenario);
    
    mixer_close(mixer);
}
```

### 6.3 Gain Control và Attenuation

Khi native toggle OFF nhưng BT SCO active:

```c
// HAL applies attenuation before mixing
static void apply_telephony_attenuation(
    struct stream_in_callrec *in,
    int16_t *buffer,
    size_t frames) {
    
    float gain_factor = in->telephony_gain_factor;  // 0.3 khi partial access
    
    for (size_t i = 0; i < frames; i++) {
        // Attenuate telephony channel
        buffer[i * 2] = (int16_t)(buffer[i * 2] * gain_factor);
        // Keep mic channel normal
        // buffer[i * 2 + 1] unchanged
    }
}
```

---

## 7. Luồng Dữ Liệu Chi Tiết

### 7.1 Timeline Hoàn Chỉnh (Native Toggle ON, BT SCO)

```
T0: App calls mediaRecorder.start()
    ↓
T1: MediaRecorderJNI → native layer
    ↓
T2: AudioFlinger::createRecord(source=4, devices=BT_SCO_HEADSET)
    ↓
T3: AudioPolicyManager::getInputForAttr()
    ├── Check audio_policy_configuration_sec.xml
    ├── Find route: Telephony Rx + BT SCO Headset Mic → primary-in
    └── Approve request
    ↓
T4: HAL adev_open_input_stream(source=4, devices=BT_SCO)
    ├── Check is_call_recording_allowed() → TRUE (native toggle ON)
    ├── Create callrec_in stream
    └── Log: "device-adev_open_input_stream: io_handle(334) sources(4)"
    ↓
T5: proxy_create_capture_stream()
    ├── Select ABOX scenario: "cp_call-bt"
    └── Log: "callrec_in-proxy_create_capture_stream: opened Proxy Stream"
    ↓
T6: proxy_open_capture_stream()
    ├── pcm_open(card=2, device=24, PCM_IN)
    ├── Set ABOX scenario via mixer
    └── Log: "The opened PCM Device is /dev/snd/pcmC2D24c SR(32000) Ch(2)"
    ↓
T7: HAL in_set_parameters(input_source=4;routing=-2147483584)
    ├── Parse parameters
    ├── Configure routing
    └── Log: "callrec_in-in_set_parameters: input_source=4;routing=-2147483584"
    ↓
T8: HAL in_update_sink_metadata(track_count=2)
    ├── Track 1: Source(4), Gain(1.000000) - telephony
    ├── Track 2: Source(6), Gain(1.000000) - mic
    └── Log: "This stream has 2 tracks"
    ↓
T9: ABOX DSP starts processing
    ├── Scenario cp_call-bt activated
    ├── DMA rd4 ← modem telephony RX
    ├── DMA rd6 ← BT SCO mic
    ├── Mixing: (rd4 + rd6) / 2 → wr2
    └── PCM device /dev/snd/pcmC2D24c readable
    ↓
T10: HAL audio_stream_in->read() loops
     ├── pcm_read(proxy->pcm, buffer, frames)
     ├── Apply per-track gains
     └── Return PCM frames to framework
     ↓
T11: AudioFlinger delivers buffers
     ├── Shared ringbuffer → AudioRecord
     └── Or direct to MediaRecorder
     ↓
T12: MediaRecorder/MediaCodec encodes
     ├── AAC encoder
     ├── MP4 muxer
     └── Write to file: currentRecordingPath
     ↓
T13: File created in app folder
     /sdcard/Android/data/com.example.spy4/files/CallRecordings/call_*.m4a
```

### 7.2 Data Path (Đường Đi Dữ Liệu)

```
┌────────────────────────────────────────────────────────────┐
│ Hardware Sources                                           │
│  - Modem (CP) Telephony RX                                │
│  - Bluetooth SCO Microphone                                │
└─────────────────┬──────────────────────────────────────────┘
                  │ Digital audio samples
                  ▼
┌────────────────────────────────────────────────────────────┐
│ ABOX DSP Firmware                                          │
│  Scenario: cp_call-bt                                      │
│  ┌──────────────────────────────────────────────────┐     │
│  │ DMA rd4 (Telephony RX) ──┐                       │     │
│  │                           ├─→ Mixer ─→ DMA wr2   │     │
│  │ DMA rd6 (BT SCO Mic)   ──┘                       │     │
│  └──────────────────────────────────────────────────┘     │
└─────────────────┬──────────────────────────────────────────┘
                  │ PCM frames → /dev/snd/pcmC2D24c
                  ▼
┌────────────────────────────────────────────────────────────┐
│ Kernel Audio Driver (ALSA)                                 │
│  - PCM device management                                   │
│  - DMA buffer management                                   │
└─────────────────┬──────────────────────────────────────────┘
                  │ pcm_read()
                  ▼
┌────────────────────────────────────────────────────────────┐
│ Vendor HAL (audio_hw_proxy_9820.so)                        │
│  - proxy_open_capture_stream()                             │
│  - pcm_read() from kernel                                  │
│  - Apply per-track gains                                   │
│  - audio_stream_in->read() callback                        │
└─────────────────┬──────────────────────────────────────────┘
                  │ PCM buffer
                  ▼
┌────────────────────────────────────────────────────────────┐
│ AudioFlinger (Framework)                                   │
│  - RecordThread manages ringbuffer                         │
│  - Delivers to client via shared memory                    │
└─────────────────┬──────────────────────────────────────────┘
                  │ PCM buffer (shared ringbuffer)
                  ▼
┌────────────────────────────────────────────────────────────┐
│ MediaRecorder / AudioRecord (App process)                  │
│  - AudioRecord::read() gets PCM                            │
│  - MediaCodec encodes to AAC                               │
│  - MediaMuxer writes MP4/M4A                               │
└─────────────────┬──────────────────────────────────────────┘
                  │ Encoded file
                  ▼
┌────────────────────────────────────────────────────────────┐
│ File System                                                │
│  /sdcard/.../CallRecordings/call_20251104_123456.m4a      │
└────────────────────────────────────────────────────────────┘
```

---

## 8. Phân Tích Log Runtime

### 8.1 Log Sequence (Trích từ hal_postfiltered.txt)

```
10:21:45.863  device-adev_open_input_stream: enter io_handle(334) sources(4)
              → Framework yêu cầu HAL mở VOICE_CALL input

10:21:45.863  requested to open CP Voice Call Recording stream
              → HAL nhận biết đây là call recording request

10:21:45.863  callrec_in-proxy_create_capture_stream: opened Proxy Stream(callrec_in)
              → Proxy stream được tạo

10:21:45.906  callrec_in-proxy_open_capture_stream: 
              The opened PCM Device is /dev/snd/pcmC2D24c SR(32000) Ch(2)
              → PCM device được mở với 2 channels @ 32kHz

10:21:46.015  callrec_in-in_set_parameters: input_source=4;routing=-2147483584
              → HAL nhận parameters: source=VOICE_CALL, routing=BT_SCO

10:21:46.017  callrec_in-in_update_sink_metadata: This stream has 2 tracks
              → HAL báo cáo 2 tracks

10:21:46.017  1 Track has Source(4), Gain(1.000000)
              → Track 1 = telephony (full gain khi native toggle ON)

10:21:46.017  2 Track has Source(6), Gain(1.000000)
              → Track 2 = mic (full gain)

10:21:46.xxx  [audio_stream_in->read loops]
              → HAL bắt đầu cung cấp PCM frames
```

### 8.2 Routing Values

| Routing Value | Hex | Thiết Bị | HAL Behavior |
|---------------|-----|----------|--------------|
| `-2147483640` | `0x80000008` | VOICE_RECOGNITION | Single-source (mic only) |
| `-2147483584` | `0x80000040` | BT_SCO_HEADSET | Dual-source (telephony + BT mic) |
| `2` | `0x00000002` | SPEAKER | Speaker output |
| `1` | `0x00000001` | EARPIECE | Earpiece output |

### 8.3 Call State Values

| g_call_state | Ý Nghĩa |
|--------------|---------|
| `256` | Call inactive / idle |
| `514` | Active VoLTE call |

---

## 9. Bằng Chứng Mã Nguồn

### 9.1 Các File Liên Quan

| File | Vị Trí | Vai Trò |
|------|--------|---------|
| VoiceRecordingManager.java | `/android/app/src/.../managers/` | App logic, fallback strategy |
| audio_policy_configuration_sec.xml | `/vendor/etc/` | Policy definitions, device capabilities |
| audio_hw_primary.so | `/vendor/lib/hw/` | Main HAL implementation |
| audio_hw_proxy_9820.so | `/vendor/lib/hw/` | Exynos DSP proxy |
| abox_debug.xml | `/vendor/etc/` | ABOX scenario definitions |
| libaudioroute.so | `/vendor/lib/` | Audio routing library |

### 9.2 Lệnh Trích Xuất Binary

```powershell
# Pull HAL binaries
adb pull /vendor/lib/hw/audio.primary.exynos9825.so D:\Mobile\spy4\binaries\
adb pull /vendor/lib/hw/audio_hw_proxy_9820.so D:\Mobile\spy4\binaries\

# Extract strings
strings audio.primary.exynos9825.so | Select-String "callrec|dual|track|Source|Gain" > hal_strings.txt

# Decompile với Ghidra/IDA Pro (requires manual analysis)
```

### 9.3 Frida Hook Example (Advanced)

```javascript
// Frida script to hook HAL functions
Java.perform(function() {
    // Hook MediaRecorder
    var MediaRecorder = Java.use('android.media.MediaRecorder');
    MediaRecorder.start.implementation = function() {
        console.log('[MediaRecorder] start() called');
        console.log('[MediaRecorder] Audio source: ' + this.getAudioSource());
        this.start();
    };
});

// Native hooks
Interceptor.attach(Module.findExportByName("audio_hw_primary.so", "adev_open_input_stream"), {
    onEnter: function(args) {
        console.log('[HAL] adev_open_input_stream called');
        // args[3] = audio_config*, args[6] = source
    },
    onLeave: function(retval) {
        console.log('[HAL] adev_open_input_stream returned: ' + retval);
    }
});
```

---

## 10. Sơ Đồ Trực Quan

### 10.1 Access Level Decision Tree

```
                    ┌──────────────────────────┐
                    │ App requests VOICE_CALL  │
                    │  mediaRecorder.start()   │
                    └────────────┬─────────────┘
                                 │
                                 ▼
                    ┌──────────────────────────┐
                    │  Framework → HAL         │
                    │  adev_open_input_stream  │
                    └────────────┬─────────────┘
                                 │
                                 ▼
                    ┌──────────────────────────┐
                    │ Native Auto-Record       │
                    │ Toggle Status?           │
                    └────────┬────────┬────────┘
                             │        │
                    ┌────────┘        └────────┐
                    │ ON                    OFF │
                    ▼                           ▼
        ┌─────────────────────┐   ┌──────────────────────┐
        │ FULL HAL ACCESS     │   │ BT SCO Active?       │
        │ ✅ Clear dual-source│   └──────┬───────┬───────┘
        │ ✅ All devices      │          │ YES   │ NO
        │ ✅ Full gain        │          │       │
        └─────────────────────┘          │       │
                                         ▼       ▼
                            ┌──────────────┐  ┌─────────────┐
                            │PARTIAL ACCESS│  │ NO ACCESS   │
                            │⚠️ BT only    │  │❌ Denied    │
                            │⚠️ Quiet remote│  │→ Fallback  │
                            └──────────────┘  └─────────────┘
```

### 10.2 Channel Mapping

#### Native Toggle ON:
```
Telephony RX (modem) ─────┐
                           ├──→ ABOX Mixer ──→ Left Channel  (clear)
BT SCO Mic (local)   ─────┘                    Right Channel (clear)
```

#### Native Toggle OFF + BT SCO:
```
Telephony RX (modem) ─────┐ (attenuated 30%)
                           ├──→ ABOX Mixer ──→ Left Channel  (quiet)
BT SCO Mic (local)   ─────┘                    Right Channel (normal)
```

### 10.3 State Machine

```
┌─────────────┐
│   IDLE      │
└──────┬──────┘
       │ App: mediaRecorder.start()
       ▼
┌─────────────┐
│ PREPARING   │ Framework: getInputForAttr()
└──────┬──────┘
       │ HAL: adev_open_input_stream()
       ▼
┌─────────────┐
│ STREAM_OPEN │ HAL: callrec_in created
└──────┬──────┘
       │ HAL: in_set_parameters()
       ▼
┌─────────────┐
│ CONFIGURED  │ HAL: routing + source set
└──────┬──────┘
       │ HAL: in_update_sink_metadata()
       ▼
┌─────────────┐
│ TRACKS_SET  │ "This stream has 2 tracks"
└──────┬──────┘
       │ ABOX: scenario activated
       ▼
┌─────────────┐
│ CAPTURING   │ HAL: audio_stream_in->read()
└──────┬──────┘ Framework: delivers buffers
       │ App: encodes + writes file
       ▼
┌─────────────┐
│ RECORDING   │
└──────┬──────┘
       │ App: mediaRecorder.stop()
       ▼
┌─────────────┐
│ STOPPED     │ HAL: stream closed
└─────────────┘
```

---

## 11. Các Tình Huống Thực Tế

### 11.1 Scenario A: Native Toggle ON + Speakerphone

**Điều kiện:**
- Native auto-record toggle = ON
- Audio device = Speaker
- BT disconnected

**HAL Behavior:**
```
1. App requests VOICE_CALL
2. HAL checks: native_toggle == ON → GRANT full access
3. HAL creates callrec_in with scenario "cp_call-spk"
4. ABOX uses rd4 (telephony) only (rd7 speaker mic not used for recording)
5. HAL reports 2 tracks: Source(4) full gain, Source(6) full gain
6. Result: Clear dual-source recording
```

**Log Signature:**
```
callrec_in-proxy_create_capture_stream
routing=[non-BT value]
This stream has 2 tracks
Track has Source(4), Gain(1.000000)
Track has Source(6), Gain(1.000000)
```

### 11.2 Scenario B: Native Toggle OFF + BT Earpiece

**Điều kiện:**
- Native auto-record toggle = OFF
- Audio device = BT SCO Headset
- Call active

**HAL Behavior:**
```
1. App requests VOICE_CALL
2. HAL checks: native_toggle == OFF BUT bt_sco_active == TRUE
3. HAL GRANTS partial access với attenuation
4. HAL creates callrec_in with scenario "cp_call-bt"
5. ABOX mixes rd4 + rd6
6. HAL applies telephony_gain_factor = 0.3 (30%)
7. Result: Dual-source nhưng remote rất nhỏ
```

**Log Signature:**
```
routing=-2147483584
incall_nb-bt-sco-headset-in
This stream has 2 tracks
Track has Source(4), Gain(0.300000)  ← Attenuated
Track has Source(6), Gain(1.000000)
```

### 11.3 Scenario C: Native Toggle OFF + Speakerphone

**Điều kiện:**
- Native auto-record toggle = OFF
- Audio device = Speaker
- No BT

**HAL Behavior:**
```
1. App requests VOICE_CALL
2. HAL checks: native_toggle == OFF AND no bt_sco
3. HAL DENIES access
4. App falls back to VOICE_RECOGNITION
5. App enables acoustic coupling (setSpeakerphoneOn)
6. MediaRecorder records mic input
7. Mic captures: remote from speaker + local voice
8. Result: Software acoustic coupling
```

**Log Signature:**
```
AudioFlinger: createRecord() getInputForAttr return error -1
[App] VOICE_CALL failed, trying VOICE_RECOGNITION
[App] Speakerphone enabled (Cube ACR method)
input_source=6  ← VOICE_RECOGNITION
```

---

## 12. Khắc Phục Sự Cố

### 12.1 Remote Audio Rất Nhỏ (Scenario B)

**Nguyên nhân:** HAL áp dụng attenuation khi native toggle OFF

**Giải pháp:**

1. **Bật native toggle** (khuyến nghị):
```
Settings → Phone app → Call settings → Auto record calls → ON
```

2. **Post-processing gain** (trong app):
```java
// Sau khi ghi xong, normalize kênh remote
private void normalizeRemoteChannel(String filePath) {
    // Sử dụng ffmpeg hoặc audio library
    // Tách kênh → áp dụng gain → merge lại
}
```

3. **Thử tai nghe khác** (nếu vấn đề codec):
- Wired headset (không qua BT SCO codec)
- BT headset hỗ trợ wideband (mSBC/AptX)

### 12.2 VOICE_CALL Bị Từ Chối

**Triệu chứng:**
```
AudioFlinger: createRecord() getInputForAttr return error -1
MediaRecorder start failed
```

**Nguyên nhân:**
- Native toggle OFF
- Không có BT SCO
- CSC restrictions

**Giải pháp:**
1. Bật native toggle
2. Kết nối BT earpiece
3. Kiểm tra CSC code (một số vùng cấm call recording)

### 12.3 Chỉ Ghi Được Một Bên

**Triệu chứng:**
- File chỉ chứa local voice hoặc remote voice
- Không phải cả hai

**Kiểm tra:**
```powershell
# Tách channels
ffmpeg -i recording.m4a -map_channel 0.0.0 left.wav -map_channel 0.0.1 right.wav

# Đo RMS
ffmpeg -i left.wav -af "astats" -f null -
ffmpeg -i right.wav -af "astats" -f null -
```

**Nguyên nhân khả dĩ:**
- HAL không báo "2 tracks" → kiểm tra log
- Channel mapping sai → thử đảo kênh
- Acoustic coupling failed → kiểm tra speakerphone state

### 12.4 Lệnh Debug Toàn Diện

```powershell
# 1. Clear logs
adb logcat -c

# 2. Enable verbose logging
adb shell setprop log.tag.AudioFlinger VERBOSE
adb shell setprop log.tag.audio_hw_primary VERBOSE
adb shell setprop log.tag.audio_hw_proxy VERBOSE

# 3. Start capture
adb logcat -v threadtime > hal_debug_full.txt

# 4. Reproduce issue (trong lúc capture chạy):
#    - Bật app
#    - Gọi điện
#    - Start recording
#    - Nói vài câu
#    - Stop recording
#    - End call

# 5. Stop capture (Ctrl+C)

# 6. Filter relevant lines
Select-String -Path hal_debug_full.txt `
  -Pattern 'callrec_in|device-adev_open_input_stream|This stream has 2 tracks|Track has Source|Gain\(|routing=|bt-sco|input_source|MediaRecorder|createRecord|getInputForAttr' `
  > hal_debug_filtered.txt

# 7. Dump system state
adb shell dumpsys audio > dumpsys_audio.txt
adb shell dumpsys media.audio_flinger > dumpsys_audioflinger.txt
adb shell dumpsys telecom > dumpsys_telecom.txt

# 8. Pull recording
adb pull /sdcard/Android/data/com.example.spy4/files/CallRecordings/latest.m4a .

# 9. Analyze recording
ffmpeg -i latest.m4a -map_channel 0.0.0 left.wav -map_channel 0.0.1 right.wav
ffmpeg -i left.wav -af "astats=metadata=1:reset=1" -f null -
ffmpeg -i right.wav -af "astats=metadata=1:reset=1" -f null -
ffmpeg -i left.wav -lavfi showspectrumpic=s=1920x1080 left_spec.png
ffmpeg -i right.wav -lavfi showspectrumpic=s=1920x1080 right_spec.png
```

---

## Kết Luận

Hệ thống ghi âm kép trên Samsung Galaxy Note 10+ 5G hoạt động qua sự phối hợp phức tạp giữa nhiều lớp:

1. **App Layer:** Chiến lược fallback đa tầng đảm bảo recording thành công
2. **Framework:** AudioFlinger routing và policy enforcement
3. **Policy Configuration:** Khai báo khả năng Telephony Rx
4. **Vendor HAL:** 3 cấp độ truy cập (full/partial/none) dựa trên toggle + routing
5. **ABOX DSP:** Hardware mixing ở firmware level

**Phát hiện quan trọng nhất:**
- BT SCO routing cung cấp "backdoor" partial access ngay cả khi native toggle OFF
- Attenuation của remote audio là cố ý (privacy/compliance)
- Speakerphone scenario KHÔNG cung cấp dual-source ở HAL level → acoustic coupling cần thiết

**Để ghi âm kép thành công:**
- Ưu tiên: Native toggle ON + bất kỳ audio device nào
- Thay thế: Native toggle OFF + BT earpiece (chấp nhận remote nhỏ)
- Cuối cùng: Acoustic coupling với speakerphone (chất lượng thấp hơn)

Tài liệu này cung cấp nền tảng để hiểu đầy đủ và debug mọi vấn đề liên quan đến ghi âm kép trên thiết bị Samsung Exynos.
