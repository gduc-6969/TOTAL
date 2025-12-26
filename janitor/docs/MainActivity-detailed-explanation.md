# Giải thích chi tiết `MainActivity.java`

Đường dẫn: `android/app/src/main/java/com/example/janitor/MainActivity.java`

Mục tiêu: trình bày từng khối chức năng, method channels, permission handling, và hành vi runtime của `MainActivity`.

---

## Header & imports
```java
package com.example.janitor;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.util.Log;
import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodChannel;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.janitor.managers.EncryptionManager;
```
- Các import tiêu chuẩn cho Android permissions, file IO, Flutter method channels, v.v.

---

## Constants & fields
```java
private static final String TAG = "MainActivity";
private static final String CHANNEL = "com.example.janitor/files";
private static final String ENCRYPTION_CHANNEL = "com.example.janitor/encryption";
private static final int PERMISSION_REQUEST_CODE = 100;
private static final int PHONE_PERMISSION_REQUEST_CODE = 200;
private boolean phonePermissionsRequested = false;
private MethodChannel fileChannel;
```
- `CHANNEL` và `ENCRYPTION_CHANNEL` — tên MethodChannel cho Flutter ↔ Native.
- `PERMISSION_REQUEST_CODE` / `PHONE_PERMISSION_REQUEST_CODE` — mã trả về được dùng trong `onRequestPermissionsResult`.

---

## configureFlutterEngine(...) — Line-by-line
```java
public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
  // 1) Let the base class configure the engine
  super.configureFlutterEngine(flutterEngine);

  // 2) Bind a MethodChannel for file operations
  //    This channel listens for messages from Flutter and routes to the appropriate native methods
  fileChannel = new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), CHANNEL);
  fileChannel.setMethodCallHandler(
        (call, result) -> {
          // Handler implementation (see below for detailed line explanation)
          if (call.method.equals("getFiles")) {
            if (checkPermissions()) {
              String path = call.argument("path");
              result.success(getFiles(path));
            } else {
              requestPermissions();
              result.error("PERMISSION_DENIED", "Storage permission required", null);
            }
          } else if (call.method.equals("requestPermissions")) {
            requestPermissions();
            result.success(null);
          } else if (call.method.equals("checkPermissions")) {
            result.success(checkPermissions());
          } else {
            result.notImplemented();
          }
        }
      );

  // 3) Bind the encryption MethodChannel
  new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), ENCRYPTION_CHANNEL)
      .setMethodCallHandler(
        (call, result) -> {
          if (call.method.equals("encryptFile")) {
            try {
              String encryptedPath = performFileEncryption();
              result.success(encryptedPath);
            } catch (Exception e) {
              result.error("ENCRYPTION_ERROR", e.getMessage(), null);
            }
          } else if (call.method.equals("initializeEncryption")) {
            try {
              EncryptionManager.initialize();
              createTestFile();
              result.success(true);
            } catch (Exception e) {
              result.error("INIT_ERROR", e.getMessage(), null);
            }
          } else {
            result.notImplemented();
          }
        }
      );
}
```
- Thiết lập 2 MethodChannel:
  - `com.example.janitor/files` — cung cấp `getFiles`, `requestPermissions`, `checkPermissions`.
  - `com.example.janitor/encryption` — cung cấp `encryptFile`, `initializeEncryption`.
- `MethodChannel` cho phép Flutter gọi phương thức native và nhận kết quả async.

---

### File channel: `getFiles`, `requestPermissions`, `checkPermissions`
- `getFiles`:
  - Kiểm tra `checkPermissions()` trước khi liệt kê files.
  - Nếu có permission: gọi `getFiles(path)` và trả `result.success(getFiles(path))`.
  - Nếu không: gọi `requestPermissions()` và trả `result.error("PERMISSION_DENIED",...)`.
- `requestPermissions`:
  - Gọi phương thức kêu hàm `requestPermissions()` (native version) và trả `null`.
- `checkPermissions`:
  - Trả `Environment.isExternalStorageManager()` cho Android 11+, hoặc `READ_EXTERNAL_STORAGE` check cho < R.

---

### Encryption channel: `encryptFile`, `initializeEncryption`
- `encryptFile`:
  - `performFileEncryption()` kèm try-catch. Nếu thành công: result.success(encryptedPath). Nếu lỗi: result.error("ENCRYPTION_ERROR", e.getMessage()).
- `initializeEncryption`:
  - Gọi `EncryptionManager.initialize()`; tạo test file; trả `result.success(true)` hoặc lỗi `INIT_ERROR`.

---

## createTestFile()
```java
private void createTestFile() {
    try {
        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File testFile = new File(downloadDir, "janitor_secret.txt");
        
        if (!testFile.exists()) {
            String content = "...";
            java.io.FileOutputStream fos = new java.io.FileOutputStream(testFile);
            fos.write(content.getBytes("UTF-8"));
            fos.close();
            Log.d(TAG, "Test file created: " + testFile.getAbsolutePath());
        } else {
            Log.d(TAG, "Test file already exists: " + testFile.getAbsolutePath());
        }
    } catch (Exception e) {
        Log.e(TAG, "Error creating test file: " + e.getMessage());
    }
}
```
### createTestFile() — Annotated explanation (line-by-line)
- File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
  - Retrieves the system Downloads directory for public access. Note: may be deprecated on recent Android versions in favor of scoped storage or SAF.
- File testFile = new File(downloadDir, "janitor_secret.txt");
  - Creates a `File` object representing the target file within Downloads.
- if (!testFile.exists()) {
  - Checks if the file already exists; prevents overwriting existing file.
- String content = "...";
  - Content to write to file; currently a small multiline message used for testing encryption.
- java.io.FileOutputStream fos = new java.io.FileOutputStream(testFile);
  - Creates a `FileOutputStream` to write raw bytes to the file. Requires write access.
- fos.write(content.getBytes("UTF-8"));
  - Writes the UTF-8 bytes of the string into the file.
- fos.close();
  - Closes the stream; release system resources.
- Log.d(TAG, "Test file created: " + testFile.getAbsolutePath());
  - Logs path of created file.
- } else {
  - Otherwise, log that file exists and do nothing.
- } catch (Exception e) {
  - General catch-all for any I/O exception or permission exception. Logs error.

- Tạo file `janitor_secret.txt` nếu chưa tồn tại.
- Lưu ý: khởi tạo file trong `Downloads` có thể không thành công nếu permissions không được cấp.

---

## performFileEncryption()
```java
private String performFileEncryption() throws Exception {
    Log.d(TAG, "FILE ENCRYPTION STARTED");
    File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    File testFile = new File(downloadDir, "janitor_secret.txt");

    if (!testFile.exists()) {
        throw new Exception("File not found: janitor_secret.txt in Downloads folder");
    }

    EncryptionManager.initialize();
    String encryptedFilePath = EncryptionManager.encryptTxtFile(testFile.getAbsolutePath());
    boolean deleted = EncryptionManager.deleteOriginalFile(testFile.getAbsolutePath());
    return encryptedFilePath;
}
```
### performFileEncryption() — Annotated explanation (line-by-line)
- Log.d(TAG, "FILE ENCRYPTION STARTED");
  - Logging to demarcate start of operation.
- File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
  - Reference the Downloads directory (same as createTestFile).
- File testFile = new File(downloadDir, "janitor_secret.txt");
  - File object used for the plaintext to encrypt.
- if (!testFile.exists()) { throw new Exception("File not found: ..."); }
  - If the file is missing, throw an exception which will propagate to Flutter via MethodChannel with error code "ENCRYPTION_ERROR".
- EncryptionManager.initialize();
  - Ensure RSA key pair exists in KeyStore; will generate keys if missing. This is potentially heavy; it may write into KeyStore.
- String encryptedFilePath = EncryptionManager.encryptTxtFile(testFile.getAbsolutePath());
  - Main call that performs the hybrid encryption and returns the path to the encrypted file. `encryptTxtFile` reads the whole file into memory.
  - This method expects `.txt` extension; otherwise it throws IllegalArgumentException.
- boolean deleted = EncryptionManager.deleteOriginalFile(testFile.getAbsolutePath());
  - Optionally deletes original plaintext. On some devices delete may fail due to file locks or permissions; `deleteOriginalFile` returns false on failure and logs a message.
- return encryptedFilePath;
  - Return the encrypted file path back to Flutter which will show a success Toast/SnackBar and reload the file tree.

- Tóm tắt: xác nhận file, initialize encryption, gọi `encryptTxtFile`, xóa file gốc.
- Nếu file không tồn tại: ném `Exception` và trả lỗi cho Flutter.

---

## Life-cycle hooks: onResume() & permissions
- `onResume`:
  - Nếu `checkPermissions()` true: gọi `EncryptionManager.initialize()` và `createTestFile()`; gọi `fileChannel.invokeMethod("onPermissionsGranted")` để Flutter reload explorer.
  - Nếu `phonePermissionsRequested` false: gọi `requestPhonePermissions()`.
- `requestPhonePermissions()`:
  - Yêu cầu `READ_PHONE_STATE` và `READ_CALL_LOG` trên Android M+.
- `onRequestPermissionsResult`:
  - Nếu `PERMISSION_REQUEST_CODE` và result granted: gọi `EncryptionManager.initialize()` & `createTestFile()` và `fileChannel.invokeMethod("onPermissionsGranted")`.
  - Nếu phone permissions code: log granted/denied.

---

## Helpers: checkPermissions(), requestPermissions()
- `checkPermissions()`:
  - Android R (30) & later: `Environment.isExternalStorageManager()`.
  - Else: `ContextCompat.checkSelfPermission(this, READ_EXTERNAL_STORAGE)`.
- `requestPermissions()`:
  - Android R+: tạo intent `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`.
  - Else: `ActivityCompat.requestPermissions(READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE)`.

---

## getFiles(String path)
```java
private List<Map<String, String>> getFiles(String path) {
    List<Map<String, String>> files = new ArrayList<>();
    File dir = (path == null || path.isEmpty()) ? Environment.getExternalStorageDirectory() : new File(path);

    if (!dir.exists() || !dir.canRead()) {
        return files;
    }

    File[] fileList = dir.listFiles();
    if (fileList != null) {
        for (File file : fileList) {
            Map<String, String> fileInfo = new HashMap<>();
            fileInfo.put("name", file.getName());
            fileInfo.put("path", file.getAbsolutePath());
            fileInfo.put("type", file.isDirectory() ? "dir" : "file");
            files.add(fileInfo);
        }
    }
    return files;
}
```
- Returns a list of files/directories for given path with a minimal set of metadata used by the Flutter file explorer.
- Potentially slow on large directories; consider doing work in worker thread and streaming results.

---

## Security & correctness notes
- `performFileEncryption()` uses `Environment.getExternalStoragePublicDirectory` (deprecated on recent Android versions) and broad storage management permission; consider migrating to scoped storage API or SAF (Storage Access Framework) to be future-proof.
- Ensure to run `checkPermissions()` first; otherwise the app will request permission.
- `createTestFile()` writes to Downloads — an action requiring storage permission.
- Handle `IOException` and `SecurityException` more explicitly.
- Consider avoiding writing sensitive files to public Downloads and prefer app private storage to protect data.

---

## Kết luận
`MainActivity` là lớp trung tâm kết nối Flutter ⇄ native cho file listing, permission, encryption orchestration. Logic chính đơn giản và dễ hiểu, tuy nhiên để an toàn và tương thích với Android hiện đại cần nâng cấp: scoped storage support, safer error handling, và UX tránh silent key regen or data loss.

---

*Xem thêm: `docs/EncryptionManager-detailed-explanation.md`.*
