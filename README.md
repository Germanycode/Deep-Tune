# Deep Tune

App điều phối nhạc để tập trung: chọn chế độ (Deep Work, Learning, Light Work, Relax, Meditate, Deep Sleep), chạy block làm / nghỉ, và phát nhạc theo chế độ đó. Có bản Android và bản máy tính, dùng chung một giao diện.

## Nhạc lấy ở đâu

App **không kèm bài hát nào**. Mỗi người dùng gắn thư mục nhạc trên máy của chính họ, app phát thẳng từ các file đó và không gửi đi đâu.

- **Chưa gắn thư mục:** phát nhạc có sẵn, do app tự sinh trong lúc chạy.
- **Đã gắn thư mục:** phát bài trong thư mục, tên bài được làm gọn khi hiện (file giữ nguyên tên), sửa tên và đánh dấu thích được. Thư mục trống, bị chuyển chỗ hoặc mất quyền đọc thì app quay về nhạc có sẵn và báo.
- **Theo chế độ:** thư mục con trùng tên chế độ ("Deep Work", "Học", "Ngủ", "Thư giãn", "Thiền"…) tự được chọn cho chế độ đó, không có thì phát tất cả. Mỗi chế độ nhớ riêng nhóm bài và độ dài block người dùng đã chọn.

## Cài trên điện thoại

1. Tải `DeepTune.apk` ở mục **Releases**, mở file, cho phép "Cài ứng dụng không rõ nguồn gốc" khi Android hỏi.
2. Mở Deep Tune, cho phép thông báo (để nhạc chạy nền).
3. Muốn nghe nhạc của mình: chép thư mục nhạc vào mục **Music**, bấm **Thư mục của bạn** rồi chọn nó.

Nếu máy (Xiaomi, Oppo, Samsung…) vẫn tắt nhạc khi khoá màn hình: vào Cài đặt > Pin > Deep Tune > chọn **Không hạn chế**.

## Mở trên máy tính

`node pc/build.mjs Deep-Tune.html` gộp tất cả thành một file, mở bằng Edge hoặc Chrome, không cần cài. Trình duyệt nhớ thư mục, lần sau có thể hỏi lại quyền đọc một lần.

## Trình phát hệ thống trên Android

Thẻ trình phát chuẩn của Android (ảnh bìa theo chế độ, tên bài, thanh thời gian, Bài trước, Phát/Tạm dừng, Bài khác, Tắt) dùng chung cho thanh thông báo, màn hình khoá, tai nghe Bluetooth và đảo quanh camera trên Xiaomi HyperOS.

- Có cuộc gọi: nhạc tạm dừng rồi tự phát lại. App nhạc khác bắt đầu phát: Deep Tune dừng.
- Tháo tai nghe: nhạc dừng ngay để không phát ra loa. Đeo lại trong vòng 30 phút: nhạc tự phát tiếp.
- Tạm dừng quá 60 phút thì thẻ tự tắt.

Trên Xiaomi, nếu không thấy đảo quanh camera: Cài đặt > Thông báo > Deep Tune, bật thông báo và "Thông báo nổi"; Cài đặt > Ứng dụng > Deep Tune, bật **Tự khởi động**.

## Mã nguồn

- `Engine.kt`: hàng đợi, trình phát (Media3 ExoPlayer, đọc từng đoạn từ file, luôn mở sẵn bài kế), hẹn giờ, giọng nhắc, chọn nguồn nhạc.
- `Library.kt`, `Mp3Head.kt`, `Titles.kt`: quét thư mục, đọc tên và độ dài từ vài KB đầu file, làm gọn tên.
- `FocusDsp.kt`: điều biến và âm nền trên bài hát. `PlaybackService.kt`: thẻ trình phát, tai nghe.
- `assets/index.html`: giao diện chung. `assets/gen.js`: nhạc có sẵn, chạy trong trang.
- `pc/`: trình phát của bản máy tính, cùng các lệnh với `Engine.kt`. Kiểm tra: `node pc/test.mjs`.

## Build và phát hành

Mỗi lần push, GitHub Actions build APK, gộp bản máy tính và chạy kiểm tra, **không tự phát hành**. Muốn ra bản mới: mở tab **Actions**, chọn **Build APK**, bấm **Run workflow**, tick ô phát hành, rồi vào **Releases** xem bản nháp và tự bấm đăng.

Khóa ký nằm trong Secrets của kho này: `KEYSTORE_B64` và `KEYSTORE_PASS`. Thiếu khóa thì APK ký tạm, mỗi lần build một khóa khác nên không cài đè được.

Tiến độ đang làm: `TIEN-DO.md`.
