/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import minichat.common.Protocol;

/**
 * MiniChat Client - phiên bản không giao diện, chạy trong cửa sổ lệnh (cmd).
 *
 * Chạy: java minichat.client.ConsoleClient [server] [cổng] [tên]
 */
public class ConsoleClient implements ChatListener {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ChatClient client = new ChatClient(this);
    private volatile List<String> users = new ArrayList<>();
    private volatile Map<String, Integer> groups = new LinkedHashMap<>();

    public static void main(String[] args) throws IOException {
        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("MiniChat Console Client  |  " + Protocol.STUDENT_INFO);
        String host = args.length > 0 ? args[0] : ask(console, "Địa chỉ server [localhost]: ", "localhost");
        int port = Protocol.DEFAULT_PORT;
        String portText = args.length > 1 ? args[1] : ask(console, "Cổng [" + port + "]: ", String.valueOf(port));
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            System.out.println("Cổng không hợp lệ, dùng cổng " + port);
        }

        ConsoleClient app = new ConsoleClient();
        String name = args.length > 2 ? args[2] : null;
        while (true) {
            if (name == null) {
                name = ask(console, "Tên của bạn: ", "");
            }
            try {
                app.client.connect(host, port, name);
                break;
            } catch (IOException e) {
                System.out.println("Đăng nhập thất bại: " + e.getMessage());
                if (e instanceof java.net.ConnectException) {
                    return;
                }
                name = null; // hỏi lại tên
            }
        }
        System.out.println("Đã kết nối tới " + host + ":" + port + " với tên " + app.client.getUsername());
        printHelp();
        app.loop(console);
    }

    private static String ask(BufferedReader console, String prompt, String def) throws IOException {
        System.out.print(prompt);
        String s = console.readLine();
        return (s == null || s.isBlank()) ? def : s.trim();
    }

    private static void printHelp() {
        System.out.println("""
                ------------------------------------------------------------
                 Gõ nội dung rồi Enter        : chat chung (gửi cho mọi người)
                 /create <nhóm>               : tạo nhóm mới
                 /join <nhóm>                 : tham gia nhóm có sẵn
                 /leave <nhóm>                : rời nhóm
                 /g <nhóm> <nội dung>         : chat nhóm
                 /pm <người nhận> <nội dung>  : chat riêng
                 /users  /groups              : xem người dùng / nhóm
                 /help                        : xem hướng dẫn
                 /quit                        : thoát
                ------------------------------------------------------------""");
    }

    private void loop(BufferedReader console) throws IOException {
        String line;
        while (client.isConnected() && (line = console.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (!line.startsWith("/")) {
                client.sendPublic(line);
                continue;
            }
            String[] p = line.split("\\s+", 3);
            String cmd = p[0].toLowerCase();
            switch (cmd) {
                case "/create" -> withArg(p, 2, () -> client.createGroup(p[1]));
                case "/join" -> withArg(p, 2, () -> client.joinGroup(p[1]));
                case "/leave" -> withArg(p, 2, () -> client.leaveGroup(p[1]));
                case "/g" -> withArg(p, 3, () -> client.sendGroup(p[1], p[2]));
                case "/pm" -> withArg(p, 3, () -> client.sendPrivate(p[1], p[2]));
                case "/users" -> print("Người dùng trực tuyến (" + users.size() + "): " + String.join(", ", users));
                case "/groups" -> print(groups.isEmpty() ? "Chưa có nhóm nào." : "Các nhóm: " + formatGroups());
                case "/help" -> printHelp();
                case "/quit" -> {
                    client.disconnect();
                    System.out.println("Đã thoát MiniChat.");
                    return;
                }
                default -> print("Lệnh không hợp lệ. Gõ /help để xem hướng dẫn.");
            }
        }
    }

    private void withArg(String[] parts, int needed, Runnable action) {
        if (parts.length < needed) {
            print("Thiếu tham số. Gõ /help để xem cú pháp.");
        } else {
            action.run();
        }
    }

    private String formatGroups() {
        StringBuilder sb = new StringBuilder();
        groups.forEach((g, n) -> sb.append(sb.length() > 0 ? ", " : "").append(g).append(" (").append(n).append(")"));
        return sb.toString();
    }

    private static void print(String s) {
        System.out.println("[" + LocalTime.now().format(TIME) + "] " + s);
    }

    // ---------------- Sự kiện từ server ----------------

    @Override
    public void onPublicMessage(String from, String text) {
        print("[Chung] " + from + ": " + text);
    }

    @Override
    public void onGroupMessage(String group, String from, String text) {
        print("[Nhóm " + group + "] " + from + ": " + text);
    }

    @Override
    public void onPrivateMessage(String from, String to, String text) {
        print("[Riêng] " + from + " -> " + to + ": " + text);
    }

    @Override
    public void onUserList(List<String> list) {
        users = list;
    }

    @Override
    public void onGroupList(Map<String, Integer> map) {
        groups = map;
    }

    @Override
    public void onJoinedGroup(String group) {
        print("*** Bạn đã vào nhóm " + group + ". Gửi tin: /g " + group + " <nội dung>");
    }

    @Override
    public void onLeftGroup(String group) {
        print("*** Bạn đã rời nhóm " + group);
    }

    @Override
    public void onGroupMembers(String group, List<String> members) {
        print("*** Thành viên nhóm " + group + ": " + String.join(", ", members));
    }

    @Override
    public void onInfo(String text) {
        print("*** " + text);
    }

    @Override
    public void onGroupInfo(String group, String text) {
        print("*** [Nhóm " + group + "] " + text);
    }

    @Override
    public void onError(String text) {
        print("!!! Lỗi: " + text);
    }

    @Override
    public void onDisconnected() {
        print("!!! Mất kết nối tới server. Nhấn Enter để thoát.");
    }
}
