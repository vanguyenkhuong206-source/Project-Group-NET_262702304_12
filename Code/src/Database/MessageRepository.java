package Database;

import java.util.Collections;
import java.util.List;

public class MessageRepository {

    // === STUBS GIAI ĐOẠN 1 ===
    public long saveMessage(String sender, String receiver, String content, long sentAt) {
        return -1L;
    }

    public long saveFileMessage(String sender, String receiver, String fileName, long fileSize, String msgType, long sentAt) {
        return -1L;
    }

    public List<String> getRecentGroupMessages(int limit) {
        return Collections.emptyList();
    }

    public List<String> getRecentRoomMessages(String roomId, int limit) {
        return Collections.emptyList();
    }

    public List<String> getRecentDMMessages(String userA, String userB, int limit) {
        return Collections.emptyList();
    }

    public boolean updateMessage(long msgId, String sender, String newContent) {
        return false;
    }

    public boolean markRecalled(long msgId, String sender) {
        return false;
    }
}