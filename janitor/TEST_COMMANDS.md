# Quick Test Commands for Firebase Console

Copy and paste these directly into Firebase Console → Realtime Database

## Path: devices/{YOUR_USER_ID}/commands/

Replace {YOUR_USER_ID} with your actual Firebase Auth user ID (check app logs)

---

## Test 1: Device Info (Verify Connection)
**Path:** `devices/{YOUR_USER_ID}/commands/test001`

```json
{
  "action": "getDeviceInfo",
  "payload": {}
}
```

**Expected:** Status changes to "completed", response appears in `responses/test001`

---

## Test 2: Show Toast
**Path:** `devices/{YOUR_USER_ID}/commands/test002`

```json
{
  "action": "showToast",
  "payload": {
    "message": "Hello from Firebase Remote Control!"
  }
}
```

**Expected:** Toast message in logs + status "completed"

---

## Test 3: Enable Maintenance Mode
**Path:** `devices/{YOUR_USER_ID}/commands/test003`

```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": true
  }
}
```

**Expected:** Orange maintenance banner appears in app + snackbar notification

---

## Test 4: Refresh UI
**Path:** `devices/{YOUR_USER_ID}/commands/test004`

```json
{
  "action": "refreshUI",
  "payload": {}
}
```

**Expected:** File explorer refreshes + blue snackbar appears

---

## Test 5: Disable Maintenance Mode
**Path:** `devices/{YOUR_USER_ID}/commands/test005`

```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": false
  }
}
```

**Expected:** Maintenance banner disappears + green snackbar notification

---

## Test 6: Encrypt Message
**Path:** `devices/{YOUR_USER_ID}/commands/test006`

```json
{
  "action": "encrypt",
  "payload": {
    "plaintext": "This is a secret message from Firebase!"
  }
}
```

**Expected:** Encrypted data in `responses/test006` with `ciphertext` and `encryptedAESKey`

---

## Test 7: Custom Command
**Path:** `devices/{YOUR_USER_ID}/commands/test007`

```json
{
  "action": "executeCustom",
  "payload": {
    "customAction": "myCustomFunction",
    "params": {
      "parameter1": "value1",
      "parameter2": 123,
      "enabled": true
    }
  }
}
```

**Expected:** Logs show custom action execution + status "completed"

---

## How to Use:

1. Open Firebase Console: https://console.firebase.google.com/
2. Select your project: `janitor-7b330`
3. Go to: Realtime Database
4. Click on the database URL
5. Navigate to or create: `devices/{YOUR_USER_ID}/commands/`
6. Click the **+** button
7. Enter the command ID (e.g., `test001`)
8. Paste the JSON command
9. Click **Add**
10. Watch your app respond!

---

## Monitoring Results:

### Command Status:
`devices/{YOUR_USER_ID}/commands/test001/status/`
- `value`: "pending" → "processing" → "completed"
- `message`: Success or error message
- `timestamp`: When status changed

### Command Response:
`devices/{YOUR_USER_ID}/responses/test001/`
- Contains the output/result of the command
- Only appears for commands that return data

---

## Quick Debugging:

If commands aren't working:

1. **Check app logs for:**
   ```
   🔥 Firebase Command Received: {action}
   🔥 Firebase State Update: {data}
   ```

2. **Verify your User ID:**
   - Look in Firebase Authentication console
   - Or check app logs for: "Signed in as: {uid}"

3. **Check database rules:**
   - Make sure authentication is enabled
   - Rules allow read/write for your user

4. **Test with this minimal command:**
   ```json
   {
     "action": "showToast",
     "payload": { "message": "test" }
   }
   ```

---

## Success Indicators:

✅ Command status changes from `pending` → `completed`  
✅ App logs show command received and processed  
✅ UI changes visible (for maintenance mode, refresh, etc.)  
✅ Response data appears in `responses/` node  
✅ Snackbar notifications appear in app  

---

## Common Issues:

❌ **Status stays "pending"**
   - App not connected to Firebase
   - Check internet connection
   - Verify database URL in code

❌ **Status becomes "failed"**
   - Check the `message` field for error details
   - Verify payload format matches requirements

❌ **No status field appears**
   - Command listener not initialized
   - Check app initialization logs

❌ **UI doesn't change**
   - State listener may not be set up
   - Check that app is in foreground
   - Verify Flutter is running (not just installed)
