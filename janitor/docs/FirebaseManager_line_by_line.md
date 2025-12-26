# FirebaseManager.java – Giải thích từng dòng

Bảng ở mỗi mục ghi rõ dòng mã nguồn và giải thích ngắn gọn, dễ hiểu về vai trò của từng dòng.

## 1. Package & import (dòng 1–21)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 1 | `package com.example.janitor.managers;` | Khai báo lớp thuộc package `managers` để các lớp khác truy cập đúng không gian tên. |
| 2 | *(trống)* | Dòng trống giúp tách phần package khỏi import cho dễ đọc. |
| 3 | `import android.util.Log;` | Cho phép ghi log debug/lỗi ra Logcat. |
| 4 | *(trống)* | Phân tách nhóm import Android và Firebase. |
| 5 | `import com.google.android.gms.tasks.Task;` | Kiểu trả về chung cho các thao tác bất đồng bộ của Firebase. |
| 6 | `import com.google.android.gms.tasks.Tasks;` | Cung cấp hàm tiện ích `Tasks.await` để chờ tác vụ hoàn thành. |
| 7 | `import android.content.Context;` | (Hiện chưa dùng) – có thể phục vụ nhu cầu tương lai khi cần context. |
| 8 | `import com.google.firebase.FirebaseApp;` | (Hiện chưa dùng) – có thể dùng nếu cần khởi tạo nhiều app Firebase. |
| 9 | `import com.google.firebase.auth.AuthResult;` | Kiểu kết quả trả về khi đăng nhập Firebase Auth. |
| 10 | `import com.google.firebase.auth.FirebaseAuth;` | SDK xác thực Firebase dùng đăng nhập ẩn danh. |
| 11 | `import com.google.firebase.database.ChildEventListener;` | Interface nhận sự kiện thêm/sửa/xóa nút con trong Realtime Database. |
| 12 | `import com.google.firebase.database.DataSnapshot;` | Đại diện dữ liệu đọc được tại một nút trong database. |
| 13 | `import com.google.firebase.database.DatabaseError;` | Mô tả lỗi khi nghe database. |
| 14 | `import com.google.firebase.database.DatabaseReference;` | Con trỏ đến một vị trí trong Realtime Database. |
| 15 | `import com.google.firebase.database.FirebaseDatabase;` | SDK Realtime Database chính. |
| 16 | `import com.google.firebase.database.ServerValue;` | Cung cấp giá trị đặc biệt như `ServerValue.TIMESTAMP`. |
| 17 | `import com.google.firebase.database.ValueEventListener;` | (Hiện chưa dùng) – listener khi muốn nghe toàn bộ giá trị nút. |
| 18 | *(trống)* | Tách phần import Firebase và import chuẩn Java. |
| 19 | `import java.util.HashMap;` | Cấu trúc Map dùng để gửi dữ liệu dạng key/value lên Firebase. |
| 20 | `import java.util.Map;` | Interface Map tổng quát, dùng cho chữ ký phương thức. |
| 21 | `import java.util.concurrent.ExecutionException;` | (Hiện chưa dùng) – thường dùng khi `Tasks.await` ném ngoại lệ. |

## 2. Định nghĩa lớp & thuộc tính (dòng 23–33)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 23 | `public class FirebaseManager {` | Mở định nghĩa lớp quản lý toàn bộ thao tác Firebase phía native. |
| 24 | `private static final String TAG = "FirebaseManager";` | Tên tag dùng thống nhất khi ghi log. |
| 25 | `private static FirebaseManager instance;` | Biến giữ singleton duy nhất của lớp. |
| 26 | *(trống)* | Tách nhóm biến static và biến thành viên. |
| 27 | `private FirebaseAuth auth;` | Giữ instance FirebaseAuth dùng lại. |
| 28 | `private FirebaseDatabase database;` | Giữ instance Realtime Database. |
| 29 | `private DatabaseReference deviceRef;` | Con trỏ tới nút `devices/<uid>` hiện tại. |
| 30 | `private ChildEventListener commandListener;` | Listener để nghe danh sách lệnh. |
| 31 | `private CommandProcessor commandProcessor;` | Thành phần xử lý lệnh native. |
| 32 | `private String currentUid;` | Lưu UID đã đăng nhập để tránh tạo lại reference. |
| 33 | *(trống)* | Ngăn cách trước constructor. |

## 3. Constructor (dòng 34–38)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 34 | `private FirebaseManager() {` | Constructor private để đảm bảo singleton. |
| 35 | `    auth = FirebaseAuth.getInstance();` | Lấy instance FirebaseAuth mặc định của app. |
| 36 | `    database = FirebaseDatabase.getInstance("https://janitor-7b330-default-rtdb.asia-southeast1.firebasedatabase.app");` | Trỏ database tới URL cụ thể (thay vì cấu hình mặc định). |
| 37 | `    commandProcessor = new CommandProcessor(this, new EncryptionManager());` | Tạo bộ xử lý lệnh, truyền `FirebaseManager` hiện tại và một `EncryptionManager` mới. |
| 38 | `}` | Kết thúc constructor. |

## 4. Singleton accessor (dòng 40–45)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 40 | `public static synchronized FirebaseManager getInstance() {` | Phương thức truy cập duy nhất, có `synchronized` để thread-safe. |
| 41 | `    if (instance == null) {` | Nếu chưa có instance, tạo mới. |
| 42 | `        instance = new FirebaseManager();` | Khởi tạo đối tượng lần đầu. |
| 43 | `    }` | Kết thúc điều kiện. |
| 44 | `    return instance;` | Trả instance dùng chung. |
| 45 | `}` | Kết thúc phương thức. |

## 5. Callback khởi tạo (dòng 47–50)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 47 | `public interface InitCallback {` | Định nghĩa giao diện callback không đồng bộ. |
| 48 | `    void onSuccess();` | Hàm được gọi khi khởi tạo Firebase thành công. |
| 49 | `    void onFailure(String error);` | Hàm được gọi khi có lỗi, truyền thông báo. |
| 50 | `}` | Kết thúc interface. |

## 6. initializeAsync (dòng 52–83)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 52 | `public void initializeAsync(InitCallback callback) {` | Hàm public khởi tạo Firebase không chặn UI. |
| 53 | `    new Thread(() -> {` | Tạo thread nền để thao tác mạng. |
| 54 | `        try {` | Bắt đầu khối try/catch cho toàn bộ logic. |
| 55 | `            // Sign in anonymously if not already signed in` | Comment mô tả bước đăng nhập ẩn danh. |
| 56 | `            if (auth.getCurrentUser() == null) {` | Kiểm tra xem đã có người dùng chưa. |
| 57 | `                Task<AuthResult> signInTask = auth.signInAnonymously();` | Gửi yêu cầu đăng nhập ẩn danh. |
| 58 | `                Tasks.await(signInTask);` | Chờ tác vụ hoàn thành ngay trên thread nền. |
| 59 | `                Log.d(TAG, "Anonymous sign in successful");` | Ghi log khi đăng nhập OK. |
| 60 | `            }` | Kết thúc điều kiện đăng nhập. |
| 61 | *(trống)* | Tách phần đăng nhập và cấu hình reference. |
| 62 | `            currentUid = auth.getCurrentUser().getUid();` | Lấy UID hiện tại và lưu lại. |
| 63 | `            deviceRef = database.getReference("devices/" + currentUid);` | Tạo reference tới nút thiết bị tương ứng UID. |
| 64 | *(trống)* | Tách trước phần metadata. |
| 65 | `            // Set metadata` | Comment mô tả phần kế tiếp. |
| 66 | `            Map<String, Object> metadata = new HashMap<>();` | Tạo map tạm chứa thông tin thiết bị. |
| 67 | `            metadata.put("lastSeen", ServerValue.TIMESTAMP);` | Ghi timestamp do server tạo. |
| 68 | `            metadata.put("platform", "android");` | Đánh dấu nền tảng thiết bị. |
| 69 | `            deviceRef.child("metadata").updateChildren(metadata);` | Gửi metadata lên đường dẫn `devices/<uid>/metadata`. |
| 70 | *(trống)* | Tách với phần log/callback. |
| 71 | `            Log.d(TAG, "Firebase initialized successfully, UID: " + currentUid);` | Log xác nhận khởi tạo thành công. |
| 72 | `            if (callback != null) {` | Nếu caller truyền callback. |
| 73 | `                callback.onSuccess();` | Báo thành công cho caller. |
| 74 | `            }` | Kết thúc if callback. |
| 75 | `        } catch (Exception e) {` | Bắt mọi ngoại lệ trong quá trình khởi tạo. |
| 76 | `            Log.e(TAG, "Failed to initialize Firebase: " + e.getMessage());` | Log lỗi thân thiện. |
| 77 | `            e.printStackTrace();` | In stack trace giúp debug sâu. |
| 78 | `            if (callback != null) {` | Nếu có callback. |
| 79 | `                callback.onFailure(e.getMessage());` | Báo lỗi cho tầng gọi. |
| 80 | `            }` | Kết thúc if callback trong phần lỗi. |
| 81 | `        }` | Kết thúc khối try/catch. |
| 82 | `    }).start();` | Khởi chạy thread nền đã khai báo. |
| 83 | `}` | Kết thúc hàm. |

## 7. ensureInitializedSync (dòng 85–110)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 85 | `private boolean ensureInitializedSync() {` | Hàm nội bộ đảm bảo Firebase sẵn sàng đồng bộ. |
| 86 | `    try {` | Bọc toàn bộ trong try/catch. |
| 87 | `        if (auth.getCurrentUser() == null) {` | Nếu chưa đăng nhập. |
| 88 | `            Tasks.await(auth.signInAnonymously());` | Gửi yêu cầu đăng nhập ẩn danh và chờ hoàn tất. |
| 89 | `            Log.d(TAG, "Anonymous sign in successful (sync)");` | Log thành công cho nhánh đồng bộ. |
| 90 | `        }` | Kết thúc kiểm tra. |
| 91 | *(trống)* | Tách logic lấy UID. |
| 92 | `        String uid = auth.getCurrentUser().getUid();` | Lấy UID mới nhất. |
| 93 | `        if (deviceRef == null || !uid.equals(currentUid)) {` | Nếu chưa từng khởi tạo reference hoặc UID thay đổi. |
| 94 | `            currentUid = uid;` | Cập nhật UID lưu trữ. |
| 95 | `            deviceRef = database.getReference("devices/" + currentUid);` | Tạo reference mới tương ứng UID. |
| 96 | `            Log.d(TAG, "Device reference refreshed for UID: " + currentUid);` | Log việc refresh. |
| 97 | `        }` | Kết thúc if. |
| 98 | *(trống)* | Tách với phần metadata. |
| 99 | `        Map<String, Object> metadata = new HashMap<>();` | Chuẩn bị metadata như hàm async. |
| 100 | `        metadata.put("lastSeen", ServerValue.TIMESTAMP);` | Ghi thời điểm truy cập. |
| 101 | `        metadata.put("platform", "android");` | Ghi nền tảng. |
| 102 | `        deviceRef.child("metadata").updateChildren(metadata);` | Cập nhật metadata lên server. |
| 103 | *(trống)* | Tách khối log/return. |
| 104 | `        Log.d(TAG, "Firebase initialized successfully (sync), UID: " + currentUid);` | Log khi mọi thứ ổn. |
| 105 | `        return true;` | Báo thành công. |
| 106 | `    } catch (Exception e) {` | Bắt lỗi (đăng nhập, ghi dữ liệu...). |
| 107 | `        Log.e(TAG, "Failed to initialize Firebase synchronously: " + e.getMessage(), e);` | Log lỗi kèm stack trace. |
| 108 | `        return false;` | Báo thất bại cho caller. |
| 109 | `    }` | Kết thúc try/catch. |
| 110 | `}` | Kết thúc hàm. |

## 8. setCommandListener (dòng 112–157)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 112 | `// Setup listener for incoming commands from Firebase` | Comment mô tả mục đích hàm kế tiếp. |
| 113 | `public void setCommandListener(CommandListener listener) {` | Hàm public cho phép MainActivity đăng ký callback nhận lệnh. |
| 114 | `    // Remove existing listener if any` | Comment giải thích bước đầu. |
| 115 | `    if (commandListener != null) {` | Nếu đã có listener đang hoạt động. |
| 116 | `        deviceRef.child("commands").removeEventListener(commandListener);` | Gỡ listener cũ khỏi database để tránh nhân đôi sự kiện. |
| 117 | `    }` | Kết thúc if. |
| 118 | *(trống)* | Tách với phần định nghĩa listener mới. |
| 119 | `    // Create new listener for command events` | Comment cho phần listener mới. |
| 120 | `    commandListener = new ChildEventListener() {` | Khởi tạo ẩn danh `ChildEventListener`. |
| 121 | `        @Override` | Ghi đè phương thức callback Firebase. |
| 122 | `        public void onChildAdded(DataSnapshot snapshot, String previousChildName) {` | Xử lý khi có lệnh mới. |
| 123 | `            String commandId = snapshot.getKey();` | Lấy khóa nút (ID lệnh). |
| 124 | `            Object value = snapshot.getValue();` | Đọc nội dung lệnh dạng Object. |
| 125 | *(trống)* | Tách phần kiểm tra kiểu dữ liệu. |
| 126 | `            if (commandId != null && value instanceof Map) {` | Chỉ xử lý khi ID hợp lệ và dữ liệu là Map. |
| 127 | `                @SuppressWarnings("unchecked")` | Chỉ thị trình biên dịch bỏ cảnh báo cast. |
| 128 | `                Map<String, Object> command = (Map<String, Object>) value;` | Ép kiểu về Map để dùng. |
| 129 | *(trống)* | Tách giữa 2 bước xử lý. |
| 130 | `                // 1. Notify Flutter (via the listener passed from MainActivity)` | Comment: bước báo cho Flutter. |
| 131 | `                if (listener != null) {` | Kiểm tra callback bên Flutter có tồn tại. |
| 132 | `                    listener.onCommandReceived(commandId, command);` | Gửi dữ liệu lệnh lên Flutter. |
| 133 | `                }` | Kết thúc if. |
| 134 | *(trống)* | Chuẩn bị bước 2. |
| 135 | `                // 2. Process Natively` | Comment mô tả bước native. |
| 136 | `                commandProcessor.handleCommand(commandId, command);` | Giao lệnh cho `CommandProcessor`. |
| 137 | `            }` | Kết thúc if kiểu dữ liệu. |
| 138 | `        }` | Kết thúc `onChildAdded`. |
| 139 | *(trống)* | Tách các callback khác. |
| 140 | `        @Override` | Bắt đầu override callback tiếp theo. |
| 141 | `        public void onChildChanged(DataSnapshot snapshot, String previousChildName) {}` | Callback rỗng vì chưa cần xử lý khi lệnh đổi nội dung. |
| 142 | *(trống)* | Tách. |
| 143 | `        @Override` | Bắt đầu callback mới. |
| 144 | `        public void onChildRemoved(DataSnapshot snapshot) {}` | Callback rỗng khi lệnh bị xóa. |
| 145 | *(trống)* | Tách. |
| 146 | `        @Override` | Callback mới. |
| 147 | `        public void onChildMoved(DataSnapshot snapshot, String previousChildName) {}` | Callback rỗng khi Firebase thay đổi vị trí nút. |
| 148 | *(trống)* | Tách. |
| 149 | `        @Override` | Callback onCancelled. |
| 150 | `        public void onCancelled(DatabaseError error) {` | Gọi khi listener bị hủy vì lỗi. |
| 151 | `            Log.e(TAG, "Command listener cancelled: " + error.getMessage());` | Log nguyên nhân hủy. |
| 152 | `        }` | Kết thúc `onCancelled`. |
| 153 | `    };` | Kết thúc lớp ẩn danh. |
| 154 | *(trống)* | Tách phần đăng ký listener. |
| 155 | `    // Start listening for commands` | Comment mô tả bước cuối. |
| 156 | `    deviceRef.child("commands").addChildEventListener(commandListener);` | Đăng ký listener mới với đường dẫn `commands`. |
| 157 | `}` | Kết thúc hàm. |

## 9. updateCommandStatus (dòng 159–175)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 159 | `public void updateCommandStatus(String commandId, String status, String message) {` | Hàm chung cập nhật trạng thái lệnh. |
| 160 | `    try {` | Bắt đầu khối bảo vệ lỗi. |
| 161 | `        Map<String, Object> statusUpdate = new HashMap<>();` | Tạo map dữ liệu trạng thái. |
| 162 | `        statusUpdate.put("value", status);` | Ghi giá trị trạng thái hiện tại. |
| 163 | `        statusUpdate.put("timestamp", ServerValue.TIMESTAMP);` | Ghi timestamp từ server. |
| 164 | `        if (message != null) {` | Nếu caller có truyền thông báo. |
| 165 | `            statusUpdate.put("message", message);` | Ghi message vào map. |
| 166 | `        }` | Kết thúc if. |
| 167 | `        if (deviceRef == null && !ensureInitializedSync()) {` | Nếu chưa có reference và việc tự khởi tạo lại thất bại. |
| 168 | `            Log.e(TAG, "Cannot update command status because Firebase is not initialized");` | Log lỗi và bỏ qua. |
| 169 | `            return;` | Thoát hàm. |
| 170 | `        }` | Kết thúc điều kiện. |
| 171 | `        deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);` | Ghi map trạng thái vào vị trí tương ứng trong database. |
| 172 | `    } catch (Exception e) {` | Bắt lỗi khi cập nhật. |
| 173 | `        Log.e(TAG, "Failed to update command status: " + e.getMessage());` | Log thông báo lỗi. |
| 174 | `    }` | Kết thúc catch. |
| 175 | `}` | Kết thúc hàm. |

## 10. completeCommand (dòng 177–197)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 177 | `public void completeCommand(String commandId, String message, Map<String, Object> extra) {` | Hàm tiện ích đánh dấu lệnh hoàn tất và lưu phản hồi. |
| 178 | `    try {` | Khối try/catch. |
| 179 | `        // Update status` | Comment mô tả bước đầu. |
| 180 | `        Map<String, Object> statusUpdate = new HashMap<>();` | Map chứa trạng thái hoàn tất. |
| 181 | `        statusUpdate.put("value", "completed");` | Đặt giá trị trạng thái. |
| 182 | `        statusUpdate.put("timestamp", ServerValue.TIMESTAMP);` | Gắn thời gian hoàn tất. |
| 183 | `        statusUpdate.put("message", message);` | Ghi mô tả kết quả. |
| 184 | `        if (deviceRef == null && !ensureInitializedSync()) {` | Đảm bảo đã có reference hợp lệ. |
| 185 | `            Log.e(TAG, "Cannot complete command because Firebase is not initialized");` | Log nếu không thể thao tác. |
| 186 | `            return;` | Thoát hàm khi lỗi. |
| 187 | `        }` | Kết thúc kiểm tra. |
| 188 | `        deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);` | Ghi trạng thái hoàn tất. |
| 189 | *(trống)* | Tách với phần ghi phản hồi. |
| 190 | `        // Store response if extra data provided` | Comment mô tả bước kế tiếp. |
| 191 | `        if (extra != null && !extra.isEmpty()) {` | Nếu caller truyền dữ liệu bổ sung. |
| 192 | `            deviceRef.child("responses/" + commandId).setValue(extra);` | Ghi `extra` vào `responses/<id>`. |
| 193 | `        }` | Kết thúc if. |
| 194 | `    } catch (Exception e) {` | Bắt mọi lỗi. |
| 195 | `        Log.e(TAG, "Failed to complete command: " + e.getMessage());` | Log chi tiết lỗi. |
| 196 | `    }` | Kết thúc catch. |
| 197 | `}` | Kết thúc hàm. |

## 11. failCommand (dòng 199–213)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 199 | `public void failCommand(String commandId, String message) {` | Hàm đánh dấu lệnh thất bại. |
| 200 | `    try {` | Khối try/catch. |
| 201 | `        Map<String, Object> statusUpdate = new HashMap<>();` | Map dữ liệu trạng thái. |
| 202 | `        statusUpdate.put("value", "failed");` | Đặt trạng thái thất bại. |
| 203 | `        statusUpdate.put("timestamp", ServerValue.TIMESTAMP);` | Lưu thời gian thất bại. |
| 204 | `        statusUpdate.put("message", message);` | Ghi thông báo lỗi. |
| 205 | `        if (deviceRef == null && !ensureInitializedSync()) {` | Đảm bảo reference hợp lệ. |
| 206 | `            Log.e(TAG, "Cannot fail command because Firebase is not initialized");` | Log nếu không thể thao tác. |
| 207 | `            return;` | Thoát khi lỗi. |
| 208 | `        }` | Kết thúc if. |
| 209 | `        deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);` | Ghi trạng thái thất bại lên database. |
| 210 | `    } catch (Exception e) {` | Bắt lỗi chung. |
| 211 | `        Log.e(TAG, "Failed to fail command: " + e.getMessage());` | Log thông tin lỗi. |
| 212 | `    }` | Kết thúc catch. |
| 213 | `}` | Kết thúc hàm. |

## 12. storePrivateKey (dòng 215–230)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 215 | `public void storePrivateKey(String privateKey) {` | Hàm lưu private key lên Firebase (không chờ). |
| 216 | `    try {` | Khối try/catch. |
| 217 | `        Map<String, Object> keyData = new HashMap<>();` | Map chứa dữ liệu khóa. |
| 218 | `        keyData.put("privateKey", privateKey);` | Ghi giá trị khóa. |
| 219 | `        keyData.put("storedAt", ServerValue.TIMESTAMP);` | Lưu thời gian backup. |
| 220 | `        keyData.put("note", "Private key stored in Firebase backup, local files: public_key.pem (kept), private_key.pem (deleted)");` | Ghi chú mô tả nơi lưu file liên quan. |
| 221 | `        if (deviceRef == null && !ensureInitializedSync()) {` | Đảm bảo đã có reference. |
| 222 | `            Log.e(TAG, "Cannot store private key because Firebase is not initialized");` | Log lỗi nếu chưa sẵn sàng. |
| 223 | `            return;` | Thoát hàm. |
| 224 | `        }` | Kết thúc kiểm tra. |
| 225 | `        deviceRef.child("keyVault").setValue(keyData);` | Ghi map dữ liệu vào nút `keyVault`. |
| 226 | `        Log.d(TAG, "Private key stored in Firebase");` | Log thành công. |
| 227 | `    } catch (Exception e) {` | Bắt lỗi nếu ghi thất bại. |
| 228 | `        Log.e(TAG, "Failed to store private key: " + e.getMessage());` | Log nguyên nhân. |
| 229 | `    }` | Kết thúc catch. |
| 230 | `}` | Kết thúc hàm. |

## 13. storePrivateKeySync (dòng 232–250)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 232 | `public boolean storePrivateKeySync(String privateKey) {` | Phiên bản đồng bộ trả về true/false. |
| 233 | `    try {` | Khối try/catch. |
| 234 | `        if (deviceRef == null && !ensureInitializedSync()) {` | Đảm bảo reference trước khi ghi. |
| 235 | `            Log.e(TAG, "deviceRef is null - Firebase not initialized even after sync init");` | Log lỗi khi vẫn null. |
| 236 | `            return false;` | Trả về thất bại. |
| 237 | `        }` | Kết thúc if. |
| 238 | `        Map<String, Object> keyData = new HashMap<>();` | Tạo map dữ liệu. |
| 239 | `        keyData.put("privateKey", privateKey);` | Ghi khóa. |
| 240 | `        keyData.put("storedAt", ServerValue.TIMESTAMP);` | Lưu thời gian. |
| 241 | `        keyData.put("note", "Private key stored in Firebase backup, public_key.pem kept locally");` | Ghi chú ngắn hơn cho phiên bản đồng bộ. |
| 242 | `        Task<Void> task = deviceRef.child("keyVault").setValue(keyData);` | Gọi setValue trả về Task để chờ. |
| 243 | `        Tasks.await(task);` | Chờ thao tác ghi hoàn thành. |
| 244 | `        Log.d(TAG, "Private key stored in Firebase (sync)");` | Log thành công. |
| 245 | `        return true;` | Báo thành công. |
| 246 | `    } catch (Exception e) {` | Bắt lỗi (bao gồm Interrupted/Execution). |
| 247 | `        Log.e(TAG, "Failed to store private key (sync): " + e.getMessage(), e);` | Log lỗi kèm stack trace. |
| 248 | `        e.printStackTrace();` | In stack trace (phòng trường hợp log bị lọc). |
| 249 | `        return false;` | Báo thất bại cho caller. |
| 250 | `    }` | Kết thúc catch. |

## 14. getPrivateKey (dòng 253–275)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 253 | `public String getPrivateKey() {` | Hàm đọc private key backup. |
| 254 | `    try {` | Khối try/catch. |
| 255 | `        if (deviceRef == null) {` | Nếu chưa có reference. |
| 256 | `            Log.e(TAG, "deviceRef is null - Firebase not initialized, cannot get private key");` | Log lý do không thể đọc. |
| 257 | `            return null;` | Thoát với kết quả null. |
| 258 | `        }` | Kết thúc if. |
| 259 | `        Log.d(TAG, "Retrieving private key from Firebase keyVault...");` | Log bước đọc dữ liệu. |
| 260 | `        Task<DataSnapshot> task = deviceRef.child("keyVault/privateKey").get();` | Tạo Task đọc giá trị `privateKey`. |
| 261 | `        Tasks.await(task);` | Chờ dữ liệu trả về. |
| 262 | `        DataSnapshot snapshot = task.getResult();` | Lấy snapshot kết quả. |
| 263 | `        if (snapshot.exists()) {` | Nếu nút có dữ liệu. |
| 264 | `            String key = snapshot.getValue(String.class);` | Convert về chuỗi. |
| 265 | `            Log.d(TAG, "Private key retrieved successfully, length: " + (key != null ? key.length() : 0));` | Log độ dài chuỗi để kiểm tra. |
| 266 | `            return key;` | Trả về khóa đọc được. |
| 267 | `        } else {` | Nếu snapshot trống. |
| 268 | `            Log.e(TAG, "Private key not found in keyVault - snapshot does not exist");` | Log cảnh báo không tìm thấy. |
| 269 | `        }` | Kết thúc if exists. |
| 270 | `    } catch (Exception e) {` | Bắt lỗi đọc dữ liệu. |
| 271 | `        Log.e(TAG, "Failed to get private key: " + e.getMessage());` | Log lỗi. |
| 272 | `        e.printStackTrace();` | In stacktrace. |
| 273 | `    }` | Kết thúc catch. |
| 274 | `    return null;` | Trả về null nếu gặp bất kỳ lỗi/lý do nào. |
| 275 | `}` | Kết thúc hàm. |

## 15. Getter UID & dispose (dòng 277–286)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 277 | `public String getCurrentUid() {` | Bắt đầu getter UID. |
| 278 | `    return currentUid;` | Trả về UID đang lưu. |
| 279 | `}` | Kết thúc getter. |
| 280 | *(trống)* | Tách trước hàm dispose. |
| 281 | `public void dispose() {` | Hàm dọn dẹp listener khi không còn dùng. |
| 282 | `    if (commandListener != null) {` | Chỉ gỡ khi listener tồn tại. |
| 283 | `        deviceRef.child("commands").removeEventListener(commandListener);` | Gỡ listener khỏi Firebase. |
| 284 | `        commandListener = null;` | Giải phóng tham chiếu để GC thu gom. |
| 285 | `    }` | Kết thúc if. |
| 286 | `}` | Kết thúc hàm. |

## 16. CommandListener interface (dòng 288–290)
| Dòng | Mã | Giải thích |
| --- | --- | --- |
| 288 | `public interface CommandListener {` | Interface để Flutter truyền callback vào. |
| 289 | `    void onCommandReceived(String commandId, Map<String, Object> command);` | Hàm duy nhất nhận ID cùng nội dung lệnh. |
| 290 | `}` | Kết thúc interface. |
