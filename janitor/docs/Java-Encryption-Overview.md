# Tóm tắt: Các file Java liên quan tới mã hoá/giải mã

Đường dẫn tham chiếu trong repo:
- `android/app/src/main/java/com/example/janitor/MainActivity.java`
- `android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java`
- `android/app/src/main/java/com/example/janitor/utils/AESUtil.java`
- `android/app/src/main/java/com/example/janitor/utils/RSAUtil.java`

Mục tiêu: tài liệu này giải thích ngắn gọn và dễ hiểu về từng file Java liên quan tới việc mã hoá và giải mã trong ứng dụng, mối quan hệ giữa các file, và trình tự các hàm gọi chính.

---

## 1) Mục đích chính của từng file

- `MainActivity.java`
  - Vai trò: cầu nối Flutter <-> Android native thông qua MethodChannel.
  - Mục đích liên quan mã hoá:
    - Đăng ký 2 method channel: `com.example.janitor/files` và `com.example.janitor/encryption`.
    - Kiểm tra/Request permission để đọc/ghi file.
    - Cung cấp 2 method chính cho Flutter qua `ENCRYPTION_CHANNEL`:
      - `initializeEncryption` -> gọi `EncryptionManager.initialize()` và `createTestFile()`.
      - `encryptFile` -> gọi `performFileEncryption()` (sau đó `EncryptionManager.encryptTxtFile(...)`).
    - `performFileEncryption()` thực hiện call `EncryptionManager` để mã hoá file test, xóa file gốc nếu cần và trả đường dẫn file đã mã hoá cho Flutter.

- `EncryptionManager.java`
  - Vai trò: API logic mã hoá/giải mã native (hybrid AES + RSA).
  - Mục đích:
    - Thực hiện `encryptMessage` và `decryptMessage` (hybrid encryption/decryption).
    - Thực hiện `encryptTxtFile` & `decryptTxtFile` (tạo file `.encrypted` & `.key` hoặc restore `.decrypted.txt`).
    - Quản lý read/write file helper (`readTextFile`, `writeToFile`) và xóa file gốc (`deleteOriginalFile`).
    - `initialize()` để đảm bảo RSA KeyPair trong AndroidKeyStore tồn tại (dùng `RSAUtil`).
  - Lưu ý: `encryptTxtFile` chỉ hỗ trợ `.txt` theo cách cài sẵn.

- `AESUtil.java`
  - Vai trò: helper AES (symmetric) encryption.
  - Mục đích:
    - `generateAESKey()` — sinh AES SecretKey (256-bit).
    - `encrypt(String data, SecretKey secretKey)` — AES/CBC/PKCS5Padding, tạo IV, trả Base64 string có IV prepend.
    - `decrypt(String encryptedData, SecretKey secretKey)` — Base64 decode, tách IV, decrypt, trả plaintext.
    - `getKeyBytes(SecretKey secretKey)` — trả byte[] của key (secretKey.getEncoded()).

- `RSAUtil.java`
  - Vai trò: helper RSA (asymmetric) encryption/KeyStore.
  - Mục đích:
    - `generateRSAKeyPair()` — tạo cặp key RSA trong AndroidKeyStore (alias `JanitorRSAKey`).
    - `keyPairExists()` — kiểm tra key pair đã tồn tại.
    - `encrypt(byte[] data)` — RSA-encrypt data bằng publicKey từ KeyStore -> trả Base64.
    - `decrypt(String encryptedData)` — RSA-decrypt Base64 bằng privateKey từ KeyStore -> trả byte[] (plaintext bytes, thường là AES key bytes).

---

## 2) Mối quan hệ chung / Sequence (Luồng hoạt động chính)

Các phương thức quan trọng luồng gọi theo thứ tự (sơ đồ đơn giản):

1. Flutter (Dart) gọi `encryptionPlatform.invokeMethod('initializeEncryption')`
   - Được MainActivity xử lý: gọi `EncryptionManager.initialize()`.
   - `EncryptionManager.initialize()` kiểm tra `RSAUtil.keyPairExists()`; nếu chưa có, gọi `RSAUtil.generateRSAKeyPair()` để tạo cặp key RSA trong AndroidKeyStore.
   - MainActivity có thể gọi `createTestFile()` để tạo `janitor_secret.txt` trong folder Downloads.

2. Flutter bấm nút "Clean" -> gọi `encryptionPlatform.invokeMethod('encryptFile')`
   - MainActivity xử lý `encryptFile` bằng `performFileEncryption()`.
   - `performFileEncryption()` gọi `EncryptionManager.initialize()` (lại, đảm bảo keys) rồi `EncryptionManager.encryptTxtFile(testFilePath)`.

3. `EncryptionManager.encryptTxtFile(testFilePath)` thực hiện:
   a. Kiểm tra file tồn tại & extension `.txt`.
   b. `readTextFile(txtFile)` đọc toàn bộ nội dung plaintext.
   c. `EncryptedData encryptedData = encryptMessage(fileContent)` gọi:
      - `AESUtil.generateAESKey()` để tạo một AES key (SecretKey).
      - `String encryptedMessage = AESUtil.encrypt(fileContent, aesKey)` để tạo ciphertext (Base64 contains IV + ciphertext).
      - `byte[] aesKeyBytes = AESUtil.getKeyBytes(aesKey)` -> `String encryptedAESKey = RSAUtil.encrypt(aesKeyBytes)` (RSA encrypt AES key) -> trả `EncryptedData`.
   d. `writeToFile(encryptedFilePath, encryptedData.getEncryptedMessage())` -> tạo `file.txt.encrypted` chứa Base64 ciphertext.
   e. `writeToFile(keyFilePath, encryptedData.getEncryptedAESKey())` -> tạo `file.txt.key` chứa Base64 RSA-encrypted AES key.
   f. (Tùy chọn) `deleteOriginalFile(txtFilePath)` để xóa file plaintext gốc.

4. Khi cần giải mã (hiện chưa gọi từ UI), 
   - `EncryptionManager.decryptTxtFile(encryptedFilePath)` làm:
     - `readTextFile(encryptedFilePath)` -> `encryptedMessage`.
     - `readTextFile(keyFilePath)` -> `encryptedAESKey`.
     - `EncryptedData encryptedData = new EncryptedData(encryptedMessage, encryptedAESKey)`.
     - `String plaintext = decryptMessage(encryptedData)` ->
       - `byte[] aesKeyBytes = RSAUtil.decrypt(encryptedAESKey)` (private key từ KeyStore) -> `SecretKey`.
       - `AESUtil.decrypt(encryptedMessage, aesKey)` -> plaintext.
     - `writeToFile(base + ".decrypted.txt", plaintext)`.

---

## 3) Luồng function calls (text diagram)

Flutter
  └─ invokes: `initializeEncryption` -> MainActivity -> `EncryptionManager.initialize()`

Flutter
  └─ invokes: `encryptFile` -> MainActivity -> `performFileEncryption()`
                                     └─ `EncryptionManager.initialize()`
                                     └─ `EncryptionManager.encryptTxtFile()`
                                         └─ `readTextFile()`
                                         └─ `encryptMessage()`
                                             ├─ `AESUtil.generateAESKey()`
                                             ├─ `AESUtil.encrypt()`
                                             └─ `RSAUtil.encrypt()`
                                         └─ `writeToFile(encryptedFilePath, encryptedMessage)`
                                         └─ `writeToFile(keyFilePath, encryptedAESKey)`
                                         └─ optional: `deleteOriginalFile()`

Decrypt flow (not exposed in Flutter yet):

`EncryptionManager.decryptTxtFile()`
  └─ `readTextFile(encryptedFile)` → encryptedMessage
  └─ `readTextFile(keyFile)` → encryptedAESKey
  └─ `decryptMessage(encryptedData)`
      ├─ `RSAUtil.decrypt(encryptedAESKey)` → aesKeyBytes
      ├─ `SecretKey aesKey = new SecretKeySpec(...)`
      └─ `AESUtil.decrypt(encryptedMessage, aesKey)` → plaintext
  └─ `writeToFile(decryptedFilePath, plaintext)`

---

## 4) Những chú ý ngắn gọn
- `RSAUtil` dùng AndroidKeyStore: đảm bảo private key nằm trong Keystore (không export) — đây là best practice.
- Current design stores `file.encrypted` (Base64 ciphertext) và `file.key` (Base64 RSA-encrypted AES key) as file pair. Nếu attacker truy cập device storage + private key (lỗ hổng hệ thống), dữ liệu có thể bị giải mã.
- `AESUtil` dùng AES/CBC/PKCS5Padding (không có authentication). AES-GCM (AEAD) tốt hơn vì có tính integrity.
- `readTextFile()`/`writeToFile()` dùng read-all/write-all: không tối ưu cho file lớn; sử dụng streaming `CipherInputStream`/`CipherOutputStream` để xử lý file lớn.

---

## 5) Nếu cần mở rộng
- Bạn có thể expose `decryptFile` method cho Flutter trong `ENCRYPTION_CHANNEL` (MainActivity) để người dùng có thể giải mã trực tiếp qua UI.
- Nếu muốn file `.encrypted` lưu raw bytes (nhanh hơn & nhỏ hơn): decode Base64 trước khi ghi.
- Cập nhật `AESUtil` sang `AES/GCM/NoPadding` để bảo vệ integrity.

---

Tôi có thể: 
- Viết thêm một sơ đồ sequence (ASCII art),
- Hoặc chỉnh code để hỗ trợ streaming / AES-GCM / không lưu `.key` file.

Bạn muốn mình bổ sung phần nào tiếp theo?