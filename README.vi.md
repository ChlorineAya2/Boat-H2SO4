# Boat_H2SO4

[简体中文](README.md) · [English](README.en.md) · **Tiếng Việt**

> **Dự án đang trong giai đoạn thử nghiệm beta. Một số tính năng vẫn đang được hoàn thiện và các bản beta sẽ tiếp tục được cập nhật.**
>
> Phiên bản hiện tại có thể chưa hỗ trợ các gói shader.

Boat_H2SO4 là trình khởi chạy đơn giản giúp bạn chơi Minecraft Java Edition trên điện thoại và máy tính bảng Android. Phần xử lý bên dưới sử dụng mã nguồn của [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) và [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher).

## Các tính năng chính

<!-- Cập nhật phần này trong cả ba bản README mỗi khi phát hành. Ghi chi tiết thay đổi và bản sửa lỗi trong ghi chú phát hành. -->

- **Cài đặt và sửa lỗi** — Tải Minecraft Java Edition, kiểm tra tệp trước khi khởi chạy hoặc kiểm tra thủ công để khôi phục các tệp bị thiếu hay bị hỏng.
- **Quản lý bản cài đặt** — Tạo các bản cài đặt độc lập, mỗi bản có thế giới, mod và gói tài nguyên riêng. Bạn có thể đổi phiên bản trò chơi, đổi trình nạp mod hoặc mở thư mục trò chơi của tài khoản hiện tại ngay từ trang chi tiết.
- **Tải tài nguyên** — Tải mod, gói tài nguyên và gói dữ liệu từ Modrinth. Khi bạn tải từ một bản cài đặt, Boat tự lọc theo phiên bản trò chơi và trình nạp mod. Để tự chọn bộ lọc, hãy mở mục tải xuống ở thanh bên.
- **Tìm kiếm tài nguyên** — Tìm bằng tiếng Trung và sắp xếp theo độ phổ biến hoặc thời gian cập nhật. Giao diện tiếng Trung hiển thị tên gốc cùng tên và mô tả đã dịch nếu có. Tệp mới tải về dùng tên đã dịch. Với tệp có sẵn, bản dịch chỉ xuất hiện dưới dạng chú thích. Để nhận diện tệp nhập từ bên ngoài, Boat chỉ gửi mã băm SHA-512 đến Modrinth.
- **Mod và gói tài nguyên** — Nhập tệp từ thiết bị, bật hoặc tắt từng mod. Trước khi khởi chạy, Boat cảnh báo nếu có mod không tương thích hoặc thiếu mod phụ thuộc. Bạn có thể chọn phiên bản và cài các mod còn thiếu ngay trong trình quản lý mod.
- **Thế giới và ảnh chụp màn hình** — Nhập thế giới, sao lưu và khôi phục bằng thư mục `backups` của Minecraft, quản lý gói dữ liệu cho từng thế giới. Từ Minecraft 1.20, bạn có thể khởi chạy thẳng vào thế giới đã chọn. Ảnh chụp màn hình có thể xem trước, thu phóng và xóa hàng loạt.
- **Cài đặt khi chạy** — Đổi phiên bản Java và trình kết xuất đồ họa ngay trên trang chủ, xem cảnh báo về mod tối ưu hóa. Tùy chỉnh độ phân giải và tham số khởi chạy cho từng bản cài đặt. Phân bổ bộ nhớ tự động hoặc thủ công.
- **Điều khiển cảm ứng** — Chuyển giữa cụm phím điều hướng 9 ô và cần điều khiển ảo. Điều chỉnh vùng chết của cần, hoán đổi nút nhảy và đi rón rén, xoay góc nhìn bằng thao tác chạm hoặc con quay hồi chuyển. Các nút mặc định luôn theo thiết lập phím trong trò chơi.
- **Bố cục nút** — Mỗi bản cài đặt lưu riêng bố cục khi chơi và bố cục dùng trong menu hoặc túi đồ. Bạn có thể chỉnh sửa, sao chép, căn nút tự động, phát hiện nút chồng lên nhau và thử tín hiệu đầu ra ngay trong trò chơi. Nút tùy chỉnh hỗ trợ tổ hợp phím, văn bản và lệnh nhanh. Trong trình khởi chạy, bạn có thể sao chép bố cục giữa các bản cài đặt hoặc nhập và xuất tệp JSON.
- **Bàn phím và con trỏ** — Nhấn giữ nút nổi để mở bàn phím đầy đủ. Khi nhập văn bản bằng bàn phím Android, bạn có thể dùng kính lúp để đọc và chạm vào ô nhập. Trong menu, bạn có thể chạm trực tiếp, dùng chế độ bàn di chuột hoặc nhập con trỏ từ tệp `.cur`.

Hiện bạn chỉ có thể tạo, chuyển đổi và xóa tài khoản ngoại tuyến. Tải bản gọn hoặc bản đầy đủ trên [trang phát hành Beta 1.19](https://github.com/ChlorineAya2/Boat-H2SO4/releases/tag/beta-1.19).

[Xem lịch sử cập nhật bằng tiếng Việt](CHANGELOG.vi.md)

## Đôi lời trước khi bạn dùng thử

1. **Tôi đã dùng Codex để hỗ trợ phát triển dự án này bằng AI.** Mã nguồn khó tránh khỏi sai sót. Một số lỗi có thể chỉ xuất hiện trên một số mẫu điện thoại hoặc phiên bản trò chơi nhất định.

2. Tôi là giáo viên trung học phổ thông, không phải lập trình viên chuyên nghiệp. Tôi đã ngừng phát triển Boat từ lâu. Giờ quay lại, thời gian và sức lực tôi có thể dành cho dự án vẫn còn hạn chế. Khi gặp sự cố, bạn hãy thử nhờ AI tìm nguyên nhân trước. Nếu vẫn chưa giải quyết được, hãy gửi báo cáo lên [GitHub Issues](https://github.com/ChlorineAya2/Boat-H2SO4/issues), kèm mẫu điện thoại, phiên bản Android, phiên bản trò chơi và các bước để tái hiện lỗi. Khi có thời gian, tôi sẽ dựa vào phản hồi của các bạn để cải thiện dự án.

## Các dự án mã nguồn mở được sử dụng

| Mục đích | Dự án |
| :--- | :--- |
| Trình khởi chạy | [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) · [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) |
| Bản dịch tài nguyên | [MCDB](https://github.com/AstralNext/MCDB) · [MCIM Translate](https://github.com/mcmod-info-mirror/mcim-translate) |
| Dữ liệu phiên bản trò chơi | [Unlisted Versions of Minecraft](https://github.com/zkitefly/unlisted-versions-of-minecraft) |
| Môi trường chạy Java | [OpenJDK](https://github.com/openjdk/jdk) · [Caciocavallo](https://github.com/FCL-Team/caciocavallo17) |
| Bản dựng Java cho Android | [FCL Android OpenJDK](https://github.com/FCL-Team/Android-OpenJDK-Build) · [PojavLauncher Android OpenJDK](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch) |
| Trình kết xuất đồ họa | [GL4ES](https://github.com/PojavLauncherTeam/gl4es) · [LTW](https://github.com/PojavLauncherTeam/LTW) · [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) |
| Đồ họa và đa phương tiện | [LWJGL](https://github.com/LWJGL/lwjgl3) · [SDL](https://github.com/libsdl-org/SDL) · [SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) |
| Âm thanh | [OpenAL Soft](https://github.com/kcat/openal-soft) |
| Gọi và chặn hàm mã máy | [JNA](https://github.com/java-native-access/jna) · [ByteHook](https://github.com/bytedance/bhook) |
| Nén và giải nén | [XZ for Java](https://github.com/tukaani-project/xz-java) |

## Tuyên bố miễn trừ trách nhiệm

> **Boat_H2SO4 là trình khởi chạy Minecraft của bên thứ ba do cộng đồng phát hành, không liên kết với Mojang hay Microsoft.**

| Phiên bản trò chơi | Vai trò của trình khởi chạy |
| :--- | :--- |
| **Java Edition** | Giúp người dùng tải các phiên bản chính thức. Dự án không chứa hoặc phân phối bản thân trò chơi và không tải tài nguyên trò chơi đã qua chỉnh sửa. |
| **Bedrock Edition** | Mở trò chơi đã cài trên điện thoại dựa vào tên gói Android. Trình khởi chạy không xác minh nguồn cài đặt, không tải xuống, phân phối hay chỉnh sửa trò chơi. |

- **Trình nạp mod** là công cụ độc lập, không phải bản Minecraft Java Edition đã qua chỉnh sửa.
- **Với Bedrock Edition**, bạn nên cài phiên bản chính thức từ [Google Play](https://play.google.com/store/apps/details?id=com.mojang.minecraftpe).

### Giấy phép mã nguồn mở

Khi sử dụng, chỉnh sửa hoặc phân phối lại dự án và các thành phần mã nguồn mở đi kèm, hãy tuân thủ [giấy phép của dự án](LICENSE) và [giấy phép của từng thành phần](licenses/). Hãy giữ lại thông báo bản quyền, đính kèm giấy phép và cung cấp mã nguồn tương ứng theo yêu cầu của từng giấy phép.
