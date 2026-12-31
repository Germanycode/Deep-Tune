# Tiến độ (31/12/2026)

Kho này tách ra từ `khoahockithuatdc4` ngày 31/12, giữ nguyên lịch sử. Người dùng tự gắn thư mục nhạc, nhạc tự sinh là mặc định, thêm bản máy tính. Bản đã gửi: APK 1.1.2 (ký bằng khóa cố định) và `Deep-Tune.html`.

Xong: trình phát gốc, quét thư mục, làm gọn tên, chế độ theo thư mục con, block nhớ theo chế độ, thẻ trình phát, bản máy tính. Kiểm tra: `gradle :app:testReleaseUnitTest` (có `EngineTest` chạy trình phát thật với thư mục giả), `node pc/test.mjs`.

Chưa thử trên máy thật: Xiaomi (thẻ HyperOS, AirPods, chạy nền lâu), Edge trên Windows (Edge có nhớ quyền đọc thư mục hay hỏi lại mỗi lần).

Việc còn lại:
- Khóa ký cố định đã dùng từ bản 1.1.2: chứng chỉ có tên `Deep Tune`. Máy còn bản 1.0.x phải gỡ một lần, các bản sau cài đè được. Mất khóa là không cài đè được nữa, nên chủ kho giữ bản sao riêng.
- Lấy APK: chạy tay workflow với `release`, tải từ bản nháp phát hành (chưa công khai).
- Giọng nhắc hết giờ (`res/raw/cue_*.mp3`) là giọng thu của chủ app; cân nhắc trước khi chia sẻ app.
