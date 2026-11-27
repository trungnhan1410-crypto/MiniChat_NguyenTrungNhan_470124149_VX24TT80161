/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import minichat.common.Protocol;

/**
 * Phần lõi mạng của MiniChat Client, dùng chung cho bản giao diện (Swing) và bản console.
 *
 * - connect(): mở socket tới server, gửi LOGIN và chờ LOGIN_OK.
 * - Sau khi đăng nhập, một luồng nền liên tục đọc thông điệp từ server
 *   và báo lên ChatListener.
 * - Các hàm send...() gửi lệnh tương ứng lên server.
 */
public class ChatClient {

    private static final int TIMEOUT_MS = 5000;

    private final ChatListener listener;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private volatile boolean connected;
    private String username;
    private String host;
    private int port;

    public ChatClient(ChatListener listener) {
        this.listener = listener;
    }

    /**
     * Kết nối và đăng nhập.
     *
     * @throws IOException nếu không kết nối được hoặc server từ chối tên đăng nhập
     */
    public void connect(String host, int port, String name) throws IOException {
        socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)), true);

            out.println(Protocol.build(Protocol.LOGIN, name));
            String reply = in.readLine();
            if (reply == null) {
                throw new IOException("Server đã đóng kết nối.");
            }
            String[] f = Protocol.fields(reply, 2);
            if (Protocol.LOGIN_FAIL.equals(f[0])) {
                throw new IOException(f[1]);
            }
            if (!Protocol.LOGIN_OK.equals(f[0])) {
                throw new IOException("Phản hồi không hợp lệ từ server: " + reply);
            }
            username = f[1];
            this.host = host;
            this.port = port;
            socket.setSoTimeout(0); // từ đây chờ thông điệp không giới hạn thời gian
        } catch (SocketTimeoutException e) {
            closeQuietly();
            throw new IOException("Hết thời gian chờ phản hồi từ server.");
        } catch (IOException e) {
            closeQuietly();
            throw e;
        }

        connected = true;
        Thread reader = new Thread(this::listen, "MiniChat-Reader-" + username);
        reader.setDaemon(true);
        reader.start();
    }

    /** Luồng nền: đọc từng dòng từ server và chuyển thành sự kiện. */
    private void listen() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                dispatch(line);
            }
        } catch (IOException e) {
            // mất kết nối
        } finally {
            boolean wasConnected = connected;
            connected = false;
            closeQuietly();
            if (wasConnected) {
                listener.onDisconnected();
            }
        }
    }

    private void dispatch(String line) {
        switch (Protocol.command(line)) {
            case Protocol.MSG_ALL -> {
                String[] f = Protocol.fields(line, 3);
                listener.onPublicMessage(f[1], f[2]);
            }
            case Protocol.MSG_GROUP -> {
                String[] f = Protocol.fields(line, 4);
                listener.onGroupMessage(f[1], f[2], f[3]);
            }
            case Protocol.MSG_PRIVATE -> {
                String[] f = Protocol.fields(line, 4);
                listener.onPrivateMessage(f[1], f[2], f[3]);
            }
            case Protocol.USERS -> listener.onUserList(splitList(Protocol.fields(line, 2)[1]));
            case Protocol.GROUPS -> {
                Map<String, Integer> groups = new LinkedHashMap<>();
                for (String item : splitList(Protocol.fields(line, 2)[1])) {
                    int i = item.lastIndexOf(':');
                    if (i > 0) {
                        groups.put(item.substring(0, i), parseIntSafe(item.substring(i + 1)));
                    }
                }
                listener.onGroupList(groups);
            }
            case Protocol.JOINED -> listener.onJoinedGroup(Protocol.fields(line, 2)[1]);
            case Protocol.LEFT -> listener.onLeftGroup(Protocol.fields(line, 2)[1]);
            case Protocol.MEMBERS -> {
                String[] f = Protocol.fields(line, 3);
                listener.onGroupMembers(f[1], splitList(f[2]));
            }
            case Protocol.INFO -> listener.onInfo(Protocol.fields(line, 2)[1]);
            case Protocol.GROUP_INFO -> {
                String[] f = Protocol.fields(line, 3);
                listener.onGroupInfo(f[1], f[2]);
            }
            case Protocol.ERROR -> listener.onError(Protocol.fields(line, 2)[1]);
            default -> {
                // bỏ qua thông điệp không biết
            }
        }
    }

    private static List<String> splitList(String s) {
        List<String> list = new ArrayList<>();
        if (s != null && !s.isBlank()) {
            for (String part : s.split(",")) {
                if (!part.isBlank()) {
                    list.add(part.trim());
                }
            }
        }
        return list;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ======================================================================
    //  Các lệnh gửi lên server
    // ======================================================================

    /** Chat chung: gửi cho tất cả mọi người. */
    public void sendPublic(String text) {
        send(Protocol.build(Protocol.ALL, text));
    }

    /** Chat nhóm: gửi cho các thành viên trong nhóm. */
    public void sendGroup(String group, String text) {
        send(Protocol.build(Protocol.GROUP, group, text));
    }

    /** Chat riêng: gửi cho một người dùng cụ thể. */
    public void sendPrivate(String to, String text) {
        send(Protocol.build(Protocol.PRIVATE, to, text));
    }

    public void createGroup(String group) {
        send(Protocol.build(Protocol.CREATE, group));
    }

    public void joinGroup(String group) {
        send(Protocol.build(Protocol.JOIN, group));
    }

    public void leaveGroup(String group) {
        send(Protocol.build(Protocol.LEAVE, group));
    }

    public void requestLists() {
        send(Protocol.LIST);
    }

    private void send(String line) {
        if (connected) {
            out.println(line);
        }
    }

    /** Thoát khỏi server. */
    public void disconnect() {
        if (connected) {
            connected = false;
            out.println(Protocol.QUIT);
            closeQuietly();
        }
    }

    private void closeQuietly() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
            // bỏ qua
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public String getUsername() {
        return username;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }
}
