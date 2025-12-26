# AESUtil.java Analysis

## Overview
The `AESUtil.java` file is a utility class in the Android application that provides AES (Advanced Encryption Standard) encryption and decryption functionality. It uses AES-256 with CBC mode and PKCS5 padding. The class includes methods for generating keys, encrypting/decrypting byte arrays, and handling initialization vectors (IVs). There is no Firebase integration in this file; it relies solely on standard Java cryptography APIs and Android utilities for logging.

## Detailed Code Explanation

### Package Declaration and Imports (Lines 1-9)
```java
package com.example.janitor.utils;

import android.util.Log;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import java.security.SecureRandom;
```

- Line 1: Declares the package for the utility class.
- Line 3: Imports Android logging utility for debug/error messages.
- Lines 5-9: Imports Java cryptography classes for encryption operations (`Cipher`, `KeyGenerator`, `SecretKey`, `IvParameterSpec`) and secure random number generation (`SecureRandom`).

### Class Declaration and Constants (Lines 11-17)
```java
public class AESUtil {
    private static final String TAG = "AESUtil";
    private static final String AES_ALGORITHM = "AES";
    private static final String AES_TRANSFORMATION = "AES/CBC/PKCS5Padding";
    private static final int AES_KEY_SIZE = 256; // 256-bit AES key
    private static final int IV_SIZE = 16; // 16 bytes for AES CBC mode
```

- Line 12: Defines the public class `AESUtil`.
- Line 13: Constant for logging tag.
- Line 14: Specifies AES algorithm string.
- Line 15: Defines the transformation as AES in CBC mode with PKCS5 padding.
- Line 16: Sets key size to 256 bits.
- Line 17: Defines IV size as 16 bytes, required for CBC mode.

### generateAESKey Method (Lines 20-32)
```java
public static SecretKey generateAESKey() throws Exception {
    try {
        Log.d(TAG, "Generating AES key...");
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
```

- Line 20: Static method to generate an AES key, throws exceptions.
- Line 22: Logs start of key generation.
- Line 23: Creates a KeyGenerator instance for AES.
- Line 24: Initializes with 256-bit key size and SecureRandom for entropy.
- Line 25: Generates the secret key.
- Line 26: Logs success.
- Lines 28-30: Catches and logs any exceptions, re-throws them.

### getKeyBytes Method (Lines 34-36)
```java
public static byte[] getKeyBytes(SecretKey secretKey) {
    return secretKey.getEncoded();
}
```

- Line 34: Static method to get the raw bytes of a SecretKey.
- Line 35: Returns the encoded key bytes.

### encrypt Method (byte[] version) (Lines 39-65)
```java
// Overloaded encrypt method for byte[] input/output
public static byte[] encrypt(byte[] data, SecretKey secretKey) throws Exception {
    try {
        Log.d(TAG, "Starting AES encryption for byte[]...");

        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);

        byte[] iv = new byte[IV_SIZE];
        SecureRandom secureRandom = new SecureRandom();
        secureRandom.nextBytes(iv);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);

        cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivParameterSpec);

        byte[] encryptedBytes = cipher.doFinal(data);

        byte[] combinedData = new byte[IV_SIZE + encryptedBytes.length];
        System.arraycopy(iv, 0, combinedData, 0, IV_SIZE);
        System.arraycopy(encryptedBytes, 0, combinedData, IV_SIZE, encryptedBytes.length);

        Log.d(TAG, "AES encryption for byte[] completed successfully");

        return combinedData; // Return raw bytes, no Base64 encoding
    } catch (Exception e) {
        Log.e(TAG, "Error during AES encryption for byte[]: " + e.getMessage());
        throw e;
    }
}
```

- Line 39: Comment indicating overloaded method for byte array input/output.
- Line 40: Static method to encrypt byte array, returns raw bytes with IV prepended.
- Line 42: Logs start of encryption.
- Line 44: Creates Cipher instance with AES transformation.
- Lines 46-49: Generates random IV using SecureRandom.
- Line 51: Initializes cipher in encrypt mode with key and IV.
- Line 53: Encrypts the input byte array.
- Lines 55-57: Combines IV and encrypted data into one byte array.
- Line 59: Logs success.
- Line 61: Returns combined IV+encrypted bytes without Base64 encoding.
- Lines 63-65: Catches and logs exceptions, re-throws.

### decrypt Method (byte[] version) (Lines 68-93)
```java
// Overloaded decrypt method for byte[] input/output
public static byte[] decrypt(byte[] encryptedData, SecretKey secretKey) throws Exception {
    try {
        Log.d(TAG, "Starting AES decryption for byte[]...");

        byte[] combinedData = encryptedData; // No Base64 decoding needed

        byte[] iv = new byte[IV_SIZE];
        System.arraycopy(combinedData, 0, iv, 0, IV_SIZE);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);

        byte[] encryptedBytes = new byte[combinedData.length - IV_SIZE];
        System.arraycopy(combinedData, IV_SIZE, encryptedBytes, 0, encryptedBytes.length);

        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, ivParameterSpec);

        byte[] decryptedBytes = cipher.doFinal(encryptedBytes);

        Log.d(TAG, "AES decryption for byte[] completed successfully");
        return decryptedBytes;
    } catch (Exception e) {
        Log.e(TAG, "Error during AES decryption for byte[]: " + e.getMessage());
        throw e;
    }
}
```

- Line 68: Comment indicating overloaded method for byte array input/output.
- Line 69: Static method to decrypt byte array (with prepended IV), returns decrypted bytes.
- Line 71: Logs start of decryption.
- Line 73: Uses input directly as combined data (no Base64 decoding).
- Lines 75-76: Extracts IV from the first 16 bytes.
- Lines 78-79: Extracts encrypted bytes from the remaining data.
- Line 81: Creates Cipher instance.
- Line 82: Initializes in decrypt mode with key and IV.
- Line 84: Decrypts the encrypted bytes.
- Line 86: Logs success.
- Line 87: Returns decrypted bytes.
- Lines 89-91: Catches and logs exceptions, re-throws.

## Methods Used and Definitions

### Methods Defined in This File
- `generateAESKey()`: Generates AES secret key.
- `getKeyBytes(SecretKey)`: Gets byte array from AES key.
- `encrypt(byte[], SecretKey)`: Encrypts byte array with AES.
- `decrypt(byte[], SecretKey)`: Decrypts byte array with AES.

### External Methods Called
- `KeyGenerator.getInstance(String)`: Defined in `javax.crypto.KeyGenerator` - creates a key generator for the specified algorithm.
- `SecureRandom.nextBytes(byte[])`: Defined in `java.security.SecureRandom` - fills array with random bytes.
- `Cipher.getInstance(String)`: Defined in `javax.crypto.Cipher` - creates a cipher for the specified transformation.
- `Cipher.init(int, Key, AlgorithmParameterSpec)`: Defined in `javax.crypto.Cipher` - initializes the cipher.
- `Cipher.doFinal(byte[])`: Defined in `javax.crypto.Cipher` - performs encryption/decryption.
- `SecretKey.getEncoded()`: Defined in `javax.crypto.SecretKey` - returns key as byte array.
- `Log.d(String, String)` and `Log.e(String, String)`: Defined in `android.util.Log` - logging utilities.
- `System.arraycopy(Object, int, Object, int, int)`: Defined in `java.lang.System` - copies array elements.

## Firebase Integration
No Firebase integration is present in this file. The class focuses solely on cryptographic operations using standard Java and Android APIs.