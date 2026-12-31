# Tiến độ (31/12/2026)

Nhánh `claude/deep-tune-thu-muc-nhac`: người dùng tự gắn thư mục nhạc, nhạc tự sinh là mặc định, thêm bản máy tính. Bản đã gửi: APK 1.0.14 và `Deep-Tune.html`.

Xong: trình phát gốc, quét thư mục, làm gọn tên, chế độ theo thư mục con, block nhớ theo chế độ, thẻ trình phát, bản máy tính. Kiểm tra: `gradle :app:testReleaseUnitTest` (có `EngineTest` chạy trình phát thật với thư mục giả), `node pc/test.mjs`.

Chưa thử trên máy thật: Xiaomi (thẻ HyperOS, AirPods, chạy nền lâu), Edge trên Windows (Edge có nhớ quyền đọc thư mục hay hỏi lại mỗi lần).

Việc còn lại:
- Chưa có khóa ký cố định: mỗi lần build ký một khóa khác nên phải gỡ bản cũ mới cài được bản mới. Workflow đã đọc sẵn `KEYSTORE_B64` và `KEYSTORE_PASS` trong Secrets của repo, chỉ cần chủ repo thêm vào (bí danh khóa là `deeptune`).
- Giọng nhắc hết giờ (`res/raw/cue_*.mp3`) là giọng thu của chủ app; cân nhắc trước khi chia sẻ app.
- Gộp vào `deep-tune` sẽ tự tạo bản phát hành công khai trên GitHub.
