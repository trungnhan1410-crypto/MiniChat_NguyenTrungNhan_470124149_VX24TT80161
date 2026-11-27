/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import minichat.common.Protocol;

/**
 * Luồng phục vụ MỘT client. Mỗi client kết nối đến server được giao cho một
 * ClientHandler chạy trên một luồng riêng: đọc từng dòng lệnh từ socket,
 * phân tích và gọi ChatServer xử lý.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ChatServer server;
    private final Object writeLock = new Object();
    private BufferedReader in;
    private PrintWriter out;
    private volatile String username;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    public String getUsername() {
        return username;
    }

    public String getAddress() {
        return String.valueOf(socket.getRemoteSocketAddress());
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)), true);

            if (!login()) {
                return;
            }
            server.onLoggedIn(this);

            String line;
            while ((line = in.readLine()) != null) {
                if (!handle(line)) {
                    break; // client gửi QUIT
                }
            }
        } catch (IOException e) {
            // Client đóng kết nối đột ngột: xử lý ở finally
        } finally {
            server.unregister(this);
            close();
        }
    }

    /**
     * Bước đăng nhập: client phải gửi LOGIN|tên. Nếu tên không hợp lệ hoặc trùng,
     * server trả LOGIN_FAIL và chờ client thử lại.
     */
    private boolean login() throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            String[] f = Protocol.fields(line, 2);
            if (!Protocol.LOGIN.equals(f[0])) {
                sendLine(Protocol.build(Protocol.LOGIN_FAIL, "Bạn cần đăng nhập trước."));
                continue;
            }
            String name = f[1].trim();
            if (!Protocol.isValidName(name)) {
                sendLine(Protocol.build(Protocol.LOGIN_FAIL,
                        "Tên không hợp lệ (1-20 ký tự, chỉ gồm chữ, số, _ . -)."));
                continue;
            }
            // Giữ khóa ghi để không thông điệp nào khác đến trước LOGIN_OK
            synchronized (writeLock) {
                username = name;
                if (!server.register(name, this)) {
                    username = null;
                    out.println(Protocol.build(Protocol.LOGIN_FAIL, "Tên '" + name + "' đã có người sử dụng."));
                    continue;
                }
                out.println(Protocol.build(Protocol.LOGIN_OK, name));
            }
            return true;
        }
        return false;
    }

    /**
     * Xử lý một dòng lệnh từ client.
     *
     * @return false nếu client yêu cầu thoát
     */
    private boolean handle(String line) {
        String cmd = Protocol.command(line);
        switch (cmd) {
            case Protocol.ALL -> {
                String text = Protocol.fields(line, 2)[1];
                if (checkMessage(text)) {
                    server.broadcastMessage(this, text);
                }
            }
            case Protocol.GROUP -> {
                String[] f = Protocol.fields(line, 3);
                if (checkMessage(f[2])) {
                    server.sendGroupMessage(this, f[1].trim(), f[2]);
                }
            }
            case Protocol.PRIVATE -> {
                String[] f = Protocol.fields(line, 3);
                if (checkMessage(f[2])) {
                    server.sendPrivateMessage(this, f[1].trim(), f[2]);
                }
            }
            case Protocol.CREATE -> server.createGroup(this, Protocol.fields(line, 2)[1].trim());
            case Protocol.JOIN -> server.joinGroup(this, Protocol.fields(line, 2)[1].trim());
            case Protocol.LEAVE -> server.leaveGroup(this, Protocol.fields(line, 2)[1].trim());
            case Protocol.LIST -> {
                sendLine(server.userListLine());
                sendLine(server.groupListLine());
            }
            case Protocol.QUIT -> {
                return false;
            }
            default -> sendError("Lệnh không hợp lệ: " + cmd);
        }
        return true;
    }

    private boolean checkMessage(String text) {
        if (text == null || text.isBlank()) {
            return false; // bỏ qua tin nhắn rỗng
        }
        if (text.length() > Protocol.MAX_MESSAGE_LENGTH) {
            sendError("Tin nhắn quá dài (tối đa " + Protocol.MAX_MESSAGE_LENGTH + " ký tự).");
            return false;
        }
        return true;
    }

    /** Gửi một dòng thông điệp đến client này (an toàn khi nhiều luồng cùng gửi). */
    public void sendLine(String line) {
        synchronized (writeLock) {
            if (out != null) {
                out.println(line);
            }
        }
    }

    public void sendError(String text) {
        sendLine(Protocol.build(Protocol.ERROR, text));
    }

    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // bỏ qua
        }
    }
}
