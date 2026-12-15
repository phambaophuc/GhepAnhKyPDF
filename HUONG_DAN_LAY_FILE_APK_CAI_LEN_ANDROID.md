# Hướng dẫn lấy file `.apk` và cài thẳng lên điện thoại Android

Trên Android dễ hơn iPhone rất nhiều: file `.apk` tạo ra từ bộ code này **đã được ký sẵn**, bạn chỉ cần tải về điện thoại và **chạm vào file là cài đặt dùng vĩnh viễn** (không bị giới hạn 7 ngày, không cần cáp máy tính, không cần tài khoản lập trình viên).

---

## Cách 1: Không cần cài phần mềm lập trình (Dùng GitHub miễn phí xuất file `.apk` trong 2 phút)

Tôi đã cấu hình sẵn file tự động `.github/workflows/build-apk.yml` bên trong thư mục này:

1. Đăng nhập vào [github.com](https://github.com) -> bấm **New repository** để tạo một kho chứa mới.
2. Giải nén file ZIP này, tải toàn bộ các file và thư mục bên trong (bao gồm `.github`, `app`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`) lên kho GitHub vừa tạo.
3. Bấm sang tab **Actions** trên GitHub -> quy trình **"Tao File Cai Dat Android (.apk)"** sẽ tự chạy trong khoảng 2–3 phút.
4. Khi hiện dấu tích xanh hoàn tất, bấm vào lần chạy đó -> kéo xuống phần **Artifacts** -> tải **`GhepAnhKyPDF-File-Cai-Dat-Android-APK`** về máy.
5. Giải nén ra bạn sẽ nhận được file **`GhepAnhKyPDF.apk`**. Gửi file này qua Zalo / Google Drive vào điện thoại Android, chạm vào file và chọn **Cài đặt (Install)** là xong!

---

## Cách 2: Mở bằng Android Studio trên máy tính (Windows / Mac / Linux)
1. Mở phần mềm **Android Studio** -> chọn **Open** -> trỏ tới thư mục vừa giải nén.
2. Trên thanh menu chọn **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** để xuất trực tiếp file `.apk`, hoặc cắm cáp điện thoại Android vào bấm nút **Run (▶)** để cài ngay.
