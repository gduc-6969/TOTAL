# MainActivity.java Analysis

## Overview
MainActivity.java is the main Android activity for a Flutter app called "Janitor". It extends FlutterActivity and serves as a bridge between the Flutter UI and native Android functionality, focusing on file management, Firebase integration for remote commands, logging, and storage permissions. The class handles method channels for communication with Flutter, manages file operations, listens for Firebase commands, and handles Android storage permissions.

## Imports
```java:android/app/src/main/java/com/example/janitor/MainActivity.java:1-36
package com.example.janitor;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import java.io.InputStream;
import java.io.FileOutputStream;
import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodCall;
import io.flutter.plugin.common.MethodChannel;
import java.io.File;
import java.io.FileWriter;
import java.io.BufferedWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;

import com.example.janitor.managers.EncryptionManager;
import com.example.janitor.managers.FirebaseManager;
```
- Lines 1-36: Standard Android and Flutter imports, plus custom managers for EncryptionManager and FirebaseManager.

## Class Declaration and Fields
```java:android/app/src/main/java/com/example/janitor/MainActivity.java:38-46
public class MainActivity extends FlutterActivity {
    private static final String TAG = "MainActivity";
    private static final String ENCRYPTION_CHANNEL = "com.example.janitor/encryption";
    private static final String FILES_CHANNEL = "com.example.janitor/files";
    private static final String FIREBASE_CHANNEL = "com.example.janitor/firebase";
    private static final int PERMISSION_REQUEST_CODE = 100;
    private File logFile;
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
    private boolean isReturningFromSettings = false;
```
- Line 38: Class extends FlutterActivity for Flutter integration.
- Lines 39-46: Constants for logging tag, method channels, permission code, log file reference, date formatting, and settings return flag.

## configureFlutterEngine Method
```java
    @Override
    public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
        super.configureFlutterEngine(flutterEngine);

        // Step 1: Setup logging system
        setupLogging();

        // Step 2: Setup Firebase and command listening
        setupFirebase();

        // Step 3: Setup method channels for communication with Flutter
        setupMethodChannels(flutterEngine);

        // Step 4: Prepare test file in background
        prepareTestFile();

        // Step 5: Check and request necessary permissions
        checkAndRequestPermissions();
    }
```
- Lines 47-65: Override method to configure Flutter engine. Initializes logging, Firebase, method channels, test file preparation, and permissions in sequence.
- Calls helper methods: setupLogging(), setupFirebase(), setupMethodChannels(), prepareTestFile(), checkAndRequestPermissions().

## Logging System Methods
```java
    private void initializeLogFile() {
        try {
            File logDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "janitor_logs");
            if (!logDir.exists()) {
                logDir.mkdirs();
            }
            logFile = new File(logDir, "janitor_log.txt");
            if (!logFile.exists()) {
                logFile.createNewFile();
            }
            Log.d(TAG, "Log file initialized: " + logFile.getAbsolutePath());
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize log file: " + e.getMessage());
        }
    }

    private void writeLog(String message) {
        String timestamp = dateFormat.format(new Date());
        String logEntry = timestamp + " - " + message + "\\n";

        // Write to Android Log
        Log.d(TAG, message);

        // Write to file
        if (logFile != null && logFile.exists()) {
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, true))) {
                writer.write(logEntry);
                writer.flush();
            } catch (IOException e) {
                Log.e(TAG, "Failed to write to log file: " + e.getMessage());
            }
        }
    }
```
- Lines 67-81: initializeLogFile() creates a log directory and file in Downloads folder if not exists.
- Lines 83-99: writeLog() formats message with timestamp and writes to both Android log and file.

## File Operation Methods

## File Operation Methods
```java
    private File getDefaultTestFile() {
        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        return new File(downloadDir, "test.png");
    }

    private String createTestPngFile() throws Exception {
        try {
            File testFile = getDefaultTestFile();
            writeLog("Checking test PNG at: " + testFile.getAbsolutePath());

            if (!testFile.exists()) {
                // Copy test.png from assets to Download folder
                copyAssetToFile("test.png", testFile);
                writeLog("Test PNG copied from assets to " + testFile.getAbsolutePath());
            } else {
                writeLog("Test PNG already exists at " + testFile.getAbsolutePath());
            }

            return testFile.getAbsolutePath();
        } catch (Exception e) {
            writeLog("Failed to create test PNG file: " + e.getMessage());
            throw new Exception("Failed to create test PNG file: " + e.getMessage());
        }
    }

    private void copyAssetToFile(String assetName, File destFile) throws Exception {
        // Ensure parent directory exists
        File parentDir = destFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
            writeLog("Created directory: " + parentDir.getAbsolutePath());
        }

        // Copy from assets
        writeLog("Copying asset '" + assetName + "' to " + destFile.getAbsolutePath());
        InputStream in = getAssets().open(assetName);
        FileOutputStream out = new FileOutputStream(destFile);

        byte[] buffer = new byte[8192];
        int read;
        long totalBytes = 0;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
            totalBytes += read;
        }

        in.close();
        out.close();
        writeLog("Successfully copied " + totalBytes + " bytes from asset");
    }
```
- Lines 317-320: Returns default test PNG file path.
- Lines 322-340: Creates test PNG by copying from assets if needed.
- Lines 342-366: Copies asset file to specified destination with progress logging.

```java
    private String performPngEncryption() throws Exception {
        createTestPngFile();
        File sourceFile = getDefaultTestFile();
        return EncryptionManager.encryptPngFile(sourceFile.getAbsolutePath());
    }

    private String performPngDecryption(String pngPath) throws Exception {
        if (pngPath == null || pngPath.isEmpty()) {
            File testFile = getDefaultTestFile();
            pngPath = testFile.getAbsolutePath();
        }
        return EncryptionManager.decryptPngFile(pngPath);
    }
```
- Lines 369-373: Encrypts default test PNG.
- Lines 375-381: Decrypts specified or default PNG.

```java
    private void handleDownloadTestFile(MethodCall call, MethodChannel.Result result) {
        try {
            String filePath = createTestPngFile();
            result.success(filePath);
        } catch (Exception e) {
            result.error("DOWNLOAD_ERROR", e.getMessage(), null);
        }
    }
```
- Lines 218-225: Downloads/copies test PNG file.

```java
    private void handleGetFiles(MethodCall call, MethodChannel.Result result) {
        writeLog("Getting files");
        try {
            String path = call.argument("path");
            Boolean logAll = call.argument("logAll");
            File directory;

            if (path == null || path.isEmpty()) {
                // Use external storage root to show all files/folders on device
                directory = Environment.getExternalStorageDirectory();
            } else {
                directory = new File(path);
            }

            if (!directory.exists() || !directory.isDirectory()) {
                writeLog("Directory not found: " + (path != null ? path : "Downloads"));
                result.success(new ArrayList<>());
                return;
            }

            File[] files = directory.listFiles();
            if (files == null) {
                writeLog("Failed to list files in: " + directory.getAbsolutePath());
                result.success(new ArrayList<>());
                return;
            }

            List<Map<String, String>> fileList = new ArrayList<>();
            for (File file : files) {
                if (!file.getName().startsWith(".")) {
                    Map<String, String> fileInfo = new HashMap<>();
                    fileInfo.put("name", file.getName());
                    fileInfo.put("path", file.getAbsolutePath());
                    fileInfo.put("type", file.isDirectory() ? "dir" : "file");
                    fileList.add(fileInfo);

                    // Log each file/folder if logAll is true
                    if (logAll != null && logAll) {
                        String type = file.isDirectory() ? "[DIR]" : "[FILE]";
                        writeLog(type + " " + file.getAbsolutePath());
                    }
                }
            }

            writeLog("Found " + fileList.size() + " files/folders in " + directory.getAbsolutePath());
            result.success(fileList);
        } catch (Exception e) {
            writeLog("Error getting files: " + e.getMessage());
            result.error("GET_FILES_ERROR", e.getMessage(), null);
        }
    }
```
- Lines 435-485: Lists files in specified directory, returns metadata array to Flutter.

## Permission Handling Methods
```java
    @Override
    protected void onResume() {
        super.onResume();
        if (!checkPermissions()) {
            requestStoragePermissions();
        }
    }

    private boolean checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else {
            int readPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE);
            return readPermission == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermissions() {
        writeLog("Requesting storage permissions");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                Uri uri = Uri.fromParts("package", getPackageName(), null);
                intent.setData(uri);
                startActivity(intent);
            } catch (Exception e) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                startActivity(intent);
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                PERMISSION_REQUEST_CODE
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                writeLog("Storage permission granted");
            } else {
                Log.e(TAG, "Storage permission denied");
            }
        }
    }
```
- Lines 383-389: Checks and requests permissions on resume.
- Lines 391-398: Checks if storage permissions are granted based on Android version.
- Lines 400-420: Requests appropriate storage permissions.
- Lines 422-433: Handles permission request results.

## Firebase Integration Methods
```java
    private void setupFirebase() {
        FirebaseManager.getInstance().initializeAsync(new FirebaseManager.InitCallback() {
            @Override
            public void onSuccess() {
                writeLog("Firebase initialized successfully on app start");
                writeLog("Firebase UID: " + FirebaseManager.getInstance().getCurrentUid());

                // Set command listener on main thread
                runOnUiThread(() -> {
                    FirebaseManager.getInstance().setCommandListener(new FirebaseManager.CommandListener() {
                        @Override
                        public void onCommandReceived(String commandId, Map<String, Object> command) {
                            writeLog("Command received: " + commandId + " - " + command.toString());
                            // Send command to Flutter via method channel
                            Map<String, Object> args = new HashMap<>();
                            args.put("commandId", commandId);
                            args.put("command", command);
                            new MethodChannel(getFlutterEngine().getDartExecutor().getBinaryMessenger(), FIREBASE_CHANNEL)
                                .invokeMethod("onCommandReceived", args);
                        }
                    });
                });
            }

            @Override
            public void onFailure(String error) {
                writeLog("Firebase initialization failed: " + error);
            }
        });
    }
```
- Lines 497-526: Initializes Firebase asynchronously, sets up command listener that forwards commands to Flutter via method channel.

## Method Channel Setup
```java:android/app/src/main/java/com/example/janitor/MainActivity.java:269-283
    private void setupMethodChannels(FlutterEngine flutterEngine) {
        // Files channel for file operations
        new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), FILES_CHANNEL)
                .setMethodCallHandler(
                    (call, result) -> {
                        if (call.method.equals("getFiles")) {
                            handleGetFiles(call, result);
                        } else {
                            result.notImplemented();
                        }
                    }
                );

    }
```
- Lines 269-283: Sets up the files method channel for file operations, currently only handling "getFiles" method.

## Initialization Helper Methods
```java
    private void setupLogging() {
        // Initialize log file in background
        AsyncTask.execute(() -> {
            initializeLogFile();
            writeLog("App started");
        });
    }

    private void prepareTestFile() {
        AsyncTask.execute(() -> {
            try {
                createTestPngFile();
                writeLog("Test PNG file ready");
            } catch (Exception e) {
                writeLog("Failed to create test PNG: " + e.getMessage());
            }
        });
    }

    private void checkAndRequestPermissions() {
        if (!checkPermissions()) {
            requestStoragePermissions();
        }
    }
```
- Lines 488-494: Initializes logging asynchronously.
- Lines 589-598: Prepares test file asynchronously.
- Lines 601-605: Checks and requests permissions if needed.

## Methods Used and Their Definitions

### Methods Defined in MainActivity.java:
- `configureFlutterEngine()` - Overrides FlutterActivity method for setup.
- `initializeLogFile()` - Internal logging setup.
- `writeLog()` - Internal logging utility.
- `handleGenerateKeyPair()` - Handler for key pair generation.
- `handleDeletePrivateKey()` - Handler for private key deletion.
- `handleLoadPrivateKey()` - Handler for loading private key from Firebase.
- `handleHasPrivateKeyLoaded()` - Handler for checking key loading status.
- `handleEncryptPngFile()` - Handler for encrypting test PNG.
- `handleDecryptPngFile()` - Handler for decrypting PNG.
- `handleDownloadTestFile()` - Handler for downloading test file.
- `handleEncryptMessage()` - Handler for message encryption.
- `handleDecryptMessage()` - Handler for message decryption.
- `handleEncryptPngFilePath()` - Handler for PNG encryption by path.
- `handleDecryptPngFilePath()` - Handler for PNG decryption by path.
- `getDefaultTestFile()` - Returns default test file path.
- `createTestPngFile()` - Creates/copies test PNG if needed.
- `copyAssetToFile()` - Copies file from assets to external storage.
- `performPngEncryption()` - Performs encryption on default test file.
- `performPngDecryption()` - Performs decryption on specified/default file.
- `onResume()` - Lifecycle method for permission checking.
- `checkPermissions()` - Checks storage permission status.
- `requestStoragePermissions()` - Requests storage permissions.
- `onRequestPermissionsResult()` - Handles permission request results.
- `handleGetFiles()` - Handler for listing directory contents.
- `setupLogging()` - Initializes logging system.
- `setupFirebase()` - Initializes Firebase and command listening.
- `setupMethodChannels()` - Sets up Flutter method channels.
- `prepareTestFile()` - Prepares test file asynchronously.
- `checkAndRequestPermissions()` - Checks and requests permissions.

### Methods Called from Other Classes:
- **EncryptionManager** (defined in `android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java`):
  - `generateKeyPair()` - Generates RSA key pair.
  - `deletePrivateKeyFromClient()` - Deletes private key from memory.
  - `loadPrivateKeyFromFirebase()` - Loads private key from Firebase data.
  - `isPrivateKeyLoaded()` - Checks if private key is loaded.
  - `encryptMessage()` - Encrypts text using hybrid RSA+AES.
  - `decryptMessage()` - Decrypts message.
  - `encryptPngFile()` - Encrypts PNG file.
  - `decryptPngFile()` - Decrypts PNG file.
  - `KeyPairResult` (class) - Holds generated key pair data.
  - `EncryptedData` (class) - Holds encrypted message and key data.

- **FirebaseManager** (defined in `android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java`):
  - `getInstance()` - Returns singleton instance.
  - `initializeAsync()` - Initializes Firebase asynchronously with callback.
  - `getCurrentUid()` - Returns current Firebase user UID.
  - `setCommandListener()` - Sets listener for incoming commands.
  - `InitCallback` (interface) - Callback for Firebase initialization.
  - `CommandListener` (interface) - Callback for command reception.

## Firebase Integration Aspects
Firebase integration is handled through FirebaseManager, which provides a singleton instance for Firebase operations. The app initializes Firebase asynchronously on startup using `initializeAsync()` with a callback that logs success/failure and the user's UID. A command listener is set up to receive remote commands from Firebase, which are then forwarded to the Flutter side via the FIREBASE_CHANNEL method channel. This enables remote control of the app's file operations.