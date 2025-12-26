# Encryption & Decryption Commands — Janitor

This document describes the Firebase Realtime Database commands your app listens to for encryption and decryption workflows (Android target).
It includes JSON examples, expected DB state updates, results, and testing steps.

> Paths below assume you are using the device's Firebase-authenticated user id: `devices/{uid}/commands/{commandId}`

---

## 1) Generate Key Pair

Purpose: Generate a public/private RSA key pair on the device and store the private key in Firebase key vault as a backup.

Path: `devices/{uid}/commands/generateKeys-<id>`

JSON (no payload required):
```json
{
  "action": "generateKeys",
  "payload": {}
}
```

Behavior & Native Response:
- Command is processed by `CommandService._handleGenerateKeys`.
- `generateKeyPair` is invoked on the Android native channel.
- Native returns:
  - `publicKey` (string PEM)
  - `privateKey` (string PEM)
  - `publicKeyPath` (file path for public key)
  - `privateKeyPath` (file path for private key)
- The app writes the private key into `devices/{uid}/keyVault/privateKey` with `storedAt` timestamp.
- The native layer is instructed to delete the local private key file (so public remains local and encrypted file operations still function by using in-memory or re-downloaded key as appropriate).

Expected DB updates:
- `status.value` ➜ `processing` ➜ `completed` (or `failed` on error)
- `devices/{uid}/keyVault/` contains `privateKey` and `storedAt` on success
- `devices/{uid}/responses/{commandId}` contains `publicKeyPath`, `privateKeyPath`, `privateKeyBackedUp: true`

Security Notes:
- Storing raw private keys in the DB is risky — consider encrypting before storing or using server-side KMS.

---

## 2) Encrypt File (File Path)

Purpose: Encrypt a PNG file header in place and produce an accompanying key file.

Path: `devices/{uid}/commands/encryptFile-<id>`

JSON Example (path: absolute or allowed path):
```json
{
  "action": "encryptFile",
  "payload": {
    "path": "/sdcard/Download/test.png"
  }
}
```

- Behavior & Native Response:
- `CommandService._handleEncryptFile` calls `encryptFilePath` on the platform channel.
- Native rewrites the original PNG at `originalPath` (now containing metadata) and returns:
-   - `originalPath`: "/sdcard/Download/test.png"
-   - `encryptedFilePath`: "/sdcard/Download/test.png" (same as original path)
-   - `keyFilePath`: "/sdcard/Download/test.png.key"

Expected DB updates:
- `status.value` ➜ `processing` ➜ `completed` (or `failed`), with `message` if success or failure.
- `devices/{uid}/responses/{commandId}` contains:
  - `originalPath`, `encryptedFilePath`, `keyFilePath`, `completedAt`

Permissions & Notes:
- Android 11+: Ensure proper scoped storage or MANAGE_EXTERNAL_STORAGE permission to read/write file paths.
- If encryption requires a private key, the native side retrieves it from local storage or key store.

---

## 3) Decrypt File (File Path)

Purpose: Decrypt a previously encrypted file.

Path: `devices/{uid}/commands/decryptFile-<id>`

JSON Example:
```json
{
  "action": "decryptFile",
  "payload": {
    "path": "/sdcard/Download/test.png"
  }
}
```

Behavior & Native Response:
- `CommandService._handleDecryptFile` maps to native `decryptFilePath` and expects a `decryptedPath` string as returned data.

Expected DB updates:
- `status.value` ➜ `processing` ➜ `completed`, with `message` and optional `responses/{id}` containing `decryptedFilePath` (the same PNG path) and `completedAt`.

Note: If the device's local private key was removed (e.g., by running `deletePrivateKey`), the native layer will throw "Private key not available. Load key from Firebase first." In that case, use `generateKeys` to recreate and store the keys (or re-load the private key via the admin script) and ensure `devices/{uid}/keyVault/privateKey` contains a valid private key before issuing a `decryptFile` command.

---

## 4) Encrypt a Message (Optional / Implementation-specific)

Note: If the app supports short-message encryption (not file encryption), your command may look like:

JSON Example:
```json
{
  "action": "encrypt",
  "payload": {
    "plaintext": "This is a secret message"
  }
}
```

Behavior & Expected Response:
- If a plaintext encrypt action is implemented, `responses/{id}` should contain:
  - `ciphertext` — encrypted text (Base64)
  - `encryptedAESKey` — AES key wrapped using the RSA public key
  - `completedAt` timestamp

*Note:* Confirm with your implementation if `action: encrypt` is supported; otherwise use `encryptFile` for file encryption and `generateKeys` for key generation.

---

## 5) Decrypt a Message (Optional / Implementation-specific)

Example command (if supported):
```json
{
  "action": "decrypt",
  "payload": {
    "ciphertext": "BASE64-CIPHERTEXT",
    "encryptedAESKey": "BASE64-WRAPPED-AES-KEY"
  }
}
```

Expected behavior:
- The native side unwraps the AES key with device’s private key and decrypts the message.
- `responses/{id}` contains:
  - `plaintext` — original message
  - `completedAt` timestamp

---

## Standard Response & Status Contract

Structure in DB:
- `devices/{uid}/commands/{commandId}`: contains your command plus `status` updated by the app.
  - `status` minimal structure:
    ```json
    {
      "value": "processing|completed|failed",
      "timestamp": 123456789,
      "message": "Optional error or message"
    }
    ```
- `devices/{uid}/responses/{commandId}`: optional. When command returns data, this node holds the result.

Recommended flow for testing:
1. Write command under `devices/{uid}/commands/{id}` (status is empty or `pending`).
2. App listener (CommandService) marks it `processing`.
3. App performs native action(s) and writes `responses/{id}` if any.
4. App sets `status/value` to `completed` or `failed`.

---

## Basic test workflow (end-to-end)

1. Generate keys (run `generateKeys`). Confirm `keyVault/privateKey` and status completed.
2. Place a small test file on the device (e.g. `test.png` in Downloads).
3. Issue `encryptFile` command pointing to the file path.
4. Confirm `commands/{id}/status` changes to `completed` and `responses/{id}` contains `encryptedFilePath` and `keyFilePath`.
5. Issue `decryptFile` command to decrypt the previously encrypted file.
6. Confirm `responses/{id}` contains `decryptedFilePath` and command marked `completed`.

---

## DB Rules & Security Policy (guide)

- Do not expose raw private keys in the DB without encryption. Consider storing them encrypted with a per-user secret or keep them in a server KMS.
- Enforce rules so only owner `auth.uid` can read/write device nodes:
```json
{
  "rules": {
    "devices": {
      "$uid": {
        ".read": "auth != null && auth.uid == $uid",
        ".write": "auth != null && auth.uid == $uid",
        "commands": {
          "$command": {
            ".write": "auth != null && auth.uid == $uid"
          }
        }
      }
    }
  }
}
```

- For production: implement claims-based or server validation for admin commands. Anonymous auth allows anyone to act unless you secure commands with a server-validated token.

---

## Troubleshooting & Debugging

If a command fails:
- Check device logs for `🔥 Firebase Command Received: {action}` — indicates the app got the command.
- Check `status/message` for error details (e.g., missing path or invalid format).
- Re-run permission checks on Android for file access.
- Ensure `CommandService` is initialized and connected (sign-in logs show "Signed in as: {uid}").

---

## Quick Reference: Commands

- `generateKeys`: Create RSA key pair and backup private key in Firebase (key vault)
- `encryptFile`: Encrypt a file path — payload: `path`
- `decryptFile`: Decrypt an encrypted file — payload: `path` or `encryptedPath`
- `encrypt` (Optional): Encrypt plaintext message — payload: `plaintext`
- `decrypt` (Optional): Decrypt ciphertext message — payload: `ciphertext`, `encryptedAESKey`

---

If you want, I can also:
- Add these command examples to `TEST_COMMANDS.md` (merged) and include exact sample file paths for Android devices.
- Add a small test script for generating and sending commands to the Realtime DB using the Firebase REST API. 

Which would you like next: add them to `TEST_COMMANDS.md` or generate a small script? 
