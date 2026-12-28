package model;

public class Protocol {
    // Auth
    public static final String LOGIN     = "LOGIN";
    public static final String LOGOUT    = "LOGOUT";
    public static final String AUTH_OK   = "AUTH_OK";
    public static final String AUTH_FAIL = "AUTH_FAIL";

    // Chat co ban
    public static final String GROUP   = "GROUP";
    public static final String PRIVATE = "PRIVATE";

    // Typing / Ping / Error
    public static final String TYPING  = "TYPING";
    public static final String PING    = "PING";
    public static final String PONG    = "PONG";
    public static final String ERROR   = "ERROR";

    // Danh sach user online
    public static final String USER_LIST = "USER_LIST"; // USER_LIST:u1|epoch,u2|epoch
    public static final String USER_JOIN = "USER_JOIN"; // USER_JOIN:username|epoch
    public static final String USER_LEFT = "USER_LEFT"; // USER_LEFT:username|epoch

    // Frame tin nhan tu server -> client
    // MSG_GROUP:msgId:sender:timestamp:content
    public static final String MSG_GROUP   = "MSG_GROUP";
    // MSG_PRIVATE:msgId:from:to:timestamp:content
    public static final String MSG_PRIVATE = "MSG_PRIVATE";
    // MSG_ROOM:msgId:roomId:tenPhong:sender:timestamp:content
    public static final String MSG_ROOM    = "MSG_ROOM";

    // Phong rieng
    public static final String ROOM_CREATE  = "ROOM_CREATE";   // Client: ROOM_CREATE:tenPhong:m1,m2
    public static final String ROOM_INVITED = "ROOM_INVITED";  // Server: ROOM_INVITED:roomId:tenPhong:creator:m1,m2
    public static final String ROOM_MSG     = "ROOM_MSG";      // Client: ROOM_MSG:roomId:content
    public static final String ROOM_LIST    = "ROOM_LIST";     // Server: ROOM_LIST:roomId|ten|m1,m2;...
    public static final String LEAVE_ROOM   = "LEAVE_ROOM";    // Client: LEAVE_ROOM:roomId
    public static final String ROOM_LEFT    = "ROOM_LEFT";     // Server: ROOM_LEFT:roomId:tenPhong
    public static final String ROOM_MEMBER_LEFT = "ROOM_MEMBER_LEFT"; // Server: ROOM_MEMBER_LEFT:roomId:username
    public static final String ROOM_MEMBERS_UPDATE = "ROOM_MEMBERS_UPDATE"; // Client: ROOM_MEMBERS_UPDATE:roomId:m1,m2

    // DM request lich su: client gui khi mo tab DM lan dau
    // Client: GET_DM_HISTORY:otherUser
    public static final String GET_DM_HISTORY = "GET_DM_HISTORY";

    // Edit / Recall
    public static final String EDIT_MSG     = "EDIT_MSG";     // Client: EDIT_MSG:msgId:context:noiDungMoi
    public static final String DELETE_MSG   = "DELETE_MSG";   // Client: local only
    public static final String RECALL_MSG   = "RECALL_MSG";   // Client: RECALL_MSG:msgId:context
    public static final String MSG_EDITED   = "MSG_EDITED";   // Server: MSG_EDITED:msgId:context:noiDungMoi
    public static final String MSG_RECALLED = "MSG_RECALLED"; // Server: MSG_RECALLED:msgId:context:sender

    // Lich su chat
    // HISTORY_START:GROUP | HISTORY_START:ROOM:roomId:tenPhong | HISTORY_START:DM:otherUser
    // sau do la cac frame MSG_* binh thuong
    // HISTORY_END:GROUP | HISTORY_END:ROOM:roomId | HISTORY_END:DM:otherUser
    public static final String DM_LIST       = "DM_LIST";        // Server->Client: DM_LIST:user1,user2,...
    public static final String HISTORY_START = "HISTORY_START";
    public static final String HISTORY_END   = "HISTORY_END";

    // Placeholder hien thi khi tin bi thu hoi
    public static final String RECALLED_PLACEHOLDER = "\u00ABTin nhan da bi thu hoi\u00BB";

    // ── Gui file (Base64 don gian, toi da 5 MB) ──────────────────────────────
    // Client -> Server: FILE_SEND:context:filename:base64data
    //   context: "GROUP" | "PRIVATE:toUser" | "ROOM:roomId"
    // Server -> Client:
    //   FILE_MSG_GROUP:msgId:sender:timestamp:filename:base64data
    //   FILE_MSG_PRIVATE:msgId:from:to:timestamp:filename:base64data
    //   FILE_MSG_ROOM:msgId:roomId:roomName:sender:timestamp:filename:base64data
    public static final String FILE_SEND        = "FILE_SEND";
    public static final String FILE_MSG_GROUP   = "FILE_MSG_GROUP";
    public static final String FILE_MSG_PRIVATE = "FILE_MSG_PRIVATE";
    public static final String FILE_MSG_ROOM    = "FILE_MSG_ROOM";

    // Gioi han kich thuoc file (5 MB truoc khi base64)
    public static final long FILE_MAX_BYTES = 5L * 1024 * 1024;
    public static final int  FILE_CHUNK_SIZE = 48 * 1024;

    // Ten lenh cu dang duoc Client.java tham chieu; giu de khong vo compile.
    public static final String FILE_SEND_GROUP   = "FILE_SEND_GROUP";
    public static final String FILE_SEND_PRIVATE = "FILE_SEND_PRIVATE";
    public static final String FILE_SEND_ROOM    = "FILE_SEND_ROOM";

    // ── Avatar ────────────────────────────────────────────────────────────────
    // Client -> Server: AVATAR_SET:base64imageData
    // Server -> All:    AVATAR_UPDATE:username:base64imageData  (broadcast)
    // Server -> 1:      AVATAR_CURRENT:username:base64imageData (khi login, gui rieng)
    public static final String AVATAR_SET     = "AVATAR_SET";
    public static final String AVATAR_UPDATE  = "AVATAR_UPDATE";
    public static final String AVATAR_CURRENT = "AVATAR_CURRENT";

    // Gioi han kich thuoc avatar (100 KB truoc base64)
    public static final long AVATAR_MAX_BYTES = 100L * 1024;

    // ── Chuyen tiep tin nhan (forward) ────────────────────────────────────────
    // Forward dung lai lenh PRIVATE/GROUP/ROOM_MSG voi noi dung dang "[Fwd:sender] noi_dung"
    // Khong can Protocol command rieng, chi la convention noi dung
    public static final String FORWARD_PREFIX = "[Fwd:";
    public static final String FORWARD_GROUP   = "FORWARD_GROUP";
    public static final String FORWARD_PRIVATE = "FORWARD_PRIVATE";
    public static final String FORWARD_ROOM    = "FORWARD_ROOM";

    private Protocol() {}

    public static String build(String cmd, String... parts) {
        if (parts.length == 0) return cmd;
        return cmd + ":" + String.join(":", parts);
    }

    // maxParts de bao toan noi dung co dau ":"
    public static String[] parse(String frame, int maxParts) {
        return frame.split(":", maxParts);
    }

    // Tao msgId duy nhat
    public static String newMsgId() {
        return System.currentTimeMillis() + "_" + (int)(Math.random() * 9000 + 1000);
    }

    // Timestamp hien tai dang gui (epoch millis, luu DB)
    public static long nowEpoch() {
        return System.currentTimeMillis();
    }
}
