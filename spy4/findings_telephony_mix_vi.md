## Tóm tắt ngắn

Trong các file dump và log bạn cung cấp, có bằng chứng rõ ràng rằng hệ thống (AudioPolicy / HAL) đã chèn đường dẫn "telephony RX" (downlink) vào đường ghi âm (input patch) trong khi ứng dụng mở 1 luồng ghi duy nhất. Kết quả: file ghi chứa cả hai phía (near/uplink và far/downlink) mặc dù không có hai luồng AudioRecord đồng thời do ứng dụng mở.

## Các bằng chứng chính (trích từ dumps)
- Phone state: AUDIO_MODE_IN_CALL
  - Nguồn: `audio_policy_live.txt`
  - Ý nghĩa: thiết bị đang ở trạng thái cuộc gọi, nên hệ thống có thể kích hoạt các luồng/patch liên quan đến telephony.

- Audio source: 6 (AUDIO_SOURCE_VOICE_RECOGNITION)
  - Nguồn: `audio_flinger_live.txt`
  - Ý nghĩa: ứng dụng đã mở một nguồn ghi (một client duy nhất) chứ không phải hai luồng độc lập.

- CFG_EVENT_CREATE_AUDIO_PATCH: ... new device 0x80000040 (AUDIO_DEVICE_IN_TELEPHONY_RX)
  - Nguồn: `audio_flinger_live.txt` (ví dụ: 11-10 03:12:27.421 CFG_EVENT_CREATE_AUDIO_PATCH)
  - Ý nghĩa: hệ thống tạo một "audio patch" đưa luồng Telephony Rx (downlink) vào đường input — tức là đẩy audio phát từ mạng (far-side) vào đường thu.

- Các dòng input/patch chuyển đổi trong AudioFlinger
  - Nguồn: `audio_flinger_live.txt` (Ví dụ: CFG_EVENT_CREATE_AUDIO_PATCH / CFG_EVENT_RELEASE_AUDIO_PATCH, AT::add / AT::remove cho device AUDIO_DEVICE_IN_TELEPHONY_RX và AUDIO_DEVICE_IN_BUILTIN_MIC)
  - Ý nghĩa: trong cùng khoảng thời gian ghi, input device đã được chuyển sang TELEPHONY_RX rồi trả về → đây là hành vi tạo ra file có cả hai phía.

- MultiRecordManager / Reroute module có mặt
  - Nguồn: `audio_flinger_live.txt` (phần `<MultiRecordManager>`, `Reroute submix audio module`)
  - Ý nghĩa: hệ thống có các thành phần vendor để reroute/mix playback vào capture hoặc tạo submix — hỗ trợ kịch bản kết hợp downlink vào input.

## Giải thích kỹ thuật (ngắn gọn, dễ hiểu)
1. Ứng dụng gọi API ghi âm (MediaRecorder / AudioRecord) và chỉ mở một luồng ghi (audio source 6 trong dump).
2. Hệ thống đang ở chế độ cuộc gọi (AUDIO_MODE_IN_CALL). Để phục vụ tính năng ghi cuộc gọi hoặc các yêu cầu telephony, AudioPolicy/HAL có thể tạo một "audio patch": một kết nối nội bộ giữa nguồn downlink (telephony RX) và đường input.
3. Khi patch này được tạo, dữ liệu downlink (âm thanh remote) được trộn hoặc chuyển tiếp vào đường ghi — do vậy luồng ghi ứng dụng nhận được tín hiệu đã có cả far-side và near-side.
4. Vì chỉ có một luồng AudioRecord đang hoạt động (ứng dụng), không có hai luồng record đồng thời; thay vào đó, hệ thống đã *cung cấp* cho luồng đó một tín hiệu đã chứa cả hai phía.

## Trích dẫn bằng chứng (dạng nguyên dòng để tiện kiểm tra)
- Từ `audio_policy_live.txt`:
  - `Phone state: AUDIO_MODE_IN_CALL`

- Từ `audio_flinger_live.txt` (ví dụ đã xuất/quan sát):
  - `Audio source: 6 (AUDIO_SOURCE_VOICE_RECOGNITION)`
  - `11-10 03:12:27.421 CFG_EVENT_CREATE_AUDIO_PATCH: old device 0x0 (Unknown values) new device 0x80000004 (AUDIO_DEVICE_IN_BUILTIN_MIC)`
  - `11-10 03:12:27.421 CFG_EVENT_CREATE_AUDIO_PATCH: ... new device 0x80000040 (AUDIO_DEVICE_IN_TELEPHONY_RX)`
  - `11-10 03:12:38.177 CFG_EVENT_RELEASE_AUDIO_PATCH: old device 0x80000004 (AUDIO_DEVICE_IN_BUILTIN_MIC) new device 0x0 (Unknown values)`
  - Các dòng `AT::add` / `AT::remove` và `removeTrack_l` tương ứng với luồng input và các chuyển đổi patch.

> Lưu ý: các timestamp trên là ví dụ trích từ dump của bạn; file dump đầy đủ có thêm nhiều dòng liên quan — tôi để nguyên các dòng mẫu để bạn kiểm chứng.

## Kiểm tra / Thử nghiệm đã làm hoặc nên làm để xác nhận thêm
1. Kiểm tra nhanh bằng tai (acoustic bleed):
   - Kết nối tai nghe có dây hoặc Bluetooth (hoặc bật chế độ không phát loa ngoài) và chạy lại kịch bản ghi. Nếu far-side biến mất khi dùng tai nghe, có thể một phần là do âm thanh phát loa bị thu vào mic (acoustic bleed). Nếu far-side vẫn hiện, thì hệ thống đang mix nội bộ.

2. Dùng dumpsys khi tái hiện (nên làm để có bằng chứng thời gian chính xác):
   - Trước khi bắt đầu kịch bản, chạy:
```powershell
adb shell dumpsys media.audio_flinger > audio_flinger_before.txt
adb shell dumpsys media.audio_policy > audio_policy_before.txt
```
   - Tái hiện (bắt đầu cuộc gọi/ghi), sau đó ngay lập tức chạy:
```powershell
adb shell dumpsys media.audio_flinger > audio_flinger_during.txt
adb shell dumpsys media.audio_policy > audio_policy_during.txt
```
   - So sánh `during` để thấy chính xác khi nào CFG_EVENT_CREATE_AUDIO_PATCH xuất hiện và cho thiết bị nào.

3. Phân tích file âm thanh (nếu bạn chia sẻ file):
   - Dùng spectrogram/cross-correlation để so sánh phần được cho là far-side với tín hiệu phát (nếu bạn có bản ghi playback). Nếu tín hiệu remote là một bản copy trễ và suy giảm → acoustic bleed. Nếu remote sạch, khác phổ → nội bộ mix.

## Kết luận
- Chúng ta tìm thấy bằng chứng thuyết phục rằng "cả hai phía" trong file ghi đều do hệ thống (AudioPolicy/HAL/telephony patch) tạo ra, bằng cách chèn `AUDIO_DEVICE_IN_TELEPHONY_RX` vào đường input khi đang ở `AUDIO_MODE_IN_CALL`.
- Vì vậy, không phải có hai luồng record đồng thời do ứng dụng — mà là hệ thống đang cung cấp một luồng đã trộn/bao gồm downlink.

## Gợi ý bước tiếp theo (khuyến nghị)
- Nếu mục tiêu là chỉ ghi uplink (mic) mà không muốn downlink: cần thay đổi nguồn âm của ứng dụng (nếu có thể), hoặc yêu cầu hệ thống không patch telephony RX (thường không thay đổi được nếu là policy vendor). Ngoài ra, thử kịch bản dùng tai nghe (để loại acoustic bleed) và kiểm tra `dumpsys` để so sánh hoạt động patch.
- Nếu bạn muốn, tôi có thể:
  - (A) Trích xuất timeline chính xác từ các file dump bạn đã gởi (thời điểm create/release patch),
  - (B) Viết một checklist PowerShell + adb để bạn chạy khi tái hiện, và tôi sẽ phân tích `during` dumps,
  - (C) Phân tích một file ghi mẫu nếu bạn đính kèm.

---
Tôi đã lưu bản báo cáo này vào:
`d:\Mobile\Vcall\spy4\findings_telephony_mix_vi.md`

Nói cho tôi biết bạn muốn tiếp theo: (A) timeline chính xác từ các dump đã có, (B) checklist/command bạn có thể dùng để tái hiện và thu dumps, hay (C) phân tích file âm thanh mẫu.