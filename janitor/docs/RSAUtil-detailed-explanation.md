# Giải thích chi tiết `RSAUtil.java`

Đường dẫn: `android/app/src/main/java/com/example/janitor/utils/RSAUtil.java`

Mục tiêu: giải thích từng khối chính của file, ý nghĩa, runtime behavior, và khuyến cáo bảo mật.

---

## Header & imports
```java
package com.example.janitor.utils;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;

import javax.crypto.Cipher;
```
- `KeyGenParameterSpec`, `KeyProperties` — dùng để cấu hình khi sinh key pair trong AndroidKeyStore.
- `Base64` — dùng để encode/decode bytes sang text khi lưu vào file.
- `Log` — logging (debug, warn, error).
- `Cipher` — API của crypto để thực hiện RSA encrypt/decrypt.

---

## Hằng số / cấu hình
```java
private static final String TAG = "RSAUtil";
private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
private static final String RSA_ALGORITHM = "RSA";
private static final String RSA_TRANSFORMATION = "RSA/ECB/PKCS1Padding"; // hiện đang dùng PKCS#1 v1.5
private static final String KEY_ALIAS = "JanitorRSAKey"; // alias lưu trữ key pair
private static final int RSA_KEY_SIZE = 2048; // kích thước key
```
- `RSA_TRANSFORMATION` hiện-các dùng **`PKCS1Padding`**, khuyến nghị nâng lên **OAEP** (ví dụ `OAEPWithSHA-256AndMGF1Padding`).
- `KEY_ALIAS` quy ước alias cho key pair trong KeyStore.

---

## generateRSAKeyPair() — Line-by-line
```java
public static void generateRSAKeyPair() throws Exception {
    // Start: signify the operation in logs
    try {
        Log.d(TAG, "Generating RSA key pair...");

        // 1) Create a KeyPairGenerator instance bound to AndroidKeyStore and RSA algorithm.
        //    KeyProperties.KEY_ALGORITHM_RSA -> "RSA"
        //    ANDROID_KEYSTORE -> use the secure key storage in Android
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_RSA, ANDROID_KEYSTORE);

        // 2) Build the KeyGenParameterSpec that configures the properties of the key pair
        //    KEY_ALIAS: the alias/name used to retrieve the key from KeyStore later.
        //    PURPOSE_ENCRYPT | PURPOSE_DECRYPT: this key can be used for both encrypt and decrypt.
        //    setKeySize: 2048 bits (RSA_KEY_SIZE constant)
        //    setEncryptionPaddings: specify padding for RSA operations (currently PKCS1)
        //    setDigests: list of accepted digest algorithms for OAEP or signatures
        KeyGenParameterSpec keyGenParameterSpec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(RSA_KEY_SIZE)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1)
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
                .build();

        // 3) Initialize the generator and create the key pair; this stores the pair inside KeyStore
        keyPairGenerator.initialize(keyGenParameterSpec);
        KeyPair keyPair = keyPairGenerator.generateKeyPair();

        // 4) Log a success message
        Log.d(TAG, "RSA key pair generated and stored successfully in AndroidKeyStore");
    } catch (Exception e) {
        // 5) Error handling: log error and rethrow so callers can handle failures
        Log.e(TAG, "Error generating RSA key pair: " + e.getMessage());
        throw e;
    }
}
```
- **Mục đích**: tạo RSA key pair (public/private) và lưu vào AndroidKeyStore (private key non-exportable), alias = `JanitorRSAKey`.
- `KeyGenParameterSpec.Builder(..., PURPOSE_ENCRYPT | PURPOSE_DECRYPT)` — chỉ định mục đích sử dụng cho key.
- `setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1)` — cấu hình padding. Hãy cân nhắc đổi thành `ENCRYPTION_PADDING_RSA_OAEP` để dùng OAEP.
- `setDigests` — mặc dù dùng RSA-OAEP, digest dùng là SHA256/512.
- Lưu ý: nếu device hỗ trợ hardware-backed keystore, private keys được đặt tại HSM và không xuất được.

---

## keyPairExists() — Line-by-line
```java
public static boolean keyPairExists() {
    try {
        // 1) Get the system KeyStore instance for AndroidKeyStore
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        // 2) load(null) initializes the KeyStore with default parameters or the system's keystore
        keyStore.load(null);
        // 3) containsAlias -> check if the alias/key exists
        boolean exists = keyStore.containsAlias(KEY_ALIAS);
        // 4) log and return
        Log.d(TAG, "RSA key pair exists: " + exists);
        return exists;
    } catch (Exception e) {
        // 5) on error, log the failure and return false (caller should handle generate)
        Log.e(TAG, "Error checking key existence: " + e.getMessage());
        return false;
    }
}
```
- Trả `true` nếu `KeyStore.containsAlias(KEY_ALIAS)` -> alias đã tồn tại.
- `keyStore.load(null);` phải gọi để load KeyStore instance trước khi truy xuất.

---

## getPublicKey() — Line-by-line
```java
private static PublicKey getPublicKey() throws Exception {
    try {
        // 1) Load KeyStore instance
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        // 2) getCertificate() returns the certificate for the alias, which contains the public key
        //    Note: getCertificate can return null if the alias is not found -> NPE if not checked
        java.security.cert.Certificate cert = keyStore.getCertificate(KEY_ALIAS);
        if (cert == null) {
            throw new IllegalStateException("No certificate found under alias: " + KEY_ALIAS);
        }
        PublicKey publicKey = cert.getPublicKey();
        Log.d(TAG, "Public key retrieved successfully");
        return publicKey;
    } catch (Exception e) {
        Log.e(TAG, "Error retrieving public key: " + e.getMessage());
        throw e;
    }
}
```
- Lấy `Certificate` từ KeyStore và lấy `publicKey` từ certificate.
- Nếu alias không tồn tại, `getCertificate(KEY_ALIAS)` trả null → `getPublicKey()` gây NPE. Cần check alias/cert trước.

---

## getPrivateKey() — Line-by-line
```java
private static PrivateKey getPrivateKey() throws Exception {
    try {
        // 1) Load KeyStore
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        // 2) getKey(alias, password) fetches the key; for KeyStore-backed keys the password param is usually null
        java.security.Key key = keyStore.getKey(KEY_ALIAS, null);
        if (key == null) {
            throw new IllegalStateException("No key found for alias: " + KEY_ALIAS);
        }
        if (!(key instanceof PrivateKey)) {
            throw new IllegalStateException("Key for alias exists but is not a PrivateKey");
        }
        PrivateKey privateKey = (PrivateKey) key;
        Log.d(TAG, "Private key retrieved successfully");
        return privateKey;
    } catch (Exception e) {
        Log.e(TAG, "Error retrieving private key: " + e.getMessage());
        throw e;
    }
}
```
- Lấy `Key` từ KeyStore và cast về `PrivateKey`.
- PrivateKey được dùng để `Cipher.init(Cipher.DECRYPT_MODE, privateKey)`.
- Nếu alias không tồn tại hoặc key không xuất được, `getKey()` trả null hoặc ném exception — cần xử lý.

---

## encrypt(byte[] data) — Line-by-line
```java
public static String encrypt(byte[] data) throws Exception {
    try {
        // 1) Log start of operation
        Log.d(TAG, "Starting RSA encryption...");

        // 2) Retrieve public key (from KeyStore via getPublicKey())
        PublicKey publicKey = getPublicKey();

        // 3) Create Cipher instance for specified transformation
        //    RSA_TRANSFORMATION is a constant: "RSA/ECB/PKCS1Padding"
        Cipher cipher = Cipher.getInstance(RSA_TRANSFORMATION);
        // 4) Initialize cipher for encryption with public key
        cipher.init(Cipher.ENCRYPT_MODE, publicKey);

        // 5) Encrypt the raw data bytes
        byte[] encryptedBytes = cipher.doFinal(data);

        // 6) Encode to Base64 string for textual storage (use NO_WRAP if you want to avoid newlines)
        String encryptedData = Base64.encodeToString(encryptedBytes, Base64.DEFAULT);

        Log.d(TAG, "RSA encryption completed successfully");
        return encryptedData;
    } catch (Exception e) {
        Log.e(TAG, "Error during RSA encryption: " + e.getMessage());
        throw e;
    }
}
```
- `getPublicKey()` được gọi trước khi encrypt.
- `Cipher.getInstance(RSA_TRANSFORMATION)` — tạo cipher với transformation `RSA/ECB/PKCS1Padding`.
- Giải mã: `cipher.doFinal(data)`
- Encoding result với `Base64.DEFAULT` -> có thể sinh newline. Thông thường dùng `Base64.NO_WRAP` để tránh newlines trong file.

---

## decrypt(String encryptedData) — Line-by-line
```java
public static byte[] decrypt(String encryptedData) throws Exception {
    try {
        // 1) Log start
        Log.d(TAG, "Starting RSA decryption...");

        // 2) Retrieve PrivateKey (from KeyStore via getPrivateKey())
        PrivateKey privateKey = getPrivateKey();

        // 3) Create cipher for RSA with same transformation as encryption
        Cipher cipher = Cipher.getInstance(RSA_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, privateKey);

        // 4) Base64 decode the incoming encrypted string to bytes
        byte[] encryptedBytes = Base64.decode(encryptedData, Base64.DEFAULT);

        // 5) Decrypt via cipher.doFinal
        byte[] decryptedBytes = cipher.doFinal(encryptedBytes);

        Log.d(TAG, "RSA decryption completed successfully");
        return decryptedBytes;
    } catch (Exception e) {
        Log.e(TAG, "Error during RSA decryption: " + e.getMessage());
        throw e;
    }
}
```
- `getPrivateKey()` lấy private key từ KeyStore.
- Cipher init với privateKey cho decrypt.
- Decode Base64 -> `cipher.doFinal(encryptedBytes)` -> raw bytes.
- Trả bytes (không trả SecretKey trực tiếp để tránh export keys).

---

## Ghi chú bảo mật & cải tiến
- `RSA_TRANSFORMATION` nên là `RSA/ECB/OAEPWithSHA-256AndMGF1Padding` (OAEP) cho độ an toàn cao hơn.
- Trong `KeyGenParameterSpec` sử dụng `.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)` và `.setDigests(KeyProperties.DIGEST_SHA256)`.
- Thêm null-check: `keyStore.containsAlias(KEY_ALIAS)` trước khi lấy certificate/key để tránh NPE.
- Dùng `Base64.NO_WRAP` để tránh newline khi lưu file.
- Sync key generation to avoid race condition nếu nhiều luồng gọi `generateRSAKeyPair()`.
- Giải thích khái quát: private key nằm trong KeyStore; nếu bị xóa, mọi `.key` đã tạo trước đó không thể giải mã.

---

## T chất & lời kết
- `RSAUtil` hiện đã làm đúng nhiệm vụ: phát hiện, tạo key pair, mã hóa và giải mã bytes.
- Để nâng cao bảo mật: OAEP padding, Base64 NO_WRAP, defensive null checks, và xử lý race conditions.
- Nếu muốn, tôi có thể cập nhật file `RSAUtil` để add checks, switch OAEP, and fix Base64 flags.

---

*Xem thêm: `docs/App-Operation-Overview.md` và `docs/EncryptionManager-detailed-explanation.md` để hiểu luồng giữa các module.*
