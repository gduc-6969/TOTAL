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

public class MainActivity extends FlutterActivity {
    private static final String TAG = "MainActivity";
    private static final String ENCRYPTION_CHANNEL = "com.example.janitor/encryption";
    private static final String FILES_CHANNEL = "com.example.janitor/files";
    private static final String FIREBASE_CHANNEL = "com.example.janitor/firebase";
    private static final int PERMISSION_REQUEST_CODE = 100;
    private File logFile;
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
    private boolean isReturningFromSettings = false;

    @Override
    public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
        super.configureFlutterEngine(flutterEngine);

        // Step 1: Setup logging system
        setupLogging();

        // Step 2: Setup Firebase and command listening
        setupFirebase();

        // Step 3: Setup method channels for communication with Flutter
        setupMethodChannels(flutterEngine);

        // Step 4: Check and request necessary permissions
        // Logic moved to onResume() which is the correct lifecycle for permission checks.
        // checkAndRequestPermissions();
    }
    
    private void initializeLogFile() {
        if (!checkPermissions()) {
            Log.d(TAG, "Skipping log file initialization: Permissions not yet granted.");
            return;
        }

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


    @Override
    protected void onResume() {
        super.onResume();
        // Check permissions safely
        if (!checkPermissions()) {
            if (isReturningFromSettings) {
                // User returned from settings but didn't grant permission.
                // Do NOT redirect them back immediately. Show a toast or log it.
                writeLog("User returned without granting permissions.");
                isReturningFromSettings = false; 
            } else {
                checkAndRequestPermissions();
            }
        } else {
            // Permission granted, proceed
            if (logFile == null) {
                AsyncTask.execute(this::initializeLogFile);
            }
            prepareTestFile();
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
                isReturningFromSettings = true; // Set flag before launching intent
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
                // Initialize logs now that we have permission
                AsyncTask.execute(this::initializeLogFile);
                prepareTestFile();
            } else {
                Log.e(TAG, "Storage permission denied");
            }
        }
    }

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

    // Helper method to setup logging system
    private void setupLogging() {
        // Initialize log file in background
        AsyncTask.execute(() -> {
            initializeLogFile();
            writeLog("App started");
        });
    }

    // Helper method to setup Firebase and command listening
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

    // Helper method to setup method channels for communication with Flutter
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


    // Helper method to check and request permissions
    private void checkAndRequestPermissions() {
        if (checkPermissions()) {
            prepareTestFile();
        } else {
            requestStoragePermissions();
        }
    }

    private void prepareTestFile() {
        AsyncTask.execute(() -> {
            if (!checkPermissions()) {
                writeLog("Skipping test PNG copy because storage permission is not granted");
                return;
            }

            try {
                File testFile = getDefaultTestFile();
                if (!testFile.exists()) {
                    copyAssetToFile("test.png", testFile);
                    writeLog("Copied test PNG to " + testFile.getAbsolutePath());
                } else {
                    writeLog("Test PNG already available at " + testFile.getAbsolutePath());
                }
            } catch (Exception e) {
                writeLog("Failed to prepare test PNG file: " + e.getMessage());
            }
        });
    }

    private File getDefaultTestFile() {
        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        return new File(downloadDir, "test.png");
    }

    private void copyAssetToFile(String assetName, File destFile) throws Exception {
        File parentDir = destFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
            writeLog("Created directory for test PNG: " + parentDir.getAbsolutePath());
        }

        writeLog("Copying asset '" + assetName + "' to " + destFile.getAbsolutePath());
        try (InputStream in = getAssets().open(assetName);
                FileOutputStream out = new FileOutputStream(destFile)) {
            byte[] buffer = new byte[8192];
            int read;
            long total = 0;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                total += read;
            }
            out.flush();
            writeLog("Copied " + total + " bytes from asset to " + destFile.getAbsolutePath());
        }
    }

}
