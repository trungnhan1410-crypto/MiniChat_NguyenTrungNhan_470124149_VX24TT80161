/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import minichat.common.Protocol;

/**
 * MiniChat Client - phiên bản có giao diện (Java Swing).
 *
 * Bố cục cửa sổ:
 *  - Giữa: các tab hội thoại (Chat chung, Nhóm: ..., Riêng: ...) và ô nhập tin nhắn.
 *  - Phải: danh sách người dùng trực tuyến (nhấp đôi để chat riêng) và danh sách nhóm
 *          kèm các nút Tạo nhóm / Tham gia / Rời nhóm.
 *  - Dưới: thanh trạng thái kết nối.
 *
 * Chạy: java minichat.client.ChatClientGUI [server] [cổng] [tên]
 */
public class ChatClientGUI extends JFrame implements ChatListener {

    private static final long serialVersionUID = 1L;

    private final ChatClient client = new ChatClient(this);

    private final JTabbedPane tabs = new JTabbedPane();
    private final ConversationPanel allPanel = new ConversationPanel(ConversationPanel.Type.ALL, null);
    private final Map<String, ConversationPanel> groupPanels = new HashMap<>();
    private final Map<String, ConversationPanel> privatePanels = new HashMap<>();

    private final DefaultListModel<String> userModel = new DefaultListModel<>();
    private final JList<String> userList = new JList<>(userModel);
    private final JLabel lblUsers = new JLabel("Người dùng trực tuyến");

    private final DefaultListModel<String> groupModel = new DefaultListModel<>();
    private final Map<String, Integer> groupSizes = new HashMap<>();
    private final JList<String> groupList = new JList<>(groupModel);
    private final Set<String> joinedGroups = new HashSet<>();

    private final JTextField txtMessage = new JTextField();
    private final JButton btnSend = new JButton("Gửi");
    private final JTextField txtGroup = new JTextField();
    private final JButton btnCreate = new JButton("Tạo nhóm");
    private final JButton btnJoin = new JButton("Tham gia");
    private final JButton btnLeave = new JButton("Rời nhóm");
    private final JLabel lblStatus = new JLabel(" ");

    public ChatClientGUI() {
        super("MiniChat Client  |  " + Protocol.STUDENT_INFO);
        buildUi();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                client.disconnect();
            }
        });
        setSize(920, 600);
        setMinimumSize(new Dimension(760, 480));
        setLocationRelativeTo(null);
    }

    // ======================================================================
    //  Dựng giao diện
    // ======================================================================

    private void buildUi() {
        // --- Khu vực hội thoại ---
        tabs.addTab(allPanel.getTitle(), allPanel);
        tabs.addChangeListener(e -> {
            Component c = tabs.getSelectedComponent();
            if (c instanceof ConversationPanel p) {
                p.clearUnread();
                refreshTitle(p);
            }
            txtMessage.requestFocusInWindow();
        });

        txtMessage.setName("txtMessage");
        btnSend.setName("btnSend");
        txtMessage.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        txtMessage.addActionListener(e -> sendMessage());
        btnSend.addActionListener(e -> sendMessage());
        JPanel inputBar = new JPanel(new BorderLayout(6, 0));
        inputBar.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        inputBar.add(txtMessage, BorderLayout.CENTER);
        inputBar.add(btnSend, BorderLayout.EAST);

        JPanel center = new JPanel(new BorderLayout());
        center.add(tabs, BorderLayout.CENTER);
        center.add(inputBar, BorderLayout.SOUTH);

        // --- Danh sách người dùng ---
        userList.setName("userList");
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                String name = String.valueOf(value);
                String text = name.equals(client.getUsername()) ? name + " (bạn)" : name;
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });
        userList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    String user = userList.getSelectedValue();
                    if (user != null) {
                        openPrivateChat(user);
                    }
                }
            }
        });
        JLabel userHint = hint("Nhấp đôi vào tên để chat riêng");
        JPanel usersPanel = new JPanel(new BorderLayout(0, 4));
        usersPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        lblUsers.setFont(lblUsers.getFont().deriveFont(Font.BOLD));
        usersPanel.add(lblUsers, BorderLayout.NORTH);
        usersPanel.add(new JScrollPane(userList), BorderLayout.CENTER);
        usersPanel.add(userHint, BorderLayout.SOUTH);

        // --- Danh sách nhóm ---
        groupList.setName("groupList");
        groupList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        groupList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                String name = String.valueOf(value);
                boolean joined = joinedGroups.contains(name);
                String text = name + " (" + groupSizes.getOrDefault(name, 0) + " người)"
                        + (joined ? " - đã tham gia" : "");
                JLabel l = (JLabel) super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
                l.setFont(l.getFont().deriveFont(joined ? Font.BOLD : Font.PLAIN));
                return l;
            }
        });
        groupList.addListSelectionListener(e -> {
            String g = groupList.getSelectedValue();
            if (g != null) {
                txtGroup.setText(g);
            }
        });
        groupList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                String g = groupList.getSelectedValue();
                if (e.getClickCount() == 2 && g != null) {
                    if (joinedGroups.contains(g)) {
                        tabs.setSelectedComponent(groupPanels.get(g));
                    } else {
                        client.joinGroup(g);
                    }
                }
            }
        });

        txtGroup.setName("txtGroup");
        btnCreate.setName("btnCreate");
        btnJoin.setName("btnJoin");
        btnLeave.setName("btnLeave");
        btnCreate.addActionListener(e -> createGroup());
        btnJoin.addActionListener(e -> joinGroup());
        btnLeave.addActionListener(e -> leaveGroup());

        JPanel groupButtons = new JPanel(new GridLayout(1, 3, 4, 0));
        for (JButton b : new JButton[]{btnCreate, btnJoin, btnLeave}) {
            b.setMargin(new Insets(2, 4, 2, 4));
            groupButtons.add(b);
        }
        JPanel groupNameRow = new JPanel(new BorderLayout(6, 0));
        groupNameRow.add(new JLabel("Tên nhóm:"), BorderLayout.WEST);
        groupNameRow.add(txtGroup, BorderLayout.CENTER);
        JPanel groupControls = new JPanel(new GridLayout(2, 1, 0, 4));
        groupControls.add(groupNameRow);
        groupControls.add(groupButtons);

        JLabel lblGroups = new JLabel("Các nhóm trên server");
        lblGroups.setFont(lblGroups.getFont().deriveFont(Font.BOLD));
        JPanel groupsPanel = new JPanel(new BorderLayout(0, 4));
        groupsPanel.add(lblGroups, BorderLayout.NORTH);
        groupsPanel.add(new JScrollPane(groupList), BorderLayout.CENTER);
        groupsPanel.add(groupControls, BorderLayout.SOUTH);

        JPanel side = new JPanel(new GridLayout(2, 1, 0, 8));
        side.setPreferredSize(new Dimension(290, 0));
        side.add(usersPanel);
        side.add(groupsPanel);

        // --- Thanh trạng thái ---
        lblStatus.setForeground(new Color(0x455A64));
        JLabel lblStudent = new JLabel(Protocol.STUDENT_INFO);
        lblStudent.setName("lblStudent");
        lblStudent.setForeground(new Color(0x455A64));
        JPanel statusBar = new JPanel(new BorderLayout(12, 0));
        statusBar.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 2));
        statusBar.add(lblStatus, BorderLayout.CENTER);
        statusBar.add(lblStudent, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout(10, 0));
        root.setBorder(BorderFactory.createEmptyBorder(8, 8, 6, 8));
        root.add(center, BorderLayout.CENTER);
        root.add(side, BorderLayout.EAST);
        root.add(statusBar, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(Font.ITALIC, 11f));
        l.setForeground(new Color(0x757575));
        return l;
    }

    // ======================================================================
    //  Hành động của người dùng
    // ======================================================================

    /** Kết nối và đăng nhập (được LoginDialog gọi trên luồng nền). */
    public void connect(String host, int port, String name) throws IOException {
        client.connect(host, port, name);
        SwingUtilities.invokeLater(() -> {
            setTitle("MiniChat - " + client.getUsername() + "  |  " + Protocol.STUDENT_INFO);
            lblStatus.setText("Đã kết nối tới " + host + ":" + port + "  |  Tên đăng nhập: " + client.getUsername());
        });
    }

    private void sendMessage() {
        String text = txtMessage.getText().trim();
        if (text.isEmpty() || !client.isConnected()) {
            return;
        }
        ConversationPanel p = currentPanel();
        switch (p.getType()) {
            case ALL -> client.sendPublic(text);
            case GROUP -> client.sendGroup(p.getTarget(), text);
            case PRIVATE -> client.sendPrivate(p.getTarget(), text);
        }
        txtMessage.setText("");
        txtMessage.requestFocusInWindow();
    }

    private String groupNameInput() {
        String g = txtGroup.getText().trim();
        if (!Protocol.isValidName(g)) {
            currentPanel().appendError("Tên nhóm không hợp lệ (1-20 ký tự, chỉ gồm chữ, số, _ . -).");
            return null;
        }
        return g;
    }

    private void createGroup() {
        String g = groupNameInput();
        if (g != null) {
            client.createGroup(g);
            txtGroup.setText("");
        }
    }

    private void joinGroup() {
        String g = groupNameInput();
        if (g != null) {
            client.joinGroup(g);
        }
    }

    private void leaveGroup() {
        String g = txtGroup.getText().trim();
        if (g.isEmpty() && currentPanel().getType() == ConversationPanel.Type.GROUP) {
            g = currentPanel().getTarget(); // mặc định rời nhóm đang mở
        }
        if (!g.isEmpty()) {
            client.leaveGroup(g);
        }
    }

    /** Mở (hoặc chuyển tới) tab chat riêng với một người. */
    public void openPrivateChat(String user) {
        if (user.equals(client.getUsername())) {
            currentPanel().appendError("Không thể chat riêng với chính mình.");
            return;
        }
        tabs.setSelectedComponent(privatePanel(user));
    }

    private ConversationPanel privatePanel(String user) {
        return privatePanels.computeIfAbsent(user, u -> {
            ConversationPanel p = new ConversationPanel(ConversationPanel.Type.PRIVATE, u);
            tabs.addTab(p.getTitle(), p);
            return p;
        });
    }

    private ConversationPanel currentPanel() {
        return (ConversationPanel) tabs.getSelectedComponent();
    }

    /** Đánh dấu tin chưa đọc nếu tab không đang được mở. */
    private void notifyNew(ConversationPanel p) {
        if (tabs.getSelectedComponent() != p) {
            p.addUnread();
            refreshTitle(p);
        }
    }

    private void refreshTitle(ConversationPanel p) {
        int i = tabs.indexOfComponent(p);
        if (i >= 0) {
            tabs.setTitleAt(i, p.getTitle());
        }
    }

    private boolean isMe(String name) {
        return name.equals(client.getUsername());
    }

    // ======================================================================
    //  Sự kiện từ server (được gọi trên luồng mạng -> chuyển sang luồng giao diện)
    // ======================================================================

    @Override
    public void onPublicMessage(String from, String text) {
        SwingUtilities.invokeLater(() -> {
            allPanel.appendMessage(from, text, isMe(from));
            notifyNew(allPanel);
        });
    }

    @Override
    public void onGroupMessage(String group, String from, String text) {
        SwingUtilities.invokeLater(() -> {
            ConversationPanel p = groupPanels.get(group);
            if (p != null) {
                p.appendMessage(from, text, isMe(from));
                notifyNew(p);
            }
        });
    }

    @Override
    public void onPrivateMessage(String from, String to, String text) {
        SwingUtilities.invokeLater(() -> {
            String other = isMe(from) ? to : from;
            ConversationPanel p = privatePanel(other);
            p.appendPrivate(from, to, text, isMe(from));
            notifyNew(p);
        });
    }

    @Override
    public void onUserList(List<String> users) {
        SwingUtilities.invokeLater(() -> {
            userModel.clear();
            users.forEach(userModel::addElement);
            lblUsers.setText("Người dùng trực tuyến (" + users.size() + ")");
            for (ConversationPanel p : privatePanels.values()) {
                p.setHeader(users.contains(p.getTarget())
                        ? "Chat riêng với " + p.getTarget()
                        : p.getTarget() + " hiện không trực tuyến");
            }
        });
    }

    @Override
    public void onGroupList(Map<String, Integer> groups) {
        SwingUtilities.invokeLater(() -> {
            String selected = groupList.getSelectedValue();
            groupSizes.clear();
            groupSizes.putAll(groups);
            groupModel.clear();
            groups.keySet().forEach(groupModel::addElement);
            if (selected != null && groups.containsKey(selected)) {
                groupList.setSelectedValue(selected, true);
            }
        });
    }

    @Override
    public void onJoinedGroup(String group) {
        SwingUtilities.invokeLater(() -> {
            joinedGroups.add(group);
            ConversationPanel p = groupPanels.computeIfAbsent(group, g -> {
                ConversationPanel np = new ConversationPanel(ConversationPanel.Type.GROUP, g);
                tabs.addTab(np.getTitle(), np);
                return np;
            });
            tabs.setSelectedComponent(p);
            p.appendSystem("Bạn đã vào nhóm " + group + ". Tin nhắn gửi ở tab này chỉ thành viên nhóm nhận được.");
            groupList.repaint();
        });
    }

    @Override
    public void onLeftGroup(String group) {
        SwingUtilities.invokeLater(() -> {
            joinedGroups.remove(group);
            ConversationPanel p = groupPanels.remove(group);
            if (p != null) {
                tabs.remove(p);
            }
            allPanel.appendSystem("Bạn đã rời nhóm " + group + ".");
            groupList.repaint();
        });
    }

    @Override
    public void onGroupMembers(String group, List<String> members) {
        SwingUtilities.invokeLater(() -> {
            ConversationPanel p = groupPanels.get(group);
            if (p != null) {
                p.setHeader("Nhóm " + group + " - thành viên (" + members.size() + "): " + String.join(", ", members));
            }
        });
    }

    @Override
    public void onInfo(String text) {
        SwingUtilities.invokeLater(() -> allPanel.appendSystem(text));
    }

    @Override
    public void onGroupInfo(String group, String text) {
        SwingUtilities.invokeLater(() -> {
            ConversationPanel p = groupPanels.get(group);
            (p != null ? p : allPanel).appendSystem(text);
        });
    }

    @Override
    public void onError(String text) {
        SwingUtilities.invokeLater(() -> currentPanel().appendError(text));
    }

    @Override
    public void onDisconnected() {
        SwingUtilities.invokeLater(() -> {
            lblStatus.setText("Mất kết nối tới server.");
            lblStatus.setForeground(new Color(0xC62828));
            txtMessage.setEnabled(false);
            btnSend.setEnabled(false);
            btnCreate.setEnabled(false);
            btnJoin.setEnabled(false);
            btnLeave.setEnabled(false);
            allPanel.appendError("Mất kết nối tới server.");
            JOptionPane.showMessageDialog(this, "Mất kết nối tới server.", "MiniChat",
                    JOptionPane.WARNING_MESSAGE);
        });
    }

    // ======================================================================
    //  Khởi chạy
    // ======================================================================

    /** Dùng giao diện Nimbus cho đồng nhất trên mọi hệ điều hành. */
    public static void useNimbus() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
        } catch (Exception ignored) {
            // dùng giao diện mặc định
        }
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = Protocol.DEFAULT_PORT;
        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {
                // giữ cổng mặc định
            }
        }
        String name = args.length > 2 ? args[2] : "";
        final int serverPort = port;

        useNimbus();
        SwingUtilities.invokeLater(() -> {
            ChatClientGUI gui = new ChatClientGUI();
            LoginDialog login = new LoginDialog(null, gui::connect, host, serverPort, name);
            login.setVisible(true); // hộp thoại modal: chờ đến khi đóng
            if (login.isSucceeded()) {
                gui.setVisible(true);
            } else {
                gui.dispose();
            }
        });
    }
}
