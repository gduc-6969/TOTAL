## generateAESKey() — Line-by-line
# Giải thích chi tiết `AESUtil.java`

Đường dẫn: `android/app/src/main/java/com/example/janitor/utils/AESUtil.java`

Mục tiêu: phân tích từng khối phương thức, mô tả hoạt động AES, IV, base64, và đề xuất thay đổi bảo mật/performance.

---

## Header & imports
```java
package com.example.janitor.utils;

import android.util.Base64;
import android.util.Log;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
```
- `KeyGenerator`, `SecretKey` — tạo và chứa secret AES key.
- `IvParameterSpec` — cấu trúc để truyền IV vào `Cipher`.
- `SecureRandom` — RNG an toàn để sinh IV và tạo key.

---

## Hằng số
```java
private static final String TAG = "AESUtil";
private static final String AES_ALGORITHM = "AES";
private static final String AES_TRANSFORMATION = "AES/CBC/PKCS5Padding";
private static final int AES_KEY_SIZE = 256; // 256-bit AES key
private static final int IV_SIZE = 16; // 16 bytes for AES CBC mode
```
- AES/CBC/PKCS5Padding đang dùng (không có authenticity); AES-GCM nên được dùng thay thế cho AEAD.
- `IV_SIZE` 16 bytes là chuẩn cho AES block size.

---

## generateAESKey()
```java
public static SecretKey generateAESKey() throws Exception {
    try {
        Log.d(TAG, "Generating AES key...");
        // 1) Log the action
        KeyGenerator keyGenerator = KeyGenerator.getInstance(AES_ALGORITHM); 
        keyGenerator.init(AES_KEY_SIZE, new SecureRandom());
        SecretKey secretKey = keyGenerator.generateKey();
        Log.d(TAG, "AES key generated successfully");
        return secretKey;
    } catch (Exception e) {
        Log.e(TAG, "Error generating AES key: " + e.getMessage());
        throw e;
    }
}
## encrypt(String data, SecretKey secretKey) — Line-by-line
```
- Sinh 256-bit key bằng `KeyGenerator`. Ở đây key generated không nằm trên KeyStore (exportable raw bytes).
- Nếu muốn non-exportable AES key, generate key trong KeyStore (symmetric key) — quyền hạn và compat phụ thuộc API level.

---

## encrypt(String data, SecretKey secretKey)
```java
public static String encrypt(String data, SecretKey secretKey) throws Exception {
    try {
        Log.d(TAG, "Starting AES encryption...");
        
        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        
        byte[] iv = new byte[IV_SIZE];
        SecureRandom secureRandom = new SecureRandom();
        secureRandom.nextBytes(iv);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
        
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivParameterSpec);
        
        byte[] encryptedBytes = cipher.doFinal(data.getBytes("UTF-8"));
        
        byte[] combinedData = new byte[IV_SIZE + encryptedBytes.length];
        System.arraycopy(iv, 0, combinedData, 0, IV_SIZE);
        System.arraycopy(encryptedBytes, 0, combinedData, IV_SIZE, encryptedBytes.length);
        
        String encryptedData = Base64.encodeToString(combinedData, Base64.DEFAULT);
        Log.d(TAG, "AES encryption completed successfully");
        
        return encryptedData;
    } catch (Exception e) {
        Log.e(TAG, "Error during AES encryption: " + e.getMessage());
        throw e;
    }
}
## decrypt(String encryptedData, SecretKey secretKey) — Line-by-line
```
- Khởi tạo `Cipher` cho AES/CBC.
- Tạo random IV (16 bytes) và khởi tạo cipher với `secretKey` + IV.
- `cipher.doFinal(plaintext)` để mã hóa.
- Prepend IV vào ciphertext (IV ở đầu) để dễ truyền và phục hồi.
- Base64 encode kết quả combined IV + ciphertext để lưu dưới dạng chuỗi.
- **Lưu ý**: dùng `Base64.DEFAULT` gây newline; `NO_WRAP` kiểm soát tốt hơn.

---

## decrypt(String encryptedData, SecretKey secretKey)
```java
public static String decrypt(String encryptedData, SecretKey secretKey) throws Exception {
    try {
        Log.d(TAG, "Starting AES decryption...");
        
        byte[] combinedData = Base64.decode(encryptedData, Base64.DEFAULT);
        
        byte[] iv = new byte[IV_SIZE];
        System.arraycopy(combinedData, 0, iv, 0, IV_SIZE);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
        
        byte[] encryptedBytes = new byte[combinedData.length - IV_SIZE];
        System.arraycopy(combinedData, IV_SIZE, encryptedBytes, 0, encryptedBytes.length);
        
        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, ivParameterSpec);
        
        byte[] decryptedBytes = cipher.doFinal(encryptedBytes);
        String decryptedData = new String(decryptedBytes, "UTF-8");
        
        Log.d(TAG, "AES decryption completed successfully");
        return decryptedData;
    } catch (Exception e) {
        Log.e(TAG, "Error during AES decryption: " + e.getMessage());
        throw e;
    }
}
## getKeyBytes(SecretKey secretKey) — Line-by-line
```
- Base64 decode, tách IV ra từ đoạn đầu, phần còn lại là ciphertext.
- `cipher.init(DECRYPT_MODE, secretKey, iv)` để giải mã.
- `cipher.doFinal()` trả plaintext bytes.
- Trả String UTF-8.
- Nếu ciphertext bị tamper, `doFinal()` có thể ném exception; không có integrity verification (CBC mode).

---

## getKeyBytes(SecretKey secretKey)
```java
public static byte[] getKeyBytes(SecretKey secretKey) {
    // Return the raw encoded bytes for the SecretKey
    return secretKey.getEncoded(); 
}
```
- Trả raw key bytes của `SecretKey`, nếu `SecretKey` là exportable.
- Nếu `SecretKey` được tạo bởi KeyStore như non-exportable symmetric key thì `getEncoded()` trả `null`.

---

## Vấn đề & đề xuất
- Đổi từ `AES/CBC/PKCS5Padding` sang `AES/GCM/NoPadding` (AEAD) để đảm bảo integrity.
  - Update iv size -> 12 bytes recommended, và sử dụng `GCMParameterSpec`.
- Dùng streaming để tránh đọc file toàn bộ vào RAM: `CipherOutputStream` / `CipherInputStream`.
- Thay `Base64.DEFAULT` -> `Base64.NO_WRAP` để tránh newline khi lưu file.
- Không log giá trị khóa hoặc plaintext. Sau khi wrapping AES key bằng RSA, hãy xóa raw key bytes `Arrays.fill(aesKeyBytes, (byte) 0);`.
- Tìm cách tạo AES key trực tiếp trong KeyStore (non-exportable) nếu muốn thấp hơn bề mặt tấn công, hoặc implement KeyWrap with KeyStore.

---

## Kết luận
- `AESUtil` là phần xử lý AES chính cho app: generate key, encrypt, decrypt.
- Hiện implementation đúng cho mục demo nhưng có hạn chế bảo mật: thiếu AEAD, exportable key, Base64 flags, no streaming. Nâng cấp có thể cải thiện đáng kể.

---

*Xem thêm: `docs/EncryptionManager-detailed-explanation.md` và `docs/RSAUtil-detailed-explanation.md`.*
