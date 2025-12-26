# Nhật ký thực tập (Spy4)

- Bắt đầu: **15/09/2025**
- Làm việc: **tất cả các ngày (kể cả cuối tuần/nghỉ lễ)**
- Ghi nhật ký đến: **Task 11**

## Timeline theo task

- Task 1–5: 15/09/2025 → 28/09/2025
- Task 6: 29/09/2025 → 05/10/2025
- Task 7: 06/10/2025 → 26/10/2025  
  - Tuần 1 (06–12/10): thử triển khai nhưng chưa thực hiện được → **bắt đầu gia hạn từ 13/10/2025**
  - Tuần 2–3 (13–26/10): phân tích ứng dụng ghi âm tham chiếu bằng **`apktool`**, **`jadx`** và quan sát runtime bằng **`Frida hooking`** để tìm hướng triển khai khả thi
- Task 8–9: 27/10/2025 → 09/11/2025
- Task 10–11: 10/11/2025 → 23/11/2025

## Nhật ký theo ngày

| Buổi | Ngày | Nội dung thực tập |
|---:|:---:|---|
| 1 | 15/09/2025 | Onboarding dự án, đọc yêu cầu tổng quan & rà soát task 1–11; cài môi trường Flutter/Android, chạy thử project mẫu, kiểm tra cấu trúc repo |
| 2 | 16/09/2025 | Tìm hiểu Android components (`Activity/Service/Receiver/Provider`, `AndroidManifest`); tổng hợp permission SMS/CallLog/Contacts, lập checklist runtime permission |
| 3 | 17/09/2025 | Thiết kế luồng dữ liệu: thu thập → lưu tạm → hiển thị Flutter UI; tạo model dữ liệu & cấu trúc module, thống nhất gọi native (Platform Channel) |
| 4 | 18/09/2025 | Task 1: nghiên cứu đọc SMS (`Telephony.Sms`/`ContentResolver`); implement đọc SMS + xin quyền, trả dữ liệu về Flutter để hiển thị |
| 5 | 19/09/2025 | Task 1: kiểm thử trên thiết bị, xử lý null/format thời gian; hoàn thiện UI danh sách SMS, thêm log/debug, ghi chú kỹ thuật |
| 6 | 20/09/2025 | Task 2: nghiên cứu đọc lịch sử cuộc gọi `CallLog.Calls`; implement đọc call log + xin quyền, mapping kiểu cuộc gọi |
| 7 | 21/09/2025 | Task 2: kiểm thử & fix lỗi quyền/thiết bị, chuẩn hóa hiển thị; tối ưu truy vấn (limit/sort), xử lý ngoại lệ & trạng thái rỗng |
| 8 | 22/09/2025 | Task 3: nghiên cứu danh bạ `ContactsContract`; implement đọc contacts, xử lý permission, trả về Flutter list |
| 9 | 23/09/2025 | Task 3: kiểm thử danh bạ lớn, xử lý trùng/thiếu tên, tối ưu truy vấn; hoàn thiện màn danh bạ + tìm kiếm đơn giản, cập nhật tài liệu |
| 10 | 24/09/2025 | Task 4: nghiên cứu chặn cuộc gọi (giới hạn OS), `CallScreeningService`; POC chặn cuộc gọi/nhận sự kiện, ghi lại hạn chế theo phiên bản |
| 11 | 25/09/2025 | Task 4: implement luồng cấu hình + kiểm thử, xử lý không hỗ trợ; hoàn thiện trạng thái enabled/disabled, tổng hợp kết quả & rủi ro |
| 12 | 26/09/2025 | Task 5: nghiên cứu liệt kê app cài đặt bằng `PackageManager`; implement danh sách app (tên/gói), lọc system/user, trả về Flutter |
| 13 | 27/09/2025 | Task 5: kiểm thử, tối ưu tốc độ load icon/tên; hoàn thiện UI danh sách ứng dụng, chuẩn hóa format |
| 14 | 28/09/2025 | Tích hợp task 1–5: rà soát luồng UI, fix bug nhỏ, refactor tối thiểu; viết tổng kết 2 tuần & kế hoạch task 6 |
| 15 | 29/09/2025 | Task 6: tìm hiểu `AccessibilityService` (lifecycle, event UI); thiết kế luồng “cài đặt ứng dụng” và các màn hệ thống liên quan |
| 16 | 30/09/2025 | Implement skeleton Accessibility Service, cấu hình manifest, xin quyền accessibility; thử nhận event/cây UI, xác định selector (Install/Next/Done) |
| 17 | 01/10/2025 | Implement thao tác tự động (click/scroll) theo kịch bản cài đặt; kiểm thử nhiều trường hợp (khác OEM), thêm timeout/rollback cơ bản |
| 18 | 02/10/2025 | Bổ sung trạng thái tiến trình, log chi tiết, fail-safe khi không tìm thấy nút; tích hợp UI Flutter bật/tắt & hướng dẫn cấp quyền |
| 19 | 03/10/2025 | QA end-to-end (nhận APK → mở installer → hoàn tất), ghi lỗi; fix lỗi ổn định, dọn code, cập nhật ghi chú triển khai |
| 20 | 04/10/2025 | Rà soát bảo mật/UX và quyền; viết báo cáo ngắn task 6, demo nội bộ, nhận feedback |
| 21 | 05/10/2025 | Tổng hợp tuần: checklist hoàn thành, backlog cải tiến; setup kịch bản test âm thanh/cuộc gọi, chuẩn bị task 7 |
| 22 | 06/10/2025 | Task 7 (tuần 1): rà soát mục tiêu và ràng buộc Android 12 về ghi âm cuộc gọi; lập danh sách giả thuyết nguyên nhân không thực hiện được |
| 23 | 07/10/2025 | Task 7 (tuần 1): tái hiện vấn đề trên thiết bị test, thu log/quan sát routing; tổng hợp dấu hiệu bị chặn do framework/permission/policy |
| 24 | 08/10/2025 | Task 7 (tuần 1): so sánh các hướng tiếp cận (mic vs các nguồn software) ở mức khái niệm; xác định điểm nghẽn cần kiểm chứng |
| 25 | 09/10/2025 | Task 7 (tuần 1): rà lại cấu hình audio trong dự án và tài liệu sẵn có; cập nhật ghi chú “chưa đạt” cho hướng triển khai ban đầu |
| 26 | 10/10/2025 | Task 7 (tuần 1): nghiên cứu tài liệu/kinh nghiệm cộng đồng về call recording; ghi nhận rủi ro quyền riêng tư và yêu cầu tuân thủ khi kiểm thử |
| 27 | 11/10/2025 | Task 7 (tuần 1): chốt tiêu chí “thành công” (chất lượng/ổn định/tuân thủ); đề xuất chuyển hướng sang phân tích ứng dụng tham chiếu |
| 28 | 12/10/2025 | Task 7 (tuần 1): tổng kết tuần đầu chưa thực hiện được; trình bày lý do và **đề nghị gia hạn thêm 2 tuần** để dịch ngược/đối chiếu hướng triển khai |
| 29 | 13/10/2025 | **Bắt đầu gia hạn Task 7 (tuần 2/3):** chọn 2–3 ứng dụng ghi âm cuộc gọi tham chiếu để phân tích; thiết lập quy trình trích xuất APK và ghi chú; dùng `apktool`/`jadx` (chỉ phục vụ học tập/đánh giá tương thích trên môi trường được phép) |
| 30 | 14/10/2025 | Phân tích `AndroidManifest`/permission/feature và resource để hiểu cách app xin quyền & khởi tạo thành phần; lập bảng so sánh pattern chung *(`apktool`)* |
| 31 | 15/10/2025 | Đọc luồng code chính (service/receiver/trigger theo trạng thái cuộc gọi); vẽ sơ đồ luồng kích hoạt ghi âm ở mức thiết kế *(`jadx`)* |
| 32 | 16/10/2025 | Xác định các lớp/hàm liên quan Audio/Telephony và điều kiện chạy foreground service; đánh dấu điểm cần xác thực bằng quan sát runtime *(`jadx`)* |
| 33 | 17/10/2025 | Đối chiếu cách app xử lý state cuộc gọi và lifecycle service trên Android 12; tổng hợp bài học áp dụng cho dự án |
| 34 | 18/10/2025 | Rà soát cấu hình format/codec/đường dẫn lưu file của app tham chiếu; ghi chú các điểm ảnh hưởng chất lượng và ổn định |
| 35 | 19/10/2025 | Tổng kết tuần 2: chốt các phát hiện chính từ phân tích tĩnh; chuẩn bị kế hoạch tracing/hooking để xác thực giả thuyết khi app chạy |
| 36 | 20/10/2025 | Thiết lập môi trường quan sát runtime; xác định mục tiêu trace (API audio/telephony ở mức khái niệm) để kiểm chứng chuỗi sự kiện *(`Frida`)* |
| 37 | 21/10/2025 | Thực hiện `Frida hooking` để quan sát các lời gọi API liên quan khi bắt đầu ghi; ghi nhận chuỗi sự kiện/điều kiện kích hoạt (không thu thập dữ liệu nhạy cảm) |
| 38 | 22/10/2025 | Đối chiếu kết quả quan sát runtime với code đã đọc; xác định khác biệt giữa “kỳ vọng” và “thực tế” trong luồng ghi âm *(`jadx` + `Frida`)* |
| 39 | 23/10/2025 | Thử kiểm chứng lại trên nhiều kịch bản cuộc gọi; tổng hợp các trường hợp không hoạt động và giới hạn theo thiết bị/OEM |
| 40 | 24/10/2025 | Tổng hợp “hướng tiếp cận khả thi” ở mức thiết kế (không đi vào chi tiết có thể bị lạm dụng); đề xuất bước tích hợp an toàn cho dự án |
| 41 | 25/10/2025 | Viết báo cáo kỹ thuật: phát hiện chính, điều kiện cần, rủi ro và khuyến nghị; bổ sung checklist tuân thủ quyền riêng tư/pháp luật khi demo/kiểm thử |
| 42 | 26/10/2025 | Tổng kết tuần 3: từ trạng thái bị chặn sang có hướng tiếp cận khả thi nhờ phân tích tĩnh/động; chốt tài liệu bàn giao để chuyển sang task tiếp theo |
| 43 | 27/10/2025 | Task 8: nghiên cứu logcat (thu thập/phạm vi); thiết kế module log: filter tag/level, lưu theo ngày, rotate dung lượng |
| 44 | 28/10/2025 | Implement thu thập logcat (bản 1) và lưu thư mục app; thêm lọc keyword, kiểm thử khả năng truy cập theo phiên bản |
| 45 | 29/10/2025 | Implement liệt kê thư mục/file + metadata (size/mtime); tích hợp UI Flutter xem danh sách file/log, nút export cơ bản |
| 46 | 30/10/2025 | Thêm nén/rotate file log, xử lý file lớn; viết checklist test task 8, fix format/encoding |
| 47 | 31/10/2025 | Hoàn thiện task 8 (chuẩn hóa đường dẫn/phiên log); demo nội bộ, ghi feedback, chuẩn bị task 9 (mã hóa) |
| 48 | 01/11/2025 | Task 9: nghiên cứu RSA & định hướng hybrid AES+RSA; thiết kế key management (public key) & cách lưu (mức cơ bản) |
| 49 | 02/11/2025 | Implement mã hóa file: AES data + RSA bọc key, định nghĩa header; kiểm thử mã hóa/giải mã file nhỏ, xử lý lỗi |
| 50 | 03/11/2025 | Tối ưu mã hóa streaming cho file lớn; viết logic test tối thiểu (tự kiểm), log corner cases |
| 51 | 04/11/2025 | Tích hợp mã hóa vào luồng export/log; kiểm thử end-to-end (tạo log → export → mã hóa → kiểm tra output) |
| 52 | 05/11/2025 | Hoàn thiện UX: trạng thái “đang mã hóa”, progress đơn giản, xử lý hủy; chuẩn hóa mã lỗi trả về Flutter |
| 53 | 06/11/2025 | Hardening: validate key & xử lý key sai định dạng; tối ưu hiệu năng (buffer), đo thời gian mã hóa |
| 54 | 07/11/2025 | Tổng hợp tài liệu task 8–9 (format log + format file mã hóa + hướng dẫn); demo nội bộ, nhận feedback |
| 55 | 08/11/2025 | Fix theo feedback, dọn code, test lại kịch bản chính; chuẩn bị setup Firebase cho task 10–11 |
| 56 | 09/11/2025 | Tổng kết 2 tuần task 8–9, chốt deliverables; tạo checklist tích hợp Firebase (config/rules/nhận lệnh/gửi dữ liệu) |
| 57 | 10/11/2025 | Task 10–11: cấu hình Firebase (FCM/DB/Storage theo định hướng); thêm `google-services`/config Android+Flutter, smoke test |
| 58 | 11/11/2025 | Thiết kế schema dữ liệu gửi lên & payload lệnh; implement lớp client Firebase (bản 1), tách interface dễ test |
| 59 | 12/11/2025 | Kết nối FCM nhận data message, parse command, lưu hàng đợi; kiểm thử foreground/background, thêm log trace |
| 60 | 13/11/2025 | Task 10: implement handler lệnh cơ bản (start/stop capture, export); validate input, xử lý lệnh lỗi, phản hồi trạng thái |
| 61 | 14/11/2025 | Tăng độ tin cậy: retry/idempotency; viết tài liệu command contract (ví dụ payload/mã lỗi) |
| 62 | 15/11/2025 | Task 11: thiết kế luồng gửi dữ liệu (batch/retry/limit); implement upload metadata+file, theo dõi trạng thái |
| 63 | 16/11/2025 | Implement hàng đợi upload nền, retry/backoff; kiểm thử upload nhiều file, xử lý timeout/resume cơ bản |
| 64 | 17/11/2025 | Tích hợp mã hóa (task 9) trước khi upload; kiểm thử end-to-end (nhận lệnh → export → mã hóa → upload) |
| 65 | 18/11/2025 | Rà soát Firebase Rules (mức cơ bản) tránh public write/read; thêm cấu hình môi trường, log an toàn |
| 66 | 19/11/2025 | Regression test toàn bộ task 1–11; fix bug phát sinh, tối ưu UX thông báo lỗi, dọn warning build |
| 67 | 20/11/2025 | Viết báo cáo tổng hợp (tiến độ/kiến trúc/giới hạn theo phiên bản-OEM); chuẩn bị demo cuối (kịch bản/checklist) |
| 68 | 21/11/2025 | Demo nội bộ full flow, ghi feedback cuối; chỉnh sửa theo feedback, ổn định hóa, chốt cấu hình mặc định |
| 69 | 22/11/2025 | Hoàn thiện tài liệu bàn giao (hướng dẫn chạy/cấu hình Firebase/mô tả module); rà soát deliverables, smoke test lần cuối |
| 70 | 23/11/2025 | Tổng kết thực tập (bài học/khó khăn/hướng phát triển); bàn giao repo+tài liệu, chốt nhật ký đến task 11 |
