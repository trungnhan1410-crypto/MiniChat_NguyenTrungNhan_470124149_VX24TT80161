/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.server;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Một nhóm chat trên server: tên nhóm, người tạo và danh sách thành viên.
 * Danh sách thành viên dùng tập hợp an toàn đa luồng vì nhiều ClientHandler
 * có thể đọc/ghi cùng lúc.
 */
public class Group {

    private final String name;
    private final String creator;
    private final LocalDateTime createdAt = LocalDateTime.now();
    private final Set<String> members = ConcurrentHashMap.newKeySet();

    public Group(String name, String creator) {
        this.name = name;
        this.creator = creator;
    }

    public String getName() {
        return name;
    }

    public String getCreator() {
        return creator;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** @return true nếu thêm mới, false nếu user đã ở trong nhóm. */
    public boolean addMember(String username) {
        return members.add(username);
    }

    /** @return true nếu đã xóa, false nếu user không ở trong nhóm. */
    public boolean removeMember(String username) {
        return members.remove(username);
    }

    public boolean hasMember(String username) {
        return members.contains(username);
    }

    public boolean isEmpty() {
        return members.isEmpty();
    }

    public int size() {
        return members.size();
    }

    /** Bản sao danh sách thành viên, sắp xếp theo tên (không phân biệt hoa thường). */
    public Set<String> getMembers() {
        Set<String> copy = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        copy.addAll(members);
        return copy;
    }
}
