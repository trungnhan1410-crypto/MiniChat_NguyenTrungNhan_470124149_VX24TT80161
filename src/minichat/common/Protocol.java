/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.common;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Giao thức trao đổi giữa MiniChat Client và MiniChat Server.
 *
 * Mỗi thông điệp là MỘT dòng văn bản mã hóa UTF-8, các trường cách nhau bởi dấu '|':
 *
 *     LỆNH|tham_số_1|tham_số_2|...
 *
 * Nội dung tin nhắn luôn là trường cuối cùng nên vẫn được phép chứa ký tự '|'.
 * Tên người dùng và tên nhóm chỉ gồm chữ, số, '_', '.', '-' (không chứa '|', ',' hay ':').
 */
public final class Protocol {

    /** Cổng mặc định của MiniChat Server. */
    public static final int DEFAULT_PORT = 5050;

    /** Độ dài tối đa của một tin nhắn. */
    public static final int MAX_MESSAGE_LENGTH = 1000;

    // ---------------- Thông tin sinh viên thực hiện ----------------
    public static final String STUDENT_NAME = "Nguyễn Trung Nhân";
    public static final String STUDENT_ID = "470124149";
    public static final String STUDENT_CLASS = "VX24TT80161";
    /** Dòng thông tin sinh viên hiển thị trên giao diện và nhật ký server. */
    public static final String STUDENT_INFO =
            "Sinh viên: " + STUDENT_NAME + " - MSSV: " + STUDENT_ID + " - Lớp: " + STUDENT_CLASS;

    // ---------------- Lệnh Client -> Server ----------------
    public static final String LOGIN = "LOGIN";       // LOGIN|tên
    public static final String CREATE = "CREATE";     // CREATE|nhóm
    public static final String JOIN = "JOIN";         // JOIN|nhóm
    public static final String LEAVE = "LEAVE";       // LEAVE|nhóm
    public static final String ALL = "ALL";           // ALL|nội dung               (chat chung)
    public static final String GROUP = "GROUP";       // GROUP|nhóm|nội dung        (chat nhóm)
    public static final String PRIVATE = "PRIVATE";   // PRIVATE|người nhận|nội dung (chat riêng)
    public static final String LIST = "LIST";         // LIST  (xin danh sách user và nhóm)
    public static final String QUIT = "QUIT";         // QUIT  (thoát)

    // ---------------- Lệnh Server -> Client ----------------
    public static final String LOGIN_OK = "LOGIN_OK";       // LOGIN_OK|tên
    public static final String LOGIN_FAIL = "LOGIN_FAIL";   // LOGIN_FAIL|lý do
    public static final String MSG_ALL = "MSG_ALL";         // MSG_ALL|người gửi|nội dung
    public static final String MSG_GROUP = "MSG_GROUP";     // MSG_GROUP|nhóm|người gửi|nội dung
    public static final String MSG_PRIVATE = "MSG_PRIVATE"; // MSG_PRIVATE|người gửi|người nhận|nội dung
    public static final String USERS = "USERS";             // USERS|An,Bình,Cường
    public static final String GROUPS = "GROUPS";           // GROUPS|CNTT:2,DoAn:1
    public static final String JOINED = "JOINED";           // JOINED|nhóm
    public static final String LEFT = "LEFT";               // LEFT|nhóm
    public static final String MEMBERS = "MEMBERS";         // MEMBERS|nhóm|An,Bình
    public static final String INFO = "INFO";               // INFO|thông báo chung
    public static final String GROUP_INFO = "GROUP_INFO";   // GROUP_INFO|nhóm|thông báo trong nhóm
    public static final String ERROR = "ERROR";             // ERROR|nội dung lỗi

    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L}\\p{N}_.\\-]{1,20}");

    private Protocol() {
    }

    /** Ghép lệnh và các tham số thành một dòng thông điệp. */
    public static String build(String command, String... args) {
        StringBuilder sb = new StringBuilder(command);
        for (String arg : args) {
            sb.append('|').append(clean(arg));
        }
        return sb.toString();
    }

    /** Lấy tên lệnh (trường đầu tiên) của một dòng thông điệp. */
    public static String command(String line) {
        int i = line.indexOf('|');
        return i < 0 ? line.trim() : line.substring(0, i).trim();
    }

    /**
     * Tách dòng thông điệp thành đúng {@code count} trường (trường cuối giữ nguyên phần còn lại).
     * Nếu thiếu trường thì các trường còn thiếu là chuỗi rỗng.
     */
    public static String[] fields(String line, int count) {
        String[] parts = line.split("\\|", count);
        if (parts.length < count) {
            String[] padded = Arrays.copyOf(parts, count);
            for (int i = parts.length; i < count; i++) {
                padded[i] = "";
            }
            return padded;
        }
        return parts;
    }

    /** Kiểm tra tên người dùng / tên nhóm hợp lệ: 1-20 ký tự gồm chữ, số, '_', '.', '-'. */
    public static boolean isValidName(String name) {
        return name != null && NAME_PATTERN.matcher(name).matches();
    }

    /** Bỏ ký tự xuống dòng để mỗi thông điệp luôn nằm trên một dòng. */
    public static String clean(String s) {
        return s == null ? "" : s.replace('\r', ' ').replace('\n', ' ');
    }
}
