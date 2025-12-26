# CommandProcessor.java – Giải thích từng dòng

Mỗi bảng dưới đây hiển thị số dòng, đoạn mã và diễn giải ngắn gọn, dễ hiểu.

## 1. Package & import (dòng 1–8)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 1 | `package com.example.janitor.managers;` | Đặt lớp chung package với FirebaseManager để dùng nội bộ dễ dàng. |
| 2 | *(trống)* | Ngăn cách package và import. |
| 3 | `import android.os.Environment;` | Dùng để lấy thư mục công khai (Downloads). |
| 4 | `import android.util.Log;` | Cho phép ghi log debug/lỗi. |
| 5 | `import java.io.File;` | Đại diện đường dẫn file hệ thống. |
| 6 | `import java.io.FileOutputStream;` | Ghi byte xuống file (lưu public key). |
| 7 | `import java.util.Map;` | Kiểu dữ liệu chung cho payload lệnh. |
| 8 | `import java.util.HashMap;` | Cài đặt cụ thể của Map để tạo payload phản hồi. |

## 2. Định nghĩa lớp & thuộc tính (dòng 10–14)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 10 | `public class CommandProcessor {` | Lớp phụ trách xử lý lệnh nhận từ Firebase. |
| 11 | `    private static final String TAG = "CommandProcessor";` | Tag log thống nhất. |
| 12 | `    private boolean privateKeyLoaded = false;` | Cờ cho biết private key đã nạp vào bộ nhớ native chưa. |
| 13 | `    private FirebaseManager firebaseManager;` | Tham chiếu tới FirebaseManager để đọc/ghi DB. |
| 14 | `    private EncryptionManager encryptionManager;` | Thành phần thực hiện mã hóa/giải mã. |

## 3. Constructor (dòng 16–19)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 16 | `public CommandProcessor(FirebaseManager firebase, EncryptionManager encryption) {` | Constructor nhận dependency thông qua tham số. |
| 17 | `    this.firebaseManager = firebase;` | Lưu FirebaseManager để dùng trong toàn lớp. |
| 18 | `    this.encryptionManager = encryption;` | Lưu EncryptionManager tương tự. |
| 19 | `}` | Kết thúc constructor. |

## 4. handleCommand (dòng 21–51)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 21 | `public void handleCommand(String commandId, Map<String, Object> command) {` | Hàm chính tiếp nhận và chọn handler cho từng lệnh. |
| 22 | `    String action = (String) command.get("action");` | Đọc tên hành động (loại lệnh). |
| 23 | `    @SuppressWarnings("unchecked")` | Bỏ cảnh báo ép kiểu cho payload. |
| 24 | `    Map<String, Object> payload = command.containsKey("payload") ?` | Kiểm tra xem map có khóa "payload" không. |
| 25 | `        (Map<String, Object>) command.get("payload") : new HashMap<>();` | Nếu có thì cast thành Map, ngược lại tạo map rỗng. |
| 26 | *(trống)* | Phân tách đoạn kiểm tra action. |
| 27 | `    if (action == null) {` | Nếu thiếu khóa "action". |
| 28 | `        failCommand(commandId, "Missing action field");` | Báo thất bại cho Firebase. |
| 29 | `        return;` | Không xử lý tiếp. |
| 30 | `    }` | Kết thúc if. |
| 31 | *(trống)* | Tách phần log. |
| 32 | `    Log.d(TAG, "Firebase Command Received: " + action);` | Log loại lệnh vừa nhận. |
| 33 | `    updateCommandStatus(commandId, "processing");` | Cập nhật trạng thái lệnh trên Firebase là đang xử lý. |
| 34 | *(trống)* | Chuẩn bị switch-case. |
| 35 | `    switch (action) {` | Bắt đầu chọn handler theo action. |
| 36 | `        case "generateKeys":` | Nhánh tạo cặp khóa RSA. |
| 37 | `            handleGenerateKeys(commandId, payload);` | Gọi handler tương ứng. |
| 38 | `            break;` | Thoát switch khi xong nhánh. |
| 39 | `        case "encryptFile":` | Nhánh mã hóa file PNG. |
| 40 | `            handleEncryptFile(commandId, payload);` | Gọi handler. |
| 41 | `            break;` | Kết thúc nhánh. |
| 42 | `        case "decryptFile":` | Nhánh giải mã file. |
| 43 | `            handleDecryptFile(commandId, payload);` | Gọi handler. |
| 44 | `            break;` | Kết thúc nhánh. |
| 45 | `        case "loadPrivateKey":` | Nhánh nạp private key từ payload. |
| 46 | `            handleLoadPrivateKey(commandId, payload);` | Gọi handler. |
| 47 | `            break;` | Kết thúc nhánh. |
| 48 | `        default:` | Bất kỳ action nào không hỗ trợ. |
| 49 | `            failCommand(commandId, "Unknown action: " + action);` | Báo thất bại vì lệnh không hợp lệ. |
| 50 | `    }` | Kết thúc switch. |
| 51 | `}` | Kết thúc hàm. |

## 5. handleGenerateKeys (dòng 53–89)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 53 | `private void handleGenerateKeys(String commandId, Map<String, Object> payload) {` | Handler cho lệnh generateKeys. |
| 54 | `    try {` | Bọc toàn bộ trong try/catch. |
| 55 | `        Log.d(TAG, "Generating RSA key pair...");` | Log bước bắt đầu. |
| 56 | `        EncryptionManager.KeyPairResult keyPair = EncryptionManager.generateKeyPair();` | Gọi helper tạo cặp khóa RSA, nhận public/private ở dạng chuỗi. |
| 57 | *(trống)* | Tách sang phần lưu public key. |
| 58 | `        // Save public key to Download folder` | Comment mô tả bước tiếp theo. |
| 59 | `        Log.d(TAG, "Saving public key to Download folder...");` | Log vị trí lưu. |
| 60 | `        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);` | Lấy thư mục Downloads chung của thiết bị. |
| 61 | `        File publicKeyFile = new File(downloadDir, "public_key.pem");` | Tạo đối tượng File trỏ tới file .pem sẽ ghi. |
| 62 | `        try (FileOutputStream fos = new FileOutputStream(publicKeyFile)) {` | Mở stream ghi (try-with-resources để auto đóng). |
| 63 | `            fos.write(keyPair.publicKey.getBytes());` | Ghi dữ liệu public key dạng chuỗi xuống file. |
| 64 | `            fos.flush();` | Đảm bảo đẩy hết byte ra đĩa. |
| 65 | `            Log.d(TAG, "Public key saved to: " + publicKeyFile.getAbsolutePath());` | Log đường dẫn file đã lưu. |
| 66 | `        }` | Kết thúc try-with-resources (tự đóng stream). |
| 67 | *(trống)* | Tách với phần backup private key. |
| 68 | `        Log.d(TAG, "Storing private key in Firebase...");` | Log bước tiếp theo. |
| 69 | `        boolean stored = firebaseManager.storePrivateKeySync(keyPair.privateKey);` | Gửi private key lên Firebase và chờ kết quả. |
| 70 | `        if (!stored) {` | Nếu quá trình lưu thất bại. |
| 71 | `            throw new Exception("Failed to store private key in Firebase");` | Chủ động ném exception để đi vào nhánh catch. |
| 72 | `        }` | Kết thúc if. |
| 73 | *(trống)* | Tách với phần xóa private key cục bộ. |
| 74 | `        Log.d(TAG, "Deleting local private key from memory...");` | Log hành động dọn dẹp. |
| 75 | `        EncryptionManager.deletePrivateKeyFromClient();` | Xóa private key khỏi bộ nhớ/lưu trữ nội bộ, đảm bảo chỉ còn bản backup. |
| 76 | *(trống)* | Chuẩn bị dữ liệu phản hồi. |
| 77 | `        Map<String, Object> extra = new HashMap<>();` | Map chứa thông tin bổ sung gửi về server. |
| 78 | `        extra.put("publicKeyPath", publicKeyFile.getAbsolutePath());` | Ghi đường dẫn file public key. |
| 79 | `        extra.put("privateKeyBackedUp", true);` | Ghi cờ xác nhận đã backup private key. |
| 80 | *(trống)* | Chuẩn bị gọi completeCommand. |
| 81 | `        completeCommand(commandId,` | Bắt đầu gọi hàm hoàn tất kèm message nhiều dòng. |
| 82 | `            "Keys saved: public_key.pem (local at " + publicKeyFile.getAbsolutePath() + "), private_key (Firebase backup)",` | Thông điệp mô tả chi tiết nơi lưu từng khóa. |
| 83 | `            extra);` | Gửi map `extra` đi kèm. |
| 84 | *(trống)* | Kết thúc phần try. |
| 85 | `    } catch (Exception e) {` | Bắt mọi lỗi trong quá trình tạo/lưu khóa. |
| 86 | `        Log.e(TAG, "generateKeys failed: " + e.getMessage());` | Log chi tiết lỗi. |
| 87 | `        failCommand(commandId, "generateKeys failed: " + e.getMessage());` | Đặt trạng thái thất bại lên Firebase. |
| 88 | `    }` | Kết thúc catch. |
| 89 | `}` | Kết thúc handler. |

## 6. handleEncryptFile (dòng 91–109)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 91 | `private void handleEncryptFile(String commandId, Map<String, Object> payload) {` | Handler mã hóa file. |
| 92 | `    try {` | Bọc logic bằng try/catch. |
| 93 | `        String targetPath = (String) payload.get("path");` | Lấy đường dẫn file nguồn từ payload. |
| 94 | `        Log.d(TAG, "Encrypting file: " + targetPath);` | Log file đang xử lý. |
| 95 | *(trống)* | Tách phần gọi EncryptionManager. |
| 96 | `        String encryptedPath = EncryptionManager.encryptPngFile(targetPath);` | Gọi helper, trả về đường dẫn file mã hóa vừa tạo. |
| 97 | *(trống)* | Chuẩn bị map phản hồi. |
| 98 | `        Map<String, Object> extra = new HashMap<>();` | Map chứa thông tin bổ sung. |
| 99 | `        extra.put("originalPath", targetPath);` | Ghi đường dẫn file gốc để server biết. |
| 100 | `        extra.put("encryptedFilePath", encryptedPath);` | Ghi file đầu ra. |
| 101 | `        extra.put("keyFilePath", targetPath + ".key");` | Ghi đường dẫn file key AES sinh kèm. |
| 102 | *(trống)* | Tách trước khi báo hoàn tất. |
| 103 | `        completeCommand(commandId, "File encryption complete", extra);` | Báo thành công và gửi dữ liệu bổ sung. |
| 104 | *(trống)* | Kết thúc try. |
| 105 | `    } catch (Exception e) {` | Bắt lỗi (ví dụ file không tồn tại). |
| 106 | `        Log.e(TAG, "encryptFile failed: " + e.getMessage());` | Log chi tiết lỗi. |
| 107 | `        failCommand(commandId, "encryptFile failed: " + e.getMessage());` | Đánh dấu thất bại và báo message. |
| 108 | `    }` | Kết thúc catch. |
| 109 | `}` | Kết thúc handler. |

## 7. handleDecryptFile (dòng 111–128)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 111 | `private void handleDecryptFile(String commandId, Map<String, Object> payload) {` | Handler giải mã file. |
| 112 | `    try {` | Bọc bằng try/catch. |
| 113 | `        String targetPath = (String) payload.get("path");` | Lấy đường dẫn file mã hóa cần giải. |
| 114 | `        Log.d(TAG, "Decrypting file: " + targetPath);` | Log thông tin file. |
| 115 | *(trống)* | Tách trước khi đảm bảo khóa. |
| 116 | `        ensurePrivateKeyLoaded();` | Đảm bảo private key đã có trong bộ nhớ trước khi giải mã. |
| 117 | `        String decryptedPath = EncryptionManager.decryptPngFile(targetPath);` | Thực hiện giải mã, nhận đường dẫn file giải. |
| 118 | *(trống)* | Chuẩn bị map phản hồi. |
| 119 | `        Map<String, Object> extra = new HashMap<>();` | Map dữ liệu thêm. |
| 120 | `        extra.put("decryptedFilePath", decryptedPath);` | Ghi đường dẫn file giải mã. |
| 121 | *(trống)* | Tách trước khi báo hoàn tất. |
| 122 | `        completeCommand(commandId, "File decryption complete", extra);` | Báo thành công cùng đường dẫn kết quả. |
| 123 | *(trống)* | Kết thúc try. |
| 124 | `    } catch (Exception e) {` | Bắt mọi lỗi (chưa tải private key, file hỏng...). |
| 125 | `        Log.e(TAG, "decryptFile failed: " + e.getMessage());` | Log lỗi chi tiết. |
| 126 | `        failCommand(commandId, "decryptFile failed: " + e.getMessage());` | Đánh dấu thất bại. |
| 127 | `    }` | Kết thúc catch. |
| 128 | `}` | Kết thúc handler. |

## 8. handleLoadPrivateKey (dòng 130–144)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 130 | `private void handleLoadPrivateKey(String commandId, Map<String, Object> payload) {` | Handler cho lệnh tải private key thủ công. |
| 131 | `    try {` | Khối try/catch. |
| 132 | `        String privateKey = (String) payload.get("privateKey");` | Lấy chuỗi private key từ payload. |
| 133 | `        Log.d(TAG, "Loading private key...");` | Log trạng thái. |
| 134 | *(trống)* | Tách phần gọi EncryptionManager. |
| 135 | `        EncryptionManager.loadPrivateKeyFromFirebase(privateKey);` | Nạp khóa vào bộ nhớ native. |
| 136 | `        privateKeyLoaded = true;` | Đánh dấu cờ để tránh tải lại không cần thiết. |
| 137 | *(trống)* | Tách trước khi báo hoàn tất. |
| 138 | `        completeCommand(commandId, "Private key loaded into native layer", null);` | Báo thành công, không cần extra data. |
| 139 | *(trống)* | Kết thúc try. |
| 140 | `    } catch (Exception e) {` | Bắt lỗi (ví dụ payload thiếu). |
| 141 | `        Log.e(TAG, "loadPrivateKey failed: " + e.getMessage());` | Log lý do thất bại. |
| 142 | `        failCommand(commandId, "loadPrivateKey failed: " + e.getMessage());` | Đặt trạng thái thất bại. |
| 143 | `    }` | Kết thúc catch. |
| 144 | `}` | Kết thúc handler. |

## 9. ensurePrivateKeyLoaded (dòng 146–164)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 146 | `private void ensurePrivateKeyLoaded() throws Exception {` | Hàm nội bộ đảm bảo private key đã có trong bộ nhớ; ném exception nếu không. |
| 147 | `    if (privateKeyLoaded) return;` | Nếu cờ đã true thì thoát sớm. |
| 148 | *(trống)* | Tách phần log kiểm tra. |
| 149 | `    Log.d(TAG, "Checking if private key is already loaded...");` | Log quá trình kiểm tra. |
| 150 | `    if (EncryptionManager.isPrivateKeyLoaded()) {` | Hỏi trực tiếp EncryptionManager xem key đã được nạp chưa. |
| 151 | `        privateKeyLoaded = true;` | Đồng bộ cờ nội bộ. |
| 152 | `        return;` | Thoát vì đã có key. |
| 153 | `    }` | Kết thúc if. |
| 154 | *(trống)* | Tách phần tải từ Firebase. |
| 155 | `    Log.d(TAG, "Retrieving private key from Firebase...");` | Log hành động tải key. |
| 156 | `    String privateKey = firebaseManager.getPrivateKey();` | Nhờ FirebaseManager lấy chuỗi key từ keyVault. |
| 157 | `    if (privateKey == null || privateKey.isEmpty()) {` | Nếu không nhận được key hợp lệ. |
| 158 | `        throw new Exception("Private key not found in Firebase keyVault");` | Ném exception để handler ngoài biết và fail lệnh. |
| 159 | `    }` | Kết thúc if. |
| 160 | *(trống)* | Tách phần nạp key. |
| 161 | `    EncryptionManager.loadPrivateKeyFromFirebase(privateKey);` | Nạp key vừa tải vào bộ nhớ native. |
| 162 | `    privateKeyLoaded = true;` | Cập nhật cờ để lần sau không tải lại. |
| 163 | `    Log.d(TAG, "Private key loaded successfully");` | Log thành công. |
| 164 | `}` | Kết thúc hàm. |

## 10. updateCommandStatus (dòng 166–168)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 166 | `private void updateCommandStatus(String commandId, String status) {` | Helper gói `firebaseManager.updateCommandStatus`. |
| 167 | `    firebaseManager.updateCommandStatus(commandId, status, null);` | Gọi FirebaseManager và không gửi message bổ sung. |
| 168 | `}` | Kết thúc helper. |

## 11. completeCommand (dòng 170–172)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 170 | `private void completeCommand(String commandId, String message, Map<String, Object> extra) {` | Helper chuyển tiếp sang FirebaseManager. |
| 171 | `    firebaseManager.completeCommand(commandId, message, extra);` | Uỷ thác công việc cập nhật DB. |
| 172 | `}` | Kết thúc helper. |

## 12. failCommand (dòng 174–176)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 174 | `private void failCommand(String commandId, String message) {` | Helper báo thất bại. |
| 175 | `    firebaseManager.failCommand(commandId, message);` | Uỷ thác cập nhật trạng thái lên Firebase. |
| 176 | `}` | Kết thúc helper. |
