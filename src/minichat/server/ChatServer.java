/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import minichat.common.Protocol;

/**
 * MiniChat Server.
 *
 * - Luôn ở trạng thái sẵn sàng, chờ và chấp nhận kết nối từ client (ServerSocket.accept).
 * - Quản lý danh sách kết nối (clients) và danh sách nhóm (groups).
 * - Phân phối tin nhắn: chat chung, chat nhóm, chat riêng.
 *
 * Chạy: java minichat.server.ChatServer [cổng]   (mặc định 5050)
 */
public class ChatServer {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int port;
    /** Danh sách kết nối: khóa = tên user viết thường, giá trị = luồng phục vụ client. */
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();
    /** Danh sách nhóm đang tồn tại: khóa = tên nhóm viết thường. */
    private final Map<String, Group> groups = new ConcurrentHashMap<>();
    /** Khóa dùng chung cho các thao tác tạo / tham gia / rời nhóm. */
    private final Object groupLock = new Object();
    private final ExecutorService pool = Executors.newCachedThreadPool();

    private volatile boolean running;
    private ServerSocket serverSocket;

    public ChatServer(int port) {
        this.port = port;
    }

    public static void main(String[] args) {
        int port = Protocol.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Cổng không hợp lệ, dùng cổng mặc định " + port);
            }
        }
        ChatServer server = new ChatServer(port);
        server.startConsole();
        try {
            server.start();
        } catch (IOException e) {
            System.out.println("Không thể khởi động server tại cổng " + port + ": " + e.getMessage());
        }
    }

    // ======================================================================
    //  Vòng lặp chấp nhận kết nối
    // ======================================================================

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        log("MiniChat Server đã khởi động, đang chờ kết nối tại cổng " + port + " ...");
        log(Protocol.STUDENT_INFO);
        log("Gõ /help để xem các lệnh quản trị.");
        while (running) {
            try {
                Socket socket = serverSocket.accept();          // chờ client kết nối
                log("Kết nối mới từ " + socket.getRemoteSocketAddress());
                pool.execute(new ClientHandler(socket, this));   // mỗi client một luồng
            } catch (SocketException e) {
                if (running) {
                    log("Lỗi socket: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        for (ClientHandler c : clients.values()) {
            c.sendLine(Protocol.build(Protocol.INFO, "Server đang tắt. Hẹn gặp lại!"));
            c.close();
        }
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
            // bỏ qua
        }
        pool.shutdownNow();
        log("Server đã dừng.");
    }

    /** Luồng đọc lệnh quản trị từ cửa sổ console của server. */
    private void startConsole() {
        Thread t = new Thread(() -> {
            try (BufferedReader console = new BufferedReader(new InputStreamReader(System.in))) {
                String cmd;
                while ((cmd = console.readLine()) != null) {
                    switch (cmd.trim().toLowerCase(Locale.ROOT)) {
                        case "/users" -> log("Người dùng trực tuyến (" + clients.size() + "): " + String.join(", ", userNames()));
                        case "/groups" -> printGroups();
                        case "/stop" -> {
                            stop();
                            return;
                        }
                        case "/help" -> log("Lệnh: /users  /groups  /stop");
                        case "" -> { }
                        default -> log("Lệnh không hợp lệ. Gõ /help");
                    }
                }
            } catch (IOException ignored) {
                // không có console
            }
        }, "Server-Console");
        t.setDaemon(true);
        t.start();
    }

    private void printGroups() {
        if (groups.isEmpty()) {
            log("Chưa có nhóm nào.");
            return;
        }
        for (Group g : groups.values()) {
            log("Nhóm " + g.getName() + " (tạo bởi " + g.getCreator() + "): " + String.join(", ", g.getMembers()));
        }
    }

    // ======================================================================
    //  Quản lý người dùng
    // ======================================================================

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Đưa kết nối vào danh sách. @return false nếu tên đã có người dùng. */
    boolean register(String username, ClientHandler handler) {
        return clients.putIfAbsent(key(username), handler) == null;
    }

    void onLoggedIn(ClientHandler h) {
        String name = h.getUsername();
        log(name + " đã đăng nhập từ " + h.getAddress() + ". Số người trực tuyến: " + clients.size());
        h.sendLine(Protocol.build(Protocol.INFO,
                "Chào mừng " + name + " đến với MiniChat! Bạn chưa tham gia nhóm nào. "
                        + "Hãy tham gia một nhóm có sẵn hoặc tạo nhóm mới."));
        broadcastExcept(h, Protocol.build(Protocol.INFO, name + " đã vào phòng chat."));
        broadcast(userListLine());
        h.sendLine(groupListLine());
    }

    /** Xóa kết nối khỏi danh sách và khỏi mọi nhóm khi client thoát. */
    void unregister(ClientHandler h) {
        String name = h.getUsername();
        if (name == null || !clients.remove(key(name), h)) {
            log("Kết nối " + h.getAddress() + " đã đóng.");
            return;
        }
        log(name + " đã thoát. Số người trực tuyến: " + clients.size());
        boolean groupChanged = false;
        synchronized (groupLock) {
            for (Group g : new ArrayList<>(groups.values())) {
                if (g.removeMember(name)) {
                    groupChanged = true;
                    afterMemberLeft(g, name + " đã thoát khỏi phòng chat.");
                }
            }
        }
        broadcast(Protocol.build(Protocol.INFO, name + " đã rời phòng chat."));
        broadcast(userListLine());
        if (groupChanged) {
            broadcast(groupListLine());
        }
    }

    private Set<String> userNames() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (ClientHandler c : clients.values()) {
            String n = c.getUsername();
            if (n != null) {
                names.add(n);
            }
        }
        return names;
    }

    String userListLine() {
        return Protocol.build(Protocol.USERS, String.join(",", userNames()));
    }

    String groupListLine() {
        List<String> items = new ArrayList<>();
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Group g : groups.values()) {
            names.add(g.getName());
        }
        for (String n : names) {
            Group g = groups.get(key(n));
            if (g != null) {
                items.add(g.getName() + ":" + g.size());
            }
        }
        return Protocol.build(Protocol.GROUPS, String.join(",", items));
    }

    // ======================================================================
    //  Quản lý nhóm
    // ======================================================================

    /** Tạo nhóm mới và thêm người tạo vào nhóm. */
    void createGroup(ClientHandler h, String groupName) {
        String user = h.getUsername();
        if (!Protocol.isValidName(groupName)) {
            h.sendError("Tên nhóm không hợp lệ (1-20 ký tự, chỉ gồm chữ, số, _ . -).");
            return;
        }
        Group g;
        synchronized (groupLock) {
            if (groups.containsKey(key(groupName))) {
                h.sendError("Nhóm '" + groupName + "' đã tồn tại, hãy chọn Tham gia.");
                return;
            }
            g = new Group(groupName, user);
            g.addMember(user);
            groups.put(key(groupName), g);
        }
        log(user + " đã tạo nhóm " + groupName);
        h.sendLine(Protocol.build(Protocol.JOINED, g.getName()));
        sendToGroup(g, Protocol.build(Protocol.GROUP_INFO, g.getName(), user + " đã tạo nhóm " + g.getName() + "."));
        sendMembers(g);
        broadcast(groupListLine());
    }

    /** Thêm user vào một nhóm có sẵn. */
    void joinGroup(ClientHandler h, String groupName) {
        String user = h.getUsername();
        Group g;
        synchronized (groupLock) {
            g = groups.get(key(groupName));
            if (g == null) {
                h.sendError("Nhóm '" + groupName + "' không tồn tại.");
                return;
            }
            if (!g.addMember(user)) {
                h.sendError("Bạn đã ở trong nhóm " + g.getName() + ".");
                return;
            }
        }
        log(user + " đã tham gia nhóm " + g.getName());
        h.sendLine(Protocol.build(Protocol.JOINED, g.getName()));
        sendToGroup(g, Protocol.build(Protocol.GROUP_INFO, g.getName(), user + " đã tham gia nhóm."));
        sendMembers(g);
        broadcast(groupListLine());
    }

    /** Đưa user ra khỏi nhóm; nhóm không còn ai sẽ bị xóa. */
    void leaveGroup(ClientHandler h, String groupName) {
        String user = h.getUsername();
        Group g;
        synchronized (groupLock) {
            g = groups.get(key(groupName));
            if (g == null || !g.removeMember(user)) {
                h.sendError("Bạn không ở trong nhóm '" + groupName + "'.");
                return;
            }
            afterMemberLeft(g, user + " đã rời nhóm.");
        }
        log(user + " đã rời nhóm " + g.getName());
        h.sendLine(Protocol.build(Protocol.LEFT, g.getName()));
        broadcast(groupListLine());
    }

    /** Gọi khi đang giữ groupLock, sau khi một thành viên rời nhóm. */
    private void afterMemberLeft(Group g, String notice) {
        if (g.isEmpty()) {
            groups.remove(key(g.getName()));
            log("Nhóm " + g.getName() + " không còn thành viên nên đã được xóa.");
        } else {
            sendToGroup(g, Protocol.build(Protocol.GROUP_INFO, g.getName(), notice));
            sendMembers(g);
        }
    }

    private void sendMembers(Group g) {
        sendToGroup(g, Protocol.build(Protocol.MEMBERS, g.getName(), String.join(",", g.getMembers())));
    }

    // ======================================================================
    //  Phân phối tin nhắn
    // ======================================================================

    /** Chat chung: gửi cho tất cả user đang kết nối. */
    void broadcastMessage(ClientHandler from, String text) {
        broadcast(Protocol.build(Protocol.MSG_ALL, from.getUsername(), text));
    }

    /** Chat nhóm: gửi cho mọi thành viên của nhóm, người gửi phải là thành viên. */
    void sendGroupMessage(ClientHandler from, String groupName, String text) {
        Group g = groups.get(key(groupName));
        if (g == null) {
            from.sendError("Nhóm '" + groupName + "' không tồn tại.");
            return;
        }
        if (!g.hasMember(from.getUsername())) {
            from.sendError("Bạn chưa tham gia nhóm " + g.getName() + ".");
            return;
        }
        sendToGroup(g, Protocol.build(Protocol.MSG_GROUP, g.getName(), from.getUsername(), text));
    }

    /** Chat riêng: gửi cho đúng một user, đồng thời gửi lại cho người gửi để hiển thị. */
    void sendPrivateMessage(ClientHandler from, String toName, String text) {
        ClientHandler to = clients.get(key(toName));
        if (to == null) {
            from.sendError("Người dùng '" + toName + "' hiện không trực tuyến.");
            return;
        }
        if (to == from) {
            from.sendError("Không thể chat riêng với chính mình.");
            return;
        }
        String line = Protocol.build(Protocol.MSG_PRIVATE, from.getUsername(), to.getUsername(), text);
        to.sendLine(line);
        from.sendLine(line);
    }

    private void sendToGroup(Group g, String line) {
        for (String member : g.getMembers()) {
            ClientHandler c = clients.get(key(member));
            if (c != null) {
                c.sendLine(line);
            }
        }
    }

    private void broadcast(String line) {
        for (ClientHandler c : clients.values()) {
            c.sendLine(line);
        }
    }

    private void broadcastExcept(ClientHandler except, String line) {
        for (ClientHandler c : clients.values()) {
            if (c != except) {
                c.sendLine(line);
            }
        }
    }

    void log(String message) {
        System.out.println("[" + LocalTime.now().format(TIME) + "] " + message);
    }
}
