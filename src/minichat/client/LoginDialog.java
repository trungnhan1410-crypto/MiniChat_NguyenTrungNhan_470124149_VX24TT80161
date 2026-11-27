/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import minichat.common.Protocol;

/**
 * Hộp thoại đăng nhập: nhập địa chỉ server, cổng và tên hiển thị.
 * Việc kết nối chạy trên luồng nền (SwingWorker) để giao diện không bị treo.
 */
public class LoginDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    /** Hàm thực hiện kết nối, do ChatClientGUI cung cấp. */
    @FunctionalInterface
    public interface Connector {
        void connect(String host, int port, String name) throws IOException;
    }

    private static final Color ERROR_COLOR = new Color(0xC62828);

    private final Connector connector;
    private final JTextField txtHost = new JTextField(16);
    private final JTextField txtPort = new JTextField(16);
    private final JTextField txtName = new JTextField(16);
    private final JLabel lblStatus = new JLabel(" ");
    private final JButton btnConnect = new JButton("Kết nối");
    private final JButton btnExit = new JButton("Thoát");
    private boolean succeeded;

    public LoginDialog(JFrame owner, Connector connector, String host, int port, String name) {
        super(owner, "MiniChat - Đăng nhập", true);
        this.connector = connector;

        txtHost.setText(host);
        txtPort.setText(String.valueOf(port));
        txtName.setText(name);
        txtHost.setName("txtHost");
        txtPort.setName("txtPort");
        txtName.setName("txtName");
        btnConnect.setName("btnConnect");

        JLabel title = new JLabel("MiniChat");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        title.setForeground(new Color(0x1565C0));
        JLabel subtitle = new JLabel("Ứng dụng chat Client/Server - Java Socket");
        JLabel student = new JLabel("<html>Sinh viên: <b>" + Protocol.STUDENT_NAME + "</b><br>MSSV: "
                + Protocol.STUDENT_ID + " - Lớp: " + Protocol.STUDENT_CLASS + "</html>");
        student.setName("lblStudent");
        student.setFont(student.getFont().deriveFont(Font.PLAIN, 11.5f));
        student.setForeground(new Color(0x455A64));
        student.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));

        JPanel head = new JPanel(new GridBagLayout());
        GridBagConstraints h = new GridBagConstraints();
        h.gridx = 0;
        h.weightx = 1.0;
        h.anchor = GridBagConstraints.WEST;
        head.add(title, h);
        head.add(subtitle, h);
        head.add(student, h);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        addRow(form, c, 0, "Địa chỉ server:", txtHost);
        addRow(form, c, 1, "Cổng:", txtPort);
        addRow(form, c, 2, "Tên của bạn:", txtName);
        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 2;
        lblStatus.setName("lblStatus");
        lblStatus.setPreferredSize(new Dimension(330, 36));
        lblStatus.setVerticalAlignment(JLabel.TOP);
        form.add(lblStatus, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(btnConnect);
        buttons.add(btnExit);

        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));
        root.add(head, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);

        btnConnect.addActionListener(e -> doConnect());
        btnExit.addActionListener(e -> dispose());
        txtName.addActionListener(e -> doConnect());
        getRootPane().setDefaultButton(btnConnect);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private static void addRow(JPanel form, GridBagConstraints c, int row, String label, JTextField field) {
        c.gridwidth = 1;
        c.gridx = 0;
        c.gridy = row;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        form.add(field, c);
    }

    private void doConnect() {
        String host = txtHost.getText().trim();
        String name = txtName.getText().trim();
        int port;
        try {
            port = Integer.parseInt(txtPort.getText().trim());
        } catch (NumberFormatException e) {
            setStatus("Cổng phải là số.", ERROR_COLOR);
            return;
        }
        if (host.isEmpty() || name.isEmpty()) {
            setStatus("Vui lòng nhập đầy đủ địa chỉ server và tên.", ERROR_COLOR);
            return;
        }

        setControlsEnabled(false);
        setStatus("Đang kết nối tới " + host + ":" + port + " ...", new Color(0x455A64));

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                connector.connect(host, port, name);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    succeeded = true;
                    dispose();
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String msg = cause.getMessage();
                    if (cause instanceof java.net.ConnectException) {
                        msg = "Không kết nối được tới server. Hãy kiểm tra server đã chạy chưa.";
                    }
                    setStatus(msg, ERROR_COLOR);
                    setControlsEnabled(true);
                    txtName.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void setStatus(String text, Color color) {
        lblStatus.setForeground(color);
        lblStatus.setText("<html>" + text + "</html>");
    }

    private void setControlsEnabled(boolean enabled) {
        txtHost.setEnabled(enabled);
        txtPort.setEnabled(enabled);
        txtName.setEnabled(enabled);
        btnConnect.setEnabled(enabled);
    }

    /** @return true nếu đăng nhập thành công. */
    public boolean isSucceeded() {
        return succeeded;
    }
}
