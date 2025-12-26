# Giải thích chi tiết `EncryptionManager.java`

Đường dẫn file: `android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java`

Mục tiêu: giải thích chi tiết, từng dòng (hoặc từng khối) của `EncryptionManager` để bạn hiểu hoàn toàn cách hoạt động, luồng dữ liệu, nơi phụ thuộc (AESUtil/RSAUtil), và gợi ý cải tiến.

---

## Tổng quan ngắn
`EncryptionManager` hiện chỉ đảm nhiệm hai mảng chức năng: quản lý RSA key pair (sinh, xóa, load private key) và mã hóa/giải mã **header PNG** bằng cách thay thế 8 byte đầu và lưu AES key đã RSA-wrapped cạnh file. Các phương thức mã hóa chuỗi/text đã bị loại bỏ, nên chức năng chính hiện là `encryptPngFile()` và `decryptPngFile()` cùng các helper đọc/ghi file rất nhẹ.

---

## Giải thích chi tiết từng dòng và khối
> Lưu ý: mỗi phần dưới đây sẽ trích đoạn một số dòng code rồi giải thích chi tiết (từng câu, từng biểu thức quan trọng). Tôi đã giữ nguyên thứ tự dòng so với file gốc.

### 1) Header & imports
```java
package com.example.janitor.managers;

import android.util.Log;

import com.example.janitor.utils.AESUtil;
import com.example.janitor.utils.RSAUtil;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
```
- `package com.example.janitor.managers;` — khai báo namespace Java; lớp sẽ thuộc package `com.example.janitor.managers`.
- `import android.util.Log;` — dùng `Log.d`, `Log.e` để in log cho debug.
- `import com.example.janitor.utils.AESUtil;` — refer tới lớp `AESUtil` (nằm trong `utils`) để dùng hàm AES (generate key, encrypt, decrypt, getKeyBytes).
- `import com.example.janitor.utils.RSAUtil;` — refer tới lớp `RSAUtil` (nằm trong `utils`) để sinh key RSA, mã hóa/decode AES key dùng RSA-keystore.
- `javax.crypto.SecretKey` — interface cho AES key.
- `SecretKeySpec` — lớp để tạo `SecretKey` từ `byte[]` (phục vụ khi tạo SecretKey từ bytes AES key sau khi RSA giải xong).
- `java.io.File*` và `IOException` — để thao tác với filesystem (đọc/ghi file) và xử lý exception IO.

### 2) Class declaration & constants
```java
public class EncryptionManager {
    private static final String TAG = "EncryptionManager";
    private static final String ENCRYPTED_EXTENSION = ".encrypted";
    private static final String KEY_EXTENSION = ".key";
```
- `public class EncryptionManager` — khai báo class công khai.
- `TAG` — hằng để dùng cho Log (gồm tên class) để dễ lọc log.
- `ENCRYPTED_EXTENSION` — định nghĩa hậu tố `.encrypted` dùng khi lưu nội dung ciphertext.
- `KEY_EXTENSION` — định nghĩa hậu tố `.key` để lưu AES key đã RSA-encrypted.

### 3) Inner class `EncryptedData`
```java
    public static class EncryptedData {
        private String encryptedMessage;
        private String encryptedAESKey;

        public EncryptedData(String encryptedMessage, String encryptedAESKey) {
            this.encryptedMessage = encryptedMessage;
            this.encryptedAESKey = encryptedAESKey;
        }

        public String getEncryptedMessage() { return encryptedMessage; }
        public String getEncryptedAESKey() { return encryptedAESKey; }
    }
```
- `public static class EncryptedData` — container (POJO) lưu 2 chuỗi: nội dung ciphertext (`encryptedMessage`) và AES key đã RSA-encrypt (`encryptedAESKey`).
- `private String encryptedMessage;` — chuỗi ciphertext (định dạng text/ Base64, phụ thuộc AESUtil.encrypt)
- `private String encryptedAESKey;` — chuỗi AES key sau khi RSA encryption (định dạng text/Base64, phụ thuộc RSAUtil.encrypt).
- Constructor và getter cung cấp cách để tạo và đọc hai giá trị.

### 4) `encryptMessage(String message)` — Line-by-line
```java
    public static EncryptedData encryptMessage(String message) throws Exception {
        try {
            // 1) Log entry
            Log.d(TAG, "Starting hybrid encryption process...");
            Log.d(TAG, "Original message length: " + message.length() + " characters");

            // 2) Step 1: Generate AES key for the encryption operation
            Log.d(TAG, "Step 1: Generating AES key");
            //    AESUtil.generateAESKey() returns a SecretKey — in-app generated 256-bit key
            SecretKey aesKey = AESUtil.generateAESKey();

            // 3) Step 2: Encrypt message using AES
            Log.d(TAG, "Step 2: Encrypting message with AES");
            //    AESUtil.encrypt(data, secretKey) returns Base64(IV + ciphertext)
            String encryptedMessage = AESUtil.encrypt(message, aesKey);
            Log.d(TAG, "Message encrypted successfully");

            // 4) Step 3: Encrypt AES key bytes using RSA public key
            Log.d(TAG, "Step 3: Encrypting AES key with RSA");
            //    Convert SecretKey -> raw bytes using getKeyBytes (SecretKey.getEncoded())
            byte[] aesKeyBytes = AESUtil.getKeyBytes(aesKey);
            //    RSAUtil.encrypt(byte[]) returns Base64-encoded RSA ciphertext of AES key
            String encryptedAESKey = RSAUtil.encrypt(aesKeyBytes);
            Log.d(TAG, "AES key encrypted successfully");

            // 5) Return the wrapper object containing both encrypted message and encrypted AES key
            Log.d(TAG, "Hybrid encryption completed successfully");
            return new EncryptedData(encryptedMessage, encryptedAESKey);
        } catch (Exception e) {
            // Exception logged with message for debugging, and rethrown
            Log.e(TAG, "Error during hybrid encryption: " + e.getMessage());
            throw e;
        }
    }
```
Từng dòng/thành phần:
- `public static EncryptedData encryptMessage(String message) throws Exception` — phương thức static trả `EncryptedData`. Nó ném `Exception` để người gọi (MainActivity) bắt lỗi.
- `Log.d(TAG, "Starting hybrid encryption process...");` — log progress.
- `Log.d(TAG, "Original message length: " + message.length() + " characters");` — log kích thước plaintext.
- `SecretKey aesKey = AESUtil.generateAESKey();` — gọi helper `AESUtil` để sinh AES key ngẫu nhiên (256-bit). Đây là key dùng để mã hóa message.
- `String encryptedMessage = AESUtil.encrypt(message, aesKey);` — AESUtil.encrypt sẽ sử dụng AES/CBC/PKCS5Padding, tạo IV ngẫu nhiên, encrypt nội dung, rồi trả Base64 string (IV prepend + ciphertext theo AESUtil impl).
- `byte[] aesKeyBytes = AESUtil.getKeyBytes(aesKey);` — lấy byte[] biểu diễn AES key (SecretKey.getEncoded()).
- `String encryptedAESKey = RSAUtil.encrypt(aesKeyBytes);` — RSAUtil.encrypt dùng public key từ KeyStore để RSA encrypt AES key bytes, trả Base64 string.
- `return new EncryptedData(encryptedMessage, encryptedAESKey);` — tạo object EncryptedData.
- `catch (Exception e) { Log.e(...); throw e; }` — log lỗi rồi rethrow. MainActivity bắt exception trả về Flutter.

> Chú ý: AESUtil.encrypt trả Base64 string chứa IV + ciphertext; RSAUtil.encrypt trả Base64 string của AES key đã RSA-encrypt.

### 5) `decryptMessage(EncryptedData encryptedData)` — Line-by-line
```java
    public static String decryptMessage(EncryptedData encryptedData) throws Exception {
        try {
            // 1) Log entry
            Log.d(TAG, "Starting hybrid decryption process...");

            // 2) Decrypt AES key bytes using RSA private key
            Log.d(TAG, "Step 1: Decrypting AES key with RSA");
            //    RSAUtil.decrypt() expects a Base64 string; returns raw AES key bytes
            byte[] aesKeyBytes = RSAUtil.decrypt(encryptedData.getEncryptedAESKey());
            //    SecretKeySpec converts raw bytes to SecretKey for AES operations
            SecretKey aesKey = new SecretKeySpec(aesKeyBytes, 0, aesKeyBytes.length, "AES");
            Log.d(TAG, "AES key decrypted successfully");

            // 3) Now decrypt ciphertext using AESUtil.decrypt
            Log.d(TAG, "Step 2: Decrypting message with AES");
            //    AESUtil.decrypt expects Base64(IV + ciphertext) and SecretKey; returns plaintext
            String decryptedMessage = AESUtil.decrypt(encryptedData.getEncryptedMessage(), aesKey);
            Log.d(TAG, "Message decrypted successfully");
            Log.d(TAG, "Decrypted message length: " + decryptedMessage.length() + " characters");

            // 4) Return decrypted plaintext
            Log.d(TAG, "Hybrid decryption completed successfully");
            return decryptedMessage;
        } catch (Exception e) {
            // 5) Log and rethrow
            Log.e(TAG, "Error during hybrid decryption: " + e.getMessage());
            throw e;
        }
    }
```
- `byte[] aesKeyBytes = RSAUtil.decrypt(encryptedData.getEncryptedAESKey());` — RSAUtil.decrypt lấy privateKey từ Android Keystore và RSA-decrypt Base64 encryptedAESKey -> trả byte[].
- `SecretKey aesKey = new SecretKeySpec(aesKeyBytes, 0, aesKeyBytes.length, "AES");` — tạo `SecretKey` instance từ bytes để truyền sang AESUtil.decrypt.
- `String decryptedMessage = AESUtil.decrypt(encryptedData.getEncryptedMessage(), aesKey);` — AESUtil.decrypt sẽ Base64-decode input, tách IV từ 16 đầu, khởi tạo Cipher AES CBC với IV+secret key và decrypt để trả plaintext.
- Các log ghi lại trạng thái.

### 6) `encryptTxtFile(String txtFilePath)` — Line-by-line
```java
    public static String encryptTxtFile(String txtFilePath) throws Exception {
        // 1) Build File object for path
        File txtFile = new File(txtFilePath);

        // 2) Validate file presence
        if (!txtFile.exists()) {
            throw new IOException("File not found: " + txtFilePath);
        }

        // 3) Validate extension (only .txt supported)
        if (!txtFilePath.toLowerCase().endsWith(".txt")) {
            throw new IllegalArgumentException("File must be a .txt file");
        }

        try {
            Log.d(TAG, "Encrypting .txt file: " + txtFilePath);

            // 4) Read file content into String. This uses readTextFile which reads the whole file into memory.
            String fileContent = readTextFile(txtFile);
            Log.d(TAG, "File content read successfully. Length: " + fileContent.length() + " characters");

            // 5) Encrypt using encryptMessage -> returns EncryptedData(encryptedMessageBase64, encryptedAESKeyBase64)
            EncryptedData encryptedData = encryptMessage(fileContent);

            // 6) Determine encrypted file path and write ciphertext
            String encryptedFilePath = txtFilePath + ENCRYPTED_EXTENSION;
            writeToFile(encryptedFilePath, encryptedData.getEncryptedMessage());
            Log.d(TAG, "Encrypted content saved to: " + encryptedFilePath);

            // 7) Write RSA-wrapped AES key as Base64 into .key file
            String keyFilePath = txtFilePath + KEY_EXTENSION;
            writeToFile(keyFilePath, encryptedData.getEncryptedAESKey());
            Log.d(TAG, "Encrypted AES key saved to: " + keyFilePath);

            Log.d(TAG, "File encryption completed successfully");
            return encryptedFilePath;

        } catch (Exception e) {
            Log.e(TAG, "Error encrypting .txt file: " + e.getMessage());
            throw e;
        }
    }
```
- `File txtFile = new File(txtFilePath);` — tạo đối tượng File.
- Check `if (!txtFile.exists())` — báo lỗi nếu file không tồn tại.
- Check extension `.txt` — method này chỉ cho phép `.txt` (điều này giới hạn tính đa dụng nhưng đơn giản cho demo).
- `String fileContent = readTextFile(txtFile);` — đọc toàn bộ nội dung file vào String.
- `EncryptedData encryptedData = encryptMessage(fileContent);` — gọi method ở trên để thực hiện hybrid encryption của nội dung.
- `writeToFile(encryptedFilePath, encryptedData.getEncryptedMessage());` — lưu ciphertext (Base64) vào `path.encrypted`.
- `writeToFile(keyFilePath, encryptedData.getEncryptedAESKey());` — lưu AES key (đã RSA-encrypted) vào `path.key`.
- Trả `encryptedFilePath` để biết file kết quả (MainActivity dùng để log và return sang Flutter).

> Lưu ý: file lưu ciphertext & key là dạng 'string' (Base64). AESUtil.encrypt và RSAUtil.encrypt đều trả Base64, nên việc ghi như text là hợp lý.

### 7) `decryptTxtFile(String encryptedFilePath)` — Line-by-line
```java
    public static String decryptTxtFile(String encryptedFilePath) throws Exception {
        // 1) Build File object for encrypted file
        File encryptedFile = new File(encryptedFilePath);

        // 2) Validate existence
        if (!encryptedFile.exists()) {
            throw new IOException("Encrypted file not found: " + encryptedFilePath);
        }

        // 3) Validate extension
        if (!encryptedFilePath.toLowerCase().endsWith(ENCRYPTED_EXTENSION)) {
            throw new IllegalArgumentException("File must be a .encrypted file");
        }

        try {
            Log.d(TAG, "Decrypting file: " + encryptedFilePath);

            // 4) Derive base path and corresponding .key file path
            String baseFilePath = encryptedFilePath.substring(0, encryptedFilePath.length() - ENCRYPTED_EXTENSION.length());
            String keyFilePath = baseFilePath + KEY_EXTENSION;

            File keyFile = new File(keyFilePath);
            if (!keyFile.exists()) {
                throw new IOException("Key file not found: " + keyFilePath);
            }

            // 5) Read ciphertext and wrapped key strings
            String encryptedMessage = readTextFile(encryptedFile);
            String encryptedAESKey = readTextFile(keyFile);

            // 6) Create EncryptedData container
            EncryptedData encryptedData = new EncryptedData(encryptedMessage, encryptedAESKey);

            // 7) Decrypt message (will un-wrap AES key using RSA then decrypt AES ciphertext)
            String decryptedContent = decryptMessage(encryptedData);

            // 8) Write restored plaintext to a new file with `.decrypted.txt` suffix
            String decryptedFilePath = baseFilePath + ".decrypted.txt";
            writeToFile(decryptedFilePath, decryptedContent);
            Log.d(TAG, "Decrypted content saved to: " + decryptedFilePath);

            Log.d(TAG, "File decryption completed successfully");
            return decryptedFilePath;

        } catch (Exception e) {
            Log.e(TAG, "Error decrypting file: " + e.getMessage());
            throw e;
        }
    }
```
- `String baseFilePath = encryptedFilePath.substring(0, encryptedFilePath.length() - ENCRYPTED_EXTENSION.length());` — lấy đường dẫn gốc ban đầu trước hậu tố `.encrypted`.
- Key file path = base + `.key`.
- Đọc cả ciphertext và key từ file (giả sử chúng là Base64 string); tạo `EncryptedData` và gọi `decryptMessage`.
- Ghi kết quả plaintext vào `base.decrypted.txt`.

### 8) `readTextFile(File file)`
```java
    private static String readTextFile(File file) throws IOException {
        FileInputStream fis = null;
        try {
            // Open stream and read all bytes into memory. Note: this can OOM on large files.
            fis = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            // The return value should be checked in production to ensure all bytes have been read
            fis.read(data);
            return new String(data, "UTF-8");
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing file input stream: " + e.getMessage());
                }
            }
        }
    }
```
- `FileInputStream fis = new FileInputStream(file);` — mở input stream.
- `byte[] data = new byte[(int) file.length()];` — tạo buffer kích thước file. Cảnh báo: nếu file lớn, điều này có thể gây OOM.
- `fis.read(data);` — đọc tất cả byte vào buffer. Không kiểm tra return (số byte thực tế đọc) — ở các IO production code nên xử lý return và vòng lặp.
- `return new String(data, "UTF-8");` — chuyển bytes sang chuỗi UTF-8.
- `finally` block đóng stream an toàn. Nếu `fis.close()` ném lỗi, log và tiếp tục.

### 9) `writeToFile(String filePath, String content)`
```java
    private static void writeToFile(String filePath, String content) throws IOException {
        FileOutputStream fos = null;
        try {
            // Write content to file. This is a simple text writer; for binary data use byte[] write.
            fos = new FileOutputStream(filePath);
            fos.write(content.getBytes("UTF-8"));
            fos.flush();
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing file output stream: " + e.getMessage());
                }
            }
        }
    }
```
- Ghi `content` như `UTF-8` bytes vào `filePath`.
- `fos.flush()` để chắc chắn nội dung được viết.
- `finally` đóng file an toàn.

> Lưu ý: phương thức này ghi text => phù hợp khi `content` là Base64 string. Nếu muốn ghi binary (ví dụ ciphertext bytes), bạn cần thay đổi logic đọc/ghi để xử lý byte[] mà không encode Base64.

### 10) `deleteOriginalFile(String txtFilePath)`
```java
    public static boolean deleteOriginalFile(String txtFilePath) {
        try {
            File file = new File(txtFilePath);
            if (file.exists()) {
                boolean deleted = file.delete();
                if (deleted) {
                    Log.d(TAG, "Original file deleted: " + txtFilePath);
                } else {
                    Log.w(TAG, "Failed to delete original file: " + txtFilePath);
                }
                return deleted;
            }
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting original file: " + e.getMessage());
            return false;
        }
    }
```
- Xóa file ban đầu bằng `file.delete()`. Ghi log nếu thành công/không.
- Không ném exception, mà trả `false` nếu lỗi xảy ra.

### 11) `initialize()`
```java
    public static void initialize() throws Exception {
        try {
            Log.d(TAG, "Initializing encryption system...");
            
            if (!RSAUtil.keyPairExists()) {
                Log.d(TAG, "RSA key pair not found, generating new key pair...");
                RSAUtil.generateRSAKeyPair();
            } else {
                Log.d(TAG, "RSA key pair already exists");
            }
            
            Log.d(TAG, "Encryption system initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing encryption system: " + e.getMessage());
            throw e;
        }
    }
```
- Kiểm tra `RSAUtil.keyPairExists()` để biết key pair trong Android KeyStore đã sinh chưa.
- Nếu chưa: gọi `RSAUtil.generateRSAKeyPair()` để sinh và lưu vào KeyStore. RSAUtil sử dụng `KeyPairGenerator` với `KeyGenParameterSpec` (xem `RSAUtil`).
- Nếu có lỗi, method sẽ log và rethrow exception để caller xử lý (MainActivity bắt lỗi và trả về Flutter).

---

## Mối quan hệ với các file khác
- `AESUtil` (nằm `android/app/src/main/java/com/example/janitor/utils/AESUtil.java`):
  - `generateAESKey()` — tạo 256-bit key.
  - `encrypt(data, secretKey)` — AES/CBC encrypt, trả Base64 string có IV ở đầu.
  - `decrypt(encrypted, secretKey)` — base64 decode, tách IV, decrypt.
  - `getKeyBytes(secretKey)` — `secretKey.getEncoded()`.

- `RSAUtil` (nằm `android/app/src/main/java/com/example/janitor/utils/RSAUtil.java`):
  - `generateRSAKeyPair()` — tạo key pair và lưu vào Android Keystore (alias = `JanitorRSAKey`).
  - `keyPairExists()` — kiểm tra key có trong KeyStore.
  - `encrypt(byte[] data)` — dùng public key từ keystore để RSA-encrypt -> Base64 string.
  - `decrypt(String encryptedData)` — dùng private key để RSA-decrypt Base64 string -> byte[].

- `MainActivity` (lớp bridge cho Flutter): gọi `EncryptionManager.initialize()` và `EncryptionManager.encryptTxtFile(filePath)` từ method channel `com.example.janitor/encryption`.

> Ghi chú: mã hóa/giải mã được triển khai trong native Android; Flutter chỉ gọi API `initializeEncryption` và `encryptFile`.

---

## Gợi ý cải tiến (bảo mật & performance)
- Không log nội dung nhạy cảm (mặc dù file chỉ log độ dài, tránh log plaintext hoặc ciphertext nếu không cần).
- Sử dụng AES-GCM (AEAD) thay vì AES/CBC/PKCS5Padding để đảm bảo tính toàn vẹn dữ liệu (tag) cùng lúc.
- Sử dụng try-with-resources (`try (FileInputStream fis = new FileInputStream(file)) { ... }`) để xử lý I/O an toàn hơn và gọn hơn.
- Tránh đọc toàn bộ file vào RAM; dùng streaming `CipherInputStream` / `CipherOutputStream` để xử lý file lớn.
- Không lưu private key ra file; RSA private key đang dùng AndroidKeyStore (đã làm đúng). Không lưu AES key giải mã ở disk.
- Xem xét remove `.key` file hoặc lưu `.key` trên KeyStore/secure storage (nếu cần chia sẻ key giữa thiết bị, thì nên dùng khác).
- Kiểm tra permissions Android 11+ và xử lý API 30+ tương ứng (đã có phần `MainActivity` xử lý MANAGE_EXTERNAL_STORAGE).

---

## Nguồn gốc code
- Các thư viện crypto (AESUtil/RSAUtil) được triển khai trong repo (không phát hiện code copy trực tiếp từ các thư viện ngoài) — chúng dựa trên API Java/Android chuẩn: `javax.crypto` và `android.security.keystore`.
- `EncryptionManager` tích hợp AESUtil và RSAUtil (các lớp helper nội bộ) nên không phải là copy từ code chỗ khác trong repo, nhưng khái niệm hybrid AES-RSA là pattern phổ biến (nhiều tài liệu/guide minh họa cách làm tương tự).

---

## Câu hỏi & bước tiếp theo
Nếu bạn muốn mình:
- Ký tên & tóm tắt các hàm AES/RSA trong file `AESUtil` và `RSAUtil` để thêm phần tham khảo trong doc này, mình có thể mở rộng thêm.
- Sửa code `readTextFile` / `writeToFile` thành streaming và try-with-resources: mình có thể sửa những hàm này và cập nhật project.
- Thêm method decrypt qua Flutter: expose `decryptFile` trên `ENCRYPTION_CHANNEL` trong `MainActivity` và thêm UI/logic trên Dart.

---

Nếu bạn muốn mình tạo thêm bản chi tiết cho AESUtil và RSAUtil (per-line), mình sẽ mở rộng tài liệu tương tự.
