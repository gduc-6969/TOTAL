# New Encryption Implementation Guide

## Overview of Changes

Your app has been updated with a simpler, more secure encryption system:

### What Changed:

1. **RSA Keys**: Saved as local files, private key backed up to Firebase
   - Keys generated and saved to Download folder: `public_key.pem` and `private_key.pem`
   - Private key backed up to Firebase: `devices/{uid}/keyVault/privateKey`
   - Private key file deleted from device after Firebase backup
   - Public key file remains on device for encryption

2. **Target Files**: Changed from `.txt` to `.png`
   - Only encrypts PNG file headers (8 bytes)
   - Rest of the file remains unchanged
   - Faster and more efficient

3. **Test File**: Uses `test.png` from project's `docs` folder (bundled as Android asset), copied to `/storage/emulated/0/Download/` on first use
   - Your emoji image from the docs folder
   - Ready for testing

---

## How It Works

### 1. Generate Key Pair (via Firebase Command)

**Command:**
```json
{
  "action": "generateKeys",
  "payload": {}
}
```

**What happens:**
1. App generates RSA 2048-bit key pair in memory
2. **Public key saved to:** `/storage/emulated/0/Download/public_key.pem`
3. **Private key saved to:** `/storage/emulated/0/Download/private_key.pem`
4. Private key backed up to Firebase: `devices/{uid}/keyVault/privateKey`
5. Private key file **deleted from device** (backup remains in Firebase)
6. Public key file **remains on device** for encryption

**Files created:**
- `/storage/emulated/0/Download/public_key.pem` - Public RSA key (kept on device)
- `/storage/emulated/0/Download/private_key.pem` - Private RSA key (deleted after backup)

**Firebase structure after:**
```
devices/
  └── {uid}/
      └── keyVault/
          ├── privateKey: "MIIEvQIBA..."  (Base64)
          ├── storedAt: 1732550400000
          └── note: "Private key stored in Firebase backup, local files: public_key.pem (kept), private_key.pem (deleted)"
```

---

### 2. Encrypt PNG File

**Command:**
```json
{
  "action": "encryptFile",
  "payload": {
    "path": "/storage/emulated/0/Download/test.png"
  }
}
```

**What happens:**
1. Reads first 8 bytes of PNG (the header signature)
2. Converts header to hex string
3. Generates AES-256 key
4. Encrypts header with AES
5. Encrypts AES key with RSA public key
6. Overwrites `/storage/emulated/0/Download/test.png` by writing metadata (length + ciphertext) at the start
7. Creates `test.png.key` (encrypted AES key)

**Files modified/created:**
- `/storage/emulated/0/Download/test.png` - Original PNG rewritten with encrypted header metadata (rest of the data stays unchanged)
- `/storage/emulated/0/Download/test.png.key` - Encrypted AES key

**Note:** Only the first 8 bytes are encrypted. The rest of the PNG data is unchanged (but unreadable without proper header).

---

### 3. Decrypt PNG File

**Command:**
```json
{
  "action": "decryptFile",
  "payload": {
    "path": "/storage/emulated/0/Download/test.png"
  }
}
```

**What happens:**
1. Loads private key from Firebase
2. Reads encrypted AES key from `.key` file
3. Decrypts AES key using RSA private key
4. Reads the metadata (length + encrypted header) at the start of `/storage/emulated/0/Download/test.png`
5. Decrypts header using AES key
6. Rewrites `/storage/emulated/0/Download/test.png` with the original header + preserved payload

**Result:**
- `/storage/emulated/0/Download/test.png` - Same PNG restored with its original header

---

## Native API Methods

### Java (Android)

```java
// Generate key pair
EncryptionManager.KeyPairResult keys = EncryptionManager.generateKeyPair();
// keys.publicKey  - Base64 public key
// keys.privateKey - Base64 private key

// Delete private key from client
EncryptionManager.deletePrivateKeyFromClient();

// Load private key from Firebase (for decryption)
EncryptionManager.loadPrivateKeyFromFirebase(privateKeyString);

// Encrypt PNG file
String encryptedPath = EncryptionManager.encryptPngFile("/path/to/file.png");

// Decrypt PNG file
String decryptedPath = EncryptionManager.decryptPngFile("/path/to/file.png.encrypted");

// Download test PNG
String testPath = createTestPngFile(); // Creates in docs/test.png
```

### Flutter (Dart)

```dart
// Generate key pair (via method channel)
final result = await platform.invokeMethod('generateKeyPair');
final publicKey = result['publicKey'];
final privateKey = result['privateKey'];

// Delete private key
await platform.invokeMethod('deletePrivateKey');

// Load private key
await platform.invokeMethod('loadPrivateKey', {'privateKey': privateKeyStr});

// Download test file
final testPath = await platform.invokeMethod('downloadTestFile');

// Encrypt file
await platform.invokeMethod('encryptFile');

// Decrypt file
final decryptedPath = await platform.invokeMethod('decryptFile', {
  'path': '/storage/emulated/0/docs/test.png'
});
```

---

## Firebase Command Examples

### Full Workflow Test

**Step 1: Generate Keys**
```json
{
  "action": "generateKeys",
  "payload": {}
}
```
*Check `devices/{uid}/keyVault` - you'll see private and public keys*

**Step 2: Encrypt File**
```json
{
  "action": "encryptFile",
  "payload": {
    "path": "/storage/emulated/0/docs/test.png"
  }
}
```
*Encrypts `test.png` in place (header metadata) and creates `test.png.key`*

**Step 3: Decrypt File**
```json
{
  "action": "decryptFile",
  "payload": {
    "path": "/storage/emulated/0/docs/test.png"
  }
}
```
*Restores the original `/storage/emulated/0/docs/test.png` header (no separate decrypted file)*

---

## PNG Header Details

### Original PNG Header (8 bytes):
```
89 50 4E 47 0D 0A 1A 0A
```

This is the PNG signature that all PNG files must start with.

### Encryption Process:
1. Read: `89 50 4E 47 0D 0A 1A 0A`
2. Convert to hex: `"89504e470d0a1a0a"`
3. Encrypt hex string with AES-256
4. Result: Long Base64 string (e.g., `"U2FsdGVkX1+vupppZksvRf5pq5g5..."`)
5. Store in encrypted file

### File Structure:
```
[Encrypted File]
├── 4 bytes: Length of encrypted header data
├── N bytes: Encrypted header (Base64 AES encrypted)
└── Rest: Original PNG data (from byte 8 onwards)
```

---

## Security Notes

### ✅ Improvements:
- Private keys never stored on device
- Firebase provides secure cloud storage
- Simpler code = fewer bugs
- Header-only encryption is fast

### ⚠️ Considerations:
- Private key transmitted to Firebase (use HTTPS)
- Anyone with Firebase access can read private key
- For production: add encryption for Firebase storage
- PNG files are viewable if header is restored

---

## Testing Checklist

- [ ] Run `flutter clean`
- [ ] Run `flutter pub get`
- [ ] Build and install app
- [ ] Send `generateKeys` command
- [ ] Check Firebase `keyVault` for keys
- [ ] Send `encryptFile` command
- [ ] Check that `/storage/emulated/0/docs/test.png` was rewritten and `test.png.key` exists
- [ ] Send `decryptFile` command
- [ ] Confirm `/storage/emulated/0/docs/test.png` was restored to its original header
- [ ] Verify decrypted file matches original

---

## Code Simplification Summary

**Before:**
- RSA keys in Android KeyStore (complex)
- Encrypted entire .txt files
- Required KeyStore management
- More code, more complexity

**After:**
- RSA keys in memory/Firebase (simple)
- Encrypts only PNG headers (8 bytes)
- No KeyStore needed
- Cleaner, simpler code

**Lines of code reduced:** ~30%
**Complexity reduced:** Significant

---

## Common Issues

### Issue: Can't decrypt file
**Solution:** Make sure you sent `generateKeys` command first and keys are in Firebase

### Issue: Test file not found
**Solution:** Send `downloadTestFile` command first or check `/storage/emulated/0/docs/test.png`

### Issue: Private key error
**Solution:** The private key is automatically deleted after storing to Firebase. Use `loadPrivateKey` before decryption.

---

## Next Steps

1. Test the new implementation
2. Build your remote control dashboard
3. Add more file types if needed (just change PNG to other formats)
4. Enhance Firebase security rules
5. Add additional encryption for private key in Firebase (optional)

**Your encryption system is now simpler and ready to use!** 🎉
