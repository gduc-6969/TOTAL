package com.example.janitor.utils;

import android.util.Log;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import java.security.SecureRandom;

 
public class AESUtil {
    private static final String TAG = "AESUtil";
    private static final String AES_ALGORITHM = "AES";
    private static final String AES_TRANSFORMATION = "AES/CBC/PKCS5Padding";
    private static final int AES_KEY_SIZE = 256; // 256-bit AES key
    private static final int IV_SIZE = 16; // 16 bytes for AES CBC mode

    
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

    
    public static byte[] getKeyBytes(SecretKey secretKey) {
        return secretKey.getEncoded();
    }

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
}
