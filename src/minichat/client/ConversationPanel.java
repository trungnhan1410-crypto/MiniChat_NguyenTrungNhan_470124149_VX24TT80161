/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Một cuộc hội thoại hiển thị trong một tab: chat chung, một nhóm, hoặc chat riêng với một người.
 */
public class ConversationPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    public enum Type { ALL, GROUP, PRIVATE }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Color MINE = new Color(0x1565C0);
    private static final Color OTHER = new Color(0x2E7D32);
    private static final Color SYSTEM = new Color(0x757575);
    private static final Color ERROR = new Color(0xC62828);

    private final Type type;
    private final String target;
    private final JTextPane pane = new JTextPane();
    private final JLabel header = new JLabel();
    private int unread;

    public ConversationPanel(Type type, String target) {
        super(new BorderLayout());
        this.type = type;
        this.target = target;

        pane.setEditable(false);
        pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        pane.setName("messages");

        header.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        header.setFont(header.getFont().deriveFont(Font.PLAIN, 12f));
        header.setForeground(new Color(0x455A64));
        switch (type) {
            case ALL -> header.setText("Chat chung: tin nhắn được gửi đến tất cả người dùng đang trực tuyến");
            case GROUP -> header.setText("Nhóm " + target);
            case PRIVATE -> header.setText("Chat riêng với " + target);
        }

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(pane), BorderLayout.CENTER);
    }

    public Type getType() {
        return type;
    }

    public String getTarget() {
        return target;
    }

    /** Tiêu đề tab, kèm số tin chưa đọc nếu có. */
    public String getTitle() {
        String base = switch (type) {
            case ALL -> "Chat chung";
            case GROUP -> "Nhóm: " + target;
            case PRIVATE -> "Riêng: " + target;
        };
        return unread > 0 ? base + " (" + unread + ")" : base;
    }

    public void setHeader(String text) {
        header.setText(text);
    }

    public void addUnread() {
        unread++;
    }

    public void clearUnread() {
        unread = 0;
    }

    /** Thêm một tin nhắn: [giờ] Người gửi: nội dung. */
    public void appendMessage(String from, String text, boolean mine) {
        append("[" + LocalTime.now().format(TIME) + "] ", SYSTEM, false, false);
        append(from + ": ", mine ? MINE : OTHER, true, false);
        append(text + "\n", Color.BLACK, false, false);
    }

    /** Thêm một tin nhắn riêng, ghi rõ chiều gửi. */
    public void appendPrivate(String from, String to, String text, boolean mine) {
        append("[" + LocalTime.now().format(TIME) + "] ", SYSTEM, false, false);
        append(from + " → " + to + ": ", mine ? MINE : OTHER, true, false);
        append(text + "\n", Color.BLACK, false, false);
    }

    public void appendSystem(String text) {
        append("[" + LocalTime.now().format(TIME) + "] " + text + "\n", SYSTEM, false, true);
    }

    public void appendError(String text) {
        append("[" + LocalTime.now().format(TIME) + "] Lỗi: " + text + "\n", ERROR, true, false);
    }

    private void append(String s, Color color, boolean bold, boolean italic) {
        SimpleAttributeSet attr = new SimpleAttributeSet();
        StyleConstants.setForeground(attr, color);
        StyleConstants.setBold(attr, bold);
        StyleConstants.setItalic(attr, italic);
        StyledDocument doc = pane.getStyledDocument();
        try {
            doc.insertString(doc.getLength(), s, attr);
        } catch (BadLocationException ignored) {
            // không xảy ra khi chèn vào cuối văn bản
        }
        pane.setCaretPosition(doc.getLength());
    }
}
