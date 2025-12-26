
package com.example.spy4.managers;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;


public class VoiceRecordingManager {
    private static final String TAG = "VoiceRecordingManager";
    private static VoiceRecordingManager instance;
    public static synchronized VoiceRecordingManager getInstance(Context context) {
        if (instance == null) {
            instance = new VoiceRecordingManager(context);
        }
        return instance;
    }
    private Context context;
    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private String currentRecordingPath;
    private long recordingStartTime;
    private AudioManager audioManager;
    private int originalAudioMode;
    private boolean speakerWasOn;
    private int originalVolume;
    private android.os.Handler audioModeHandler;
    private int lastWorkingSource = -1;  // Track which source worked last time
    
    // Cube ACR-style configuration constants
    // private static final int CONFIG_SOURCE_VALUE = 262;  // UNUSED: Bit-masked: 0x106 = source 6 + routing flag
    private static final int MIN_RECORDING_DURATION_MS = 0;  // Minimum duration (0 = disabled, set to 30000 for 30s like Cube ACR)
    
    // Statistics
    private int totalRecordingsAttempted = 0;
    private int totalRecordingsSucceeded = 0;
    private int totalRecordingsDiscarded = 0;
    
    private VoiceRecordingManager(Context context) {
        this.context = context.getApplicationContext();
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.audioModeHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    }
    
    // Extract actual source from bit-masked config (like Cube ACR's 262 & 255 = 6)
    /* UNUSED
    private int extractAudioSource(int configValue) {
        return configValue & 255;  // Extract lower 8 bits
    }
    */
    public boolean startRecording(String phoneNumber) {
        if (isRecording) {
            Log.w(TAG, "Recording already in progress");
            return false;
        }
        
        totalRecordingsAttempted++;
        Log.d(TAG, "🎤 Starting recording #" + totalRecordingsAttempted + " for: " + phoneNumber);
        Log.d(TAG, "📊 Stats: " + totalRecordingsSucceeded + " succeeded, " + totalRecordingsDiscarded + " discarded");

        try {
            originalAudioMode = audioManager.getMode();
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);  // TEMPORARILY CHANGED - Testing MODE_IN_COMMUNICATION instead of MODE_IN_COMMUNICATION
            Log.d(TAG, "Audio mode set to MODE_IN_COMMUNICATION (testing HAL reaction)");
            
            currentRecordingPath = createOutputFile(phoneNumber);
            if (currentRecordingPath == null) {
                restoreAudioMode();
                Log.e(TAG, "Failed to create output file");
                return false;
            }
            Log.d(TAG, "Output file created: " + currentRecordingPath);
            int[] sources = {
                4,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,  
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.MIC
            };
            
            boolean recordingStarted = false;
            int workingSource = -1;
            
            for (int source : sources) {
                String sourceName = getAudioSourceName(source);
                
                if (!testAudioSource(source)) {
                    Log.w(TAG, "⚠️ " + sourceName + " not available, trying next...");
                    continue;
                }
                
                Log.d(TAG, "✅ " + sourceName + " available, attempting to start...");

                speakerWasOn = audioManager.isSpeakerphoneOn();
                
                if ((source == MediaRecorder.AudioSource.VOICE_RECOGNITION || 
                     source == MediaRecorder.AudioSource.MIC) && !speakerWasOn) {
                    audioManager.setSpeakerphoneOn(true);
                    Log.d(TAG, "🔊 Speakerphone enabled (" + sourceName + " - Cube ACR method for remote audio)");
                    
                    originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL);
                    int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
                    audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVolume, 0);
                    Log.d(TAG, "📢 Volume boosted to maximum for acoustic coupling");
                } else if (source == MediaRecorder.AudioSource.VOICE_COMMUNICATION) {
                    Log.d(TAG, "💬 VOICE_COMMUNICATION - software processing enabled");
                } else {
                    Log.d(TAG, "✨ Using hardware audio source - direct call audio access");
                }

                if (tryStartRecording(source, sourceName)) {
                    workingSource = source;
                    recordingStarted = true;
                    break;
                } else {
                    Log.w(TAG, "⚠️ " + sourceName + " start failed, trying next source...");
                    if ((source == MediaRecorder.AudioSource.MIC || 
                         source == MediaRecorder.AudioSource.VOICE_RECOGNITION) && 
                        !speakerWasOn && audioManager.isSpeakerphoneOn()) {
                        audioManager.setSpeakerphoneOn(false);
                        audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, originalVolume, 0);
                        Log.d(TAG, "🔇 Speakerphone disabled after failed attempt");
                    }
                }
            }
            
            if (recordingStarted) {
                isRecording = true;
                recordingStartTime = System.currentTimeMillis();
                lastWorkingSource = workingSource;

                startAudioModeForcing();  // TEMPORARILY DISABLED - Testing without force mode in communication
                
                totalRecordingsSucceeded++;
                Log.d(TAG, "✅ Recording started with " + getAudioSourceName(workingSource) + ": " + currentRecordingPath);
                Log.d(TAG, "🎯 Using source: " + workingSource + " (Last working: " + lastWorkingSource + ")");
                return true;
            } else {
                restoreAudioMode();
                isRecording = false;
                currentRecordingPath = null;
                Log.e(TAG, "❌ All audio sources failed to start recording");
                Log.e(TAG, "💡 Tip: Try enabling all permissions or test on different device");
                return false;
            }
        } catch (Exception e) {
            restoreAudioMode();
            Log.e(TAG, "❌ Unexpected exception during recording start", e);
            releaseMediaRecorder();
            isRecording = false;
            currentRecordingPath = null;
            return false;
        }
    }
    
    private boolean testAudioSource(int source) {
        MediaRecorder testRecorder = null;
        try {
            testRecorder = new MediaRecorder();
            testRecorder.setAudioSource(source);
            testRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            testRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            File tempFile = File.createTempFile("test_audio", ".3gp", context.getCacheDir());
            testRecorder.setOutputFile(tempFile.getAbsolutePath());
            testRecorder.prepare();
            tempFile.delete();
            return true;
        } catch (Exception e) {
            Log.d(TAG, "Audio source " + source + " test failed: " + e.getMessage());
            return false;
        } finally {
            if (testRecorder != null) {
                try {
                    testRecorder.release();
                } catch (Exception ignored) {}
            }
        }
    }
    private String getAudioSourceName(int source) {
        switch (source) {
            case MediaRecorder.AudioSource.VOICE_RECOGNITION: 
                return "VOICE_RECOGNITION (Software/Mic + Processing)";
            case 4:  // VOICE_CALL
                return "VOICE_CALL (Hardware/Both Sides)";
            case MediaRecorder.AudioSource.VOICE_COMMUNICATION: 
                return "VOICE_COMMUNICATION (Software/VoIP)";
            case MediaRecorder.AudioSource.MIC: 
                return "MIC (Raw Microphone)";
            case MediaRecorder.AudioSource.DEFAULT: 
                return "DEFAULT";
            default: 
                return "UNKNOWN_SOURCE(" + source + ")";
        }
    }
    private void restoreAudioMode() {
        try {
            stopAudioModeForcing();  // TEMPORARILY DISABLED - Testing without force mode in call
            
            audioManager.setMode(originalAudioMode);
            Log.d(TAG, "Audio mode restored to: " + originalAudioMode);
            if (!speakerWasOn && audioManager.isSpeakerphoneOn()) {
                audioManager.setSpeakerphoneOn(false);
                Log.d(TAG, "🔇 Speakerphone disabled (restored original state)");
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, originalVolume, 0);
                Log.d(TAG, "🔉 Volume restored to: " + originalVolume);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error restoring audio mode", e);
        }
    }
    private String createOutputFile(String phoneNumber) {
        try {
            File recordingsDir = new File(context.getExternalFilesDir(null), "CallRecordings");
            if (!recordingsDir.exists()) {
                if (!recordingsDir.mkdirs()) {
                    Log.e(TAG, "Failed to create recordings directory");
                    return null;
                }
            }
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
            String timestamp = dateFormat.format(new Date());
            String filename;
            if (phoneNumber != null && !phoneNumber.isEmpty()) {
                String sanitizedNumber = phoneNumber.replaceAll("[^0-9+]", "");
                filename = "call_" + sanitizedNumber + "_" + timestamp + ".m4a";
            } else {
                filename = "call_" + timestamp + ".m4a";
            }
            File outputFile = new File(recordingsDir, filename);
            Log.d(TAG, "Output file created: " + outputFile.getAbsolutePath());
            return outputFile.getAbsolutePath();
        } catch (Exception e) {
            Log.e(TAG, "Error creating output file", e);
            return null;
        }
    }
    private boolean tryStartRecording(int audioSource, String sourceName) {
        try {
            if (mediaRecorder != null) {
                releaseMediaRecorder();
            }
            mediaRecorder = new MediaRecorder();
            Log.d(TAG, "🎙️ Configuring MediaRecorder with " + sourceName);
            mediaRecorder.setAudioSource(audioSource);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                if (audioSource == MediaRecorder.AudioSource.VOICE_RECOGNITION || 
                    audioSource == MediaRecorder.AudioSource.VOICE_COMMUNICATION) {
                    mediaRecorder.setAudioChannels(2);
                    Log.d(TAG, "Format: M4A/AAC stereo @ 44.1kHz, 128kbps (Cube ACR method)");
                } else {
                    mediaRecorder.setAudioChannels(1);
                    Log.d(TAG, "Format: M4A/AAC mono @ 44.1kHz, 128kbps");
                }
                mediaRecorder.setAudioSamplingRate(44100);
                mediaRecorder.setAudioEncodingBitRate(128000);
            } else {
                mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
                Log.d(TAG, "Format: 3GP/AMR-NB (legacy)");
            }
            mediaRecorder.setOutputFile(currentRecordingPath);
            mediaRecorder.setMaxFileSize(2_000_000_000L);
            mediaRecorder.setMaxDuration(6 * 60 * 60 * 1000);
            mediaRecorder.prepare();
            Log.d(TAG, "MediaRecorder prepared");
            mediaRecorder.start();
            Log.d(TAG, "✅ Recording started with " + sourceName);
            return true;
        } catch (IOException e) {
            Log.e(TAG, "IOException with " + sourceName + ": " + e.getMessage());
            releaseMediaRecorder();
            return false;
        } catch (IllegalStateException e) {
            Log.e(TAG, "IllegalStateException with " + sourceName + ": " + e.getMessage());
            releaseMediaRecorder();
            return false;
        } catch (RuntimeException e) {
            Log.e(TAG, "RuntimeException with " + sourceName + ": " + e.getMessage());
            releaseMediaRecorder();
            return false;
        }
    }
    public String stopRecording() {
        if (!isRecording) {
            Log.w(TAG, "No recording in progress");
            return null;
        }
        try {
            mediaRecorder.stop();
            long duration = System.currentTimeMillis() - recordingStartTime;
            Log.d(TAG, "Recording stopped. Duration: " + duration + "ms, File: " + currentRecordingPath);
            String recordingPath = currentRecordingPath;
            
            releaseMediaRecorder();
            restoreAudioMode();
            isRecording = false;
            currentRecordingPath = null;
            
            File file = new File(recordingPath);
            if (file.exists() && file.length() > 0) {
                // Cube ACR Method: Check minimum duration and delete if too short
                if (shouldDiscardRecording(duration)) {
                    totalRecordingsDiscarded++;
                    Log.w(TAG, "⚠️ Recording too short (" + duration + "ms < " + MIN_RECORDING_DURATION_MS + "ms), deleting...");
                    file.delete();
                    Log.d(TAG, "🗑️ Short recording deleted (Cube ACR behavior)");
                    Log.d(TAG, "📊 Total discarded: " + totalRecordingsDiscarded);
                    return null;
                }
                
                Log.d(TAG, "✅ Recording saved: " + file.length() + " bytes, " + (duration / 1000.0) + " seconds");
                Log.d(TAG, "📁 File: " + recordingPath);
                return recordingPath;
            } else {
                Log.e(TAG, "Recording file is empty or does not exist");
                return null;
            }
        } catch (IllegalStateException e) {
            Log.e(TAG, "Failed to stop recording", e);
            releaseMediaRecorder();
            restoreAudioMode();
            isRecording = false;
            currentRecordingPath = null;
            return null;
        } catch (RuntimeException e) {
            Log.e(TAG, "Runtime exception while stopping recording", e);
            releaseMediaRecorder();
            restoreAudioMode();
            isRecording = false;
            currentRecordingPath = null;
            return null;
        }
    }
    
    // Cube ACR Method: Discard recordings shorter than minimum duration
    private boolean shouldDiscardRecording(long durationMs) {
        return MIN_RECORDING_DURATION_MS > 0 && durationMs < MIN_RECORDING_DURATION_MS;
    }
    private void releaseMediaRecorder() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.reset();
                mediaRecorder.release();
            } catch (Exception e) {
                Log.e(TAG, "Error releasing MediaRecorder", e);
            }
            mediaRecorder = null;
        }
    }
    public boolean isRecording() {
        return isRecording;
    }
    public String getCurrentRecordingPath() {
        return currentRecordingPath;
    }
    public File[] getAllRecordings() {
        File recordingsDir = new File(context.getExternalFilesDir(null), "CallRecordings");
        if (recordingsDir.exists() && recordingsDir.isDirectory()) {
            return recordingsDir.listFiles((dir, name) -> name.endsWith(".m4a"));
        }
        return new File[0];
    }
    public boolean deleteRecording(String filePath) {
        try {
            File file = new File(filePath);
            if (file.exists()) {
                boolean deleted = file.delete();
                Log.d(TAG, "Recording deleted: " + deleted + " - " + filePath);
                return deleted;
            }
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting recording", e);
            return false;
        }
    }
    public void cleanup() {
        if (isRecording) {
            stopRecording();
        }
        stopAudioModeForcing();  // TEMPORARILY DISABLED - Testing without force mode in call
        releaseMediaRecorder();
    }
    
    // Get recording statistics (Cube ACR style)
    public String getStatistics() {
        return String.format("Recordings: %d attempted, %d succeeded, %d discarded (Last source: %d)",
                totalRecordingsAttempted, totalRecordingsSucceeded, totalRecordingsDiscarded, lastWorkingSource);
    }
    
    private final Runnable audioModeForceRunnable = new Runnable() {
        @Override
        public void run() {
            if (isRecording) {
                try {
                    audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);  // TEMPORARILY CHANGED - Testing MODE_IN_COMMUNICATION
                    audioModeHandler.postDelayed(this, 50);
                } catch (Exception e) {
                    Log.e(TAG, "Error forcing audio mode", e);
                }
            }
        }
    };
    
    private void startAudioModeForcing() {
        audioModeHandler.postDelayed(audioModeForceRunnable, 50);
        Log.d(TAG, "🔄 Audio mode forcing started (50ms interval)");

    }
    
    private void stopAudioModeForcing() {
        audioModeHandler.removeCallbacks(audioModeForceRunnable);
        Log.d(TAG, "🔄 Audio mode forcing started (50ms interval)");

    }
}
