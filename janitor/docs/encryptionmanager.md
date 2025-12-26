# Giải thích `EncryptionManager.java`

`EncryptionManager` hiện chỉ thực hiện hai mục tiêu chính:

1. Quản lý RSA key pair (sinh mới, xóa private key khỏi bộ nhớ, nạp lại từ Firebase khi cần).
2. Mã hóa/giải mã **8 byte đầu tiên (header)** của file PNG tại chỗ, bằng cách ghi đè header đã mã hóa và lưu AES key đã được RSA-wrapped trong file `.key` cạnh file PNG.

## Quản lý RSA key
- `generateKeyPair()` gọi `RSAUtil.generateRSAKeyPair()` để tạo cặp RSA trong Android Keystore và trả về `KeyPairResult` chứa public/private key ở dạng PEM.
- `deletePrivateKeyFromClient()` xóa private key khỏi bộ nhớ `RSAUtil` sau khi sao lưu lên Firebase để tránh lưu trữ cục bộ.
- `loadPrivateKeyFromFirebase(String)` nạp lại private key từ chuỗi (ví dụ: node `keyVault` trong Firebase) để phục vụ việc giải mã header.
- `isPrivateKeyLoaded()` kiểm tra xem private key đã có trong bộ nhớ hay chưa, giúp tránh gọi lại `loadPrivateKey` không cần thiết.

## Mã hóa header PNG
### `encryptPngFile(String pngFilePath)`
1. Kiểm tra file tồn tại và có hậu tố `.png`.
2. Đọc 8 byte đầu tiên vào buffer `header`, phần còn lại giữ trong `ByteArrayOutputStream`.
3. Sinh AES key mới (`AESUtil.generateAESKey()`), mã hóa header bằng `AESUtil.encrypt(byte[], SecretKey)` để được dữ liệu IV + ciphertext raw.
4. Lấy `byte[]` của AES key (`AESUtil.getKeyBytes`), RSA-encrypt (`RSAUtil.encrypt(byte[])`) rồi lưu vào file `pngFilePath + ".key"`.
5. Ghi lại file PNG theo thứ tự: `[độ dài header mã hóa][header mã hóa][phần còn lại ban đầu]` để giữ nguyên kích thước mà chỉ thay header.
6. Trả lại đường dẫn của file đã được ghi đè.

### `decryptPngFile(String pngFilePath)`
1. Đảm bảo file tồn tại và là PNG.
2. Đọc file `.key`, gọi `RSAUtil.decrypt(String)` để lấy lại AES key ban đầu và tạo `SecretKeySpec`.
3. Đọc cấu trúc file đã ghi: đầu tiên là `int` (độ dài header mã hóa), sau đó header, rồi phần còn lại; phần còn lại được nạp vào `ByteArrayOutputStream`.
4. Dùng `AESUtil.decrypt(byte[], SecretKey)` giải mã header, sau đó ghi lại file PNG bằng header gốc + phần còn lại.
5. Trả về đường dẫn file đã được khôi phục.

## Helper I/O
- `readTextFile(File)` và `writeToFile(String, String)` để đọc/ghi AES key (dạng text UTF-8).
- `deleteOriginalFile(String)` xóa một file nếu cần dọn dẹp.

## Tương tác với các lớp khác
- `FirebaseManager` giữ nhiệm vụ lưu/đọc private key và xử lý các command; `EncryptionManager` chỉ cung cấp API mã hóa header và helper RSA/AES.
- `MainActivity` liên kết Flutter với `encryptFile`/`decryptFile` để gọi các phương thức trên qua MethodChannel.

## Ghi chú
Việc lưu AES key là cần thiết vì AES key thay đổi mỗi lần mã hóa header, và `AESUtil.encrypt(byte[], SecretKey)` trả dữ liệu dưới dạng IV + ciphertext raw nên không cần Base64. Nếu cần mở rộng mã hóa sang định dạng khác (ví dụ `.txt`), nên thêm module riêng thay vì đưa lại các phương thức mã hóa chuỗi trước đây.