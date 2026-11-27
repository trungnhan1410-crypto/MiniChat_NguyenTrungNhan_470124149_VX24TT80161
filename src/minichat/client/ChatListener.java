/*
 * Đề án: Xây dựng ứng dụng MiniChat Client/Server bằng Java Socket
 * Học viên: Nguyễn Trung Nhân - MSSV: 470124149 - Lớp: VX24TT80161
 * GVHD: ThS. Ngô Thanh Huy
 */
package minichat.client;

import java.util.List;
import java.util.Map;

/**
 * Các sự kiện mà ChatClient báo lên giao diện (GUI hoặc console)
 * khi nhận được thông điệp từ server.
 */
public interface ChatListener {

    /** Tin nhắn chat chung. */
    void onPublicMessage(String from, String text);

    /** Tin nhắn trong nhóm. */
    void onGroupMessage(String group, String from, String text);

    /** Tin nhắn riêng (from gửi cho to). */
    void onPrivateMessage(String from, String to, String text);

    /** Danh sách người dùng đang trực tuyến. */
    void onUserList(List<String> users);

    /** Danh sách nhóm: tên nhóm -> số thành viên. */
    void onGroupList(Map<String, Integer> groups);

    /** Bản thân vừa vào một nhóm (do tạo mới hoặc tham gia). */
    void onJoinedGroup(String group);

    /** Bản thân vừa rời một nhóm. */
    void onLeftGroup(String group);

    /** Danh sách thành viên của một nhóm mình đang tham gia. */
    void onGroupMembers(String group, List<String> members);

    /** Thông báo chung từ server. */
    void onInfo(String text);

    /** Thông báo bên trong một nhóm. */
    void onGroupInfo(String group, String text);

    /** Lỗi do server trả về. */
    void onError(String text);

    /** Mất kết nối tới server. */
    void onDisconnected();
}
