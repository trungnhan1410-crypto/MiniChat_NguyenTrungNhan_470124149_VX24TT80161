"""
Kiểm thử tự động giao thức MiniChat (27 ca).

Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
Sinh viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
GVHD: ThS. Ngô Thanh Huy

Cách chạy (cần Python 3):
    1. Chạy server:  java -jar dist/MiniChatServer.jar 5050
    2. Chạy kiểm thử: python tests/test_protocol.py 5050
Kiểm thử nên chạy trên server vừa khởi động (chưa có ai đăng nhập).
"""
import socket, threading, queue, time, sys

HOST, PORT = "127.0.0.1", int(sys.argv[1]) if len(sys.argv) > 1 else 5050
results = []

class C:
    def __init__(self, name=None):
        self.s = socket.create_connection((HOST, PORT))
        self.f = self.s.makefile("r", encoding="utf-8", newline="\n")
        self.q = queue.Queue()
        self.name = name
        self.first = None
        if name is not None:
            self.send("LOGIN|" + name)
            self.first = self.f.readline().rstrip("\n")
        threading.Thread(target=self._read, daemon=True).start()

    def _read(self):
        try:
            for line in self.f:
                self.q.put(line.rstrip("\n"))
        except Exception:
            pass
        self.q.put(None)

    def send(self, line):
        self.s.sendall((line + "\n").encode("utf-8"))

    def drain(self, wait=0.3):
        time.sleep(wait)
        out = []
        while True:
            try:
                x = self.q.get_nowait()
            except queue.Empty:
                break
            if x is not None:
                out.append(x)
        return out

def check(name, cond, detail=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(detail)))

an = C("An"); binh = C("Bình"); cuong = C("Cường")
check("Đăng nhập 3 user thành công", an.first == "LOGIN_OK|An" and binh.first == "LOGIN_OK|Bình" and cuong.first == "LOGIN_OK|Cường", (an.first, binh.first, cuong.first))
a = an.drain()
check("User mới chưa ở nhóm nào, nhận lời chào", any(l.startswith("INFO|Chào mừng An") for l in a), a)
check("Danh sách user cập nhật đủ 3 người", "USERS|An,Bình,Cường" in a, a)
binh.drain(); cuong.drain()

dup = C("an")
check("Trùng tên (không phân biệt hoa thường) bị từ chối", dup.first.startswith("LOGIN_FAIL"), dup.first)
dup.send("LOGIN|bad name"); r = dup.drain()
check("Tên có khoảng trắng bị từ chối", r and r[0].startswith("LOGIN_FAIL"), r)
dup.s.close()
an.drain(); binh.drain(); cuong.drain()

an.send("ALL|Xin chào cả nhà!")
ra, rb, rc = an.drain(), binh.drain(), cuong.drain()
check("Chat chung đến cả 3 người (kể cả người gửi)", all("MSG_ALL|An|Xin chào cả nhà!" in r for r in (ra, rb, rc)), (ra, rb, rc))

an.send("CREATE|CNTT")
ra, rb = an.drain(), binh.drain(); cuong.drain()
check("Tạo nhóm: người tạo được thêm vào nhóm", "JOINED|CNTT" in ra and "MEMBERS|CNTT|An" in ra, ra)
check("Nhóm mới có trong danh sách nhóm của mọi người", "GROUPS|CNTT:1" in rb, rb)

binh.send("JOIN|cntt")
ra, rb = an.drain(), binh.drain(); cuong.drain()
check("Tham gia nhóm có sẵn (không phân biệt hoa thường)", "JOINED|CNTT" in rb, rb)
check("Thành viên cũ được báo và cập nhật danh sách thành viên", "GROUP_INFO|CNTT|Bình đã tham gia nhóm." in ra and "MEMBERS|CNTT|An,Bình" in ra, ra)

binh.send("GROUP|CNTT|Họp nhóm lúc 8 giờ | phòng A1")
ra, rb, rc = an.drain(), binh.drain(), cuong.drain()
msg = "MSG_GROUP|CNTT|Bình|Họp nhóm lúc 8 giờ | phòng A1"
check("Chat nhóm: chỉ thành viên nhận, giữ nguyên ký tự '|'", msg in ra and msg in rb and not any(l.startswith("MSG_GROUP") for l in rc), (ra, rb, rc))

cuong.send("GROUP|CNTT|cho mình vào với")
rc = cuong.drain(); an.drain(); binh.drain()
check("Người ngoài nhóm không gửi được tin vào nhóm", any(l.startswith("ERROR|Bạn chưa tham gia nhóm") for l in rc), rc)

an.send("PRIVATE|Cường|Bạn bấm Tham gia nhóm CNTT nhé")
ra, rb, rc = an.drain(), binh.drain(), cuong.drain()
pm = "MSG_PRIVATE|An|Cường|Bạn bấm Tham gia nhóm CNTT nhé"
check("Chat riêng: chỉ người nhận và người gửi thấy", pm in rc and pm in ra and not any(l.startswith("MSG_PRIVATE") for l in rb), (ra, rb, rc))

an.send("PRIVATE|Dũng|alo"); ra = an.drain()
check("Chat riêng với người không trực tuyến báo lỗi", any("không trực tuyến" in l for l in ra), ra)
an.send("PRIVATE|An|alo"); ra = an.drain()
check("Không chat riêng với chính mình", any("chính mình" in l for l in ra), ra)
cuong.send("CREATE|CNTT"); rc = cuong.drain()
check("Tạo nhóm trùng tên báo lỗi", any("đã tồn tại" in l for l in rc), rc)
cuong.send("JOIN|KhongCo"); rc = cuong.drain()
check("Tham gia nhóm không tồn tại báo lỗi", any("không tồn tại" in l for l in rc), rc)
cuong.send("CREATE|a,b"); rc = cuong.drain()
check("Tên nhóm không hợp lệ báo lỗi", any("không hợp lệ" in l for l in rc), rc)
cuong.send("ALL|" + "x" * 1001); rc = cuong.drain()
check("Tin nhắn quá 1000 ký tự bị từ chối", any("quá dài" in l for l in rc), rc)
cuong.send("ALL|   "); rc = cuong.drain()
check("Tin nhắn rỗng bị bỏ qua", not any(l.startswith("MSG_ALL") for l in rc), rc)
cuong.send("XYZ|abc"); rc = cuong.drain()
check("Lệnh lạ báo lỗi", any(l.startswith("ERROR|Lệnh không hợp lệ") for l in rc), rc)
an.drain(); binh.drain()

binh.send("LEAVE|CNTT")
ra, rb = an.drain(), binh.drain(); cuong.drain()
check("Rời nhóm", "LEFT|CNTT" in rb and "MEMBERS|CNTT|An" in ra and "GROUP_INFO|CNTT|Bình đã rời nhóm." in ra, (ra, rb))
an.send("LEAVE|CNTT")
ra, rc = an.drain(), cuong.drain(); binh.drain()
check("Nhóm không còn ai thì bị xóa", "LEFT|CNTT" in ra and "GROUPS|" in rc, (ra, rc))

an.send("LIST"); ra = an.drain()
check("Lệnh LIST trả về danh sách user và nhóm", "USERS|An,Bình,Cường" in ra and "GROUPS|" in ra, ra)

cuong.send("CREATE|DoAn"); cuong.drain(); an.drain(); binh.drain()
cuong.s.shutdown(socket.SHUT_RDWR); cuong.s.close()   # ngắt kết nối đột ngột
ra = an.drain(0.6); binh.drain()
check("Client ngắt đột ngột: server dọn danh sách và báo mọi người", "INFO|Cường đã rời phòng chat." in ra and "USERS|An,Bình" in ra and "GROUPS|" in ra, ra)

binh.send("QUIT"); time.sleep(0.4); ra = an.drain()
check("QUIT: thoát đúng cách", "USERS|An" in ra, ra)
an.send("QUIT")

# --- Tải đồng thời: 20 client, mỗi client gửi 50 tin chat chung ---
N, M = 20, 50
cs = [C(f"u{i}") for i in range(N)]
time.sleep(0.5)
for c in cs: c.drain(0)
def spam(c):
    for k in range(M):
        c.send(f"ALL|{c.name}-{k}")
ts = [threading.Thread(target=spam, args=(c,)) for c in cs]
for t in ts: t.start()
for t in ts: t.join()
time.sleep(2.0)
counts = [sum(1 for l in c.drain(0) if l.startswith("MSG_ALL|")) for c in cs]
ordered = True
for c in cs[:3]:
    pass
check(f"Tải đồng thời: {N} client x {M} tin, mỗi client nhận đủ {N*M} tin", all(x == N * M for x in counts), counts)
for c in cs:
    c.send("QUIT")

passed = sum(1 for _, ok in results if ok)
print(f"\nKẾT QUẢ: {passed}/{len(results)} ca kiểm thử đạt")
