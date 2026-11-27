# MiniChat – Ứng dụng chat Client/Server bằng Java Socket

Đề án học phần **Phát triển ứng dụng hướng dịch vụ** – Trường Kỹ thuật và Công nghệ, Khoa Công nghệ Thông tin.

| Thông tin | Chi tiết |
| --- | --- |
| Sinh viên | Nguyễn Trung Nhân |
| MSSV | 470124149 |
| Lớp | VX24TT80161 |
| Giảng viên hướng dẫn | ThS. Ngô Thanh Huy |

**Báo cáo đề án:** [PDF](docs/DeAn_MiniChat_NguyenTrungNhan_470124149_27.11.26.pdf) · [Word](docs/DeAn_MiniChat_NguyenTrungNhan_470124149_27.11.26.docx)

## Chức năng

- **Server** luôn sẵn sàng chờ kết nối, quản lý danh sách kết nối và danh sách nhóm, phân phối tin nhắn đến đúng người nhận.
- **Client** đăng nhập bằng tên, rồi:
  - chat chung với tất cả người đang trực tuyến;
  - tạo nhóm, tham gia hoặc rời nhóm, chat trong nhóm;
  - chat riêng với từng người.
- Hai phiên bản client: có giao diện (Java Swing) và không giao diện (chạy trong cmd).
- Họ tên, MSSV và lớp của sinh viên thực hiện hiển thị trên hộp thoại đăng nhập, thanh tiêu đề và thanh trạng thái của client, client console và nhật ký server.
- Hỗ trợ đầy đủ tiếng Việt (UTF-8). Chỉ dùng thư viện chuẩn của Java, không cần cài thêm thư viện.

## Ảnh chụp màn hình

| Chat nhóm (An, nhóm CNTT) | Chat riêng (Cường với An) |
| --- | --- |
| ![Chat nhóm](docs/images/03_chat_nhom_An.png) | ![Chat riêng](docs/images/04_chat_rieng_Cuong.png) |

| Chat chung (Bình) | Đăng nhập |
| --- | --- |
| ![Chat chung](docs/images/02_chat_chung_Binh.png) | ![Đăng nhập](docs/images/01_dang_nhap.png) |

## Kiến trúc

![Kiến trúc MiniChat](docs/images/kien_truc.png)

Server có một luồng chính chạy vòng lặp `ServerSocket.accept()` và mỗi client một luồng `ClientHandler`. Mọi tin nhắn đều đi qua server; server tra danh sách kết nối và danh sách nhóm để chuyển tin cho đúng người nhận.

## Yêu cầu

- JDK 17 trở lên
- Eclipse IDE (hoặc chạy trực tiếp bằng file `.jar` trong thư mục `dist`)

## Chạy bằng Eclipse

1. Tải mã nguồn: **Code → Download ZIP** rồi giải nén (hoặc `git clone https://github.com/trungnhan1410-crypto/MiniChat_NguyenTrungNhan_470124149_VX24TT80161.git`).
2. Trong Eclipse: **File → Import → General → Existing Projects into Workspace**, chọn thư mục `MiniChat`, bấm **Finish**.
3. Chạy server: chuột phải `src/minichat/server/ChatServer.java` → **Run As → Java Application**.
4. Chạy client: chuột phải `src/minichat/client/ChatClientGUI.java` → **Run As → Java Application** (chạy nhiều lần để có nhiều người dùng).
5. Bản không giao diện: chạy `src/minichat/client/ConsoleClient.java`.

## Chạy nhanh bằng file .jar (Windows)

Trong thư mục `dist`:

- `run-server.bat` – chạy server tại cổng 5050 (hoặc `java -jar MiniChatServer.jar 5050`).
- `run-client.bat` – mở một client có giao diện; nhấp đúp nhiều lần để mở nhiều client.
- `run-console-client.bat` – chạy client trong cửa sổ lệnh.

Chạy trên nhiều máy trong mạng LAN: ở ô "Địa chỉ server" nhập IP của máy chạy server (xem bằng `ipconfig`) và cho phép cổng 5050 qua tường lửa.

## Lệnh của client console

| Lệnh | Ý nghĩa |
| --- | --- |
| `nội dung` | Chat chung |
| `/create <nhóm>` | Tạo nhóm |
| `/join <nhóm>` | Tham gia nhóm |
| `/leave <nhóm>` | Rời nhóm |
| `/g <nhóm> <nội dung>` | Chat nhóm |
| `/pm <người nhận> <nội dung>` | Chat riêng |
| `/users`, `/groups` | Xem người dùng, nhóm |
| `/quit` | Thoát |

Lệnh quản trị trên cửa sổ server: `/users`, `/groups`, `/stop`.

## Giao thức

Mỗi thông điệp là một dòng văn bản UTF-8 dạng `LỆNH|tham số 1|tham số 2|...`, ví dụ:

```text
Client → Server:  LOGIN|An    CREATE|CNTT    GROUP|CNTT|Xin chào nhóm    PRIVATE|Bình|Chào Bình
Server → Client:  LOGIN_OK|An    MSG_GROUP|CNTT|An|Xin chào nhóm    USERS|An,Bình,Cường
```

Danh sách đầy đủ 22 lệnh có trong báo cáo (Bảng 3.2) và trong `src/minichat/common/Protocol.java`.

## Cấu trúc thư mục

```text
MiniChat/
├── src/minichat/
│   ├── common/Protocol.java            Giao thức: lệnh, ghép/tách thông điệp
│   ├── server/ChatServer.java          Server: nhận kết nối, quản lý user và nhóm
│   ├── server/ClientHandler.java       Luồng phục vụ từng client
│   ├── server/Group.java               Mô hình nhóm chat
│   ├── client/ChatClient.java          Lõi mạng phía client
│   ├── client/ChatListener.java        Giao diện sự kiện
│   ├── client/ChatClientGUI.java       Client có giao diện (Swing)
│   ├── client/LoginDialog.java         Hộp thoại đăng nhập
│   ├── client/ConversationPanel.java   Một tab hội thoại
│   └── client/ConsoleClient.java       Client chạy trong cmd
├── dist/                               File .jar và .bat chạy nhanh
├── docs/                               Báo cáo đề án (PDF, Word) và ảnh chụp
└── tests/test_protocol.py              Kiểm thử tự động giao thức
```

## Kiểm thử

`tests/test_protocol.py` mở nhiều kết nối tới server, gửi lệnh theo giao thức và so sánh kết quả: 27/27 ca đạt, gồm đăng nhập, trùng tên, chat chung, nhóm, chat riêng, xử lý lỗi, ngắt kết nối đột ngột và 20 client gửi tin đồng thời.

```bash
java -jar dist/MiniChatServer.jar 5050
python tests/test_protocol.py 5050
```
