package Client;

import UI.ChatPanel;
import model.Protocol;

import javax.swing.*;
import java.util.*;

/**
 * Parse frame tu server va cap nhat ChatPanel.
 *
 * Thay doi so voi phien ban cu:
 *  - MSG_GROUP / MSG_PRIVATE / MSG_ROOM gio co them truong timestamp
 *    MSG_GROUP:msgId:sender:timestamp:content
 *    MSG_PRIVATE:msgId:from:to:timestamp:content
 *    MSG_ROOM:msgId:roomId:tenPhong:sender:timestamp:content
 *  - Xu ly HISTORY_START:DM:otherUser (lich su DM on-demand)
 *  - Xu ly REGISTER_OK / REGISTER_FAIL (dang ky tai khoan)
 */
public class MessageReceiver implements Client.MessageListener {

    private final ChatPanel chatPanel;
    private final String    myUsername;

    // Luu context cua tung msgId de biet khi nhan MSG_EDITED / MSG_RECALLED
    private final Map<String, String> msgContextMap = new HashMap<>();

    // Dang trong mode load lich su hay khong
    private boolean inHistory    = false;
    private String  historyScope = ""; // "GROUP" | "ROOM:roomId" | "DM:otherUser"

    public MessageReceiver(ChatPanel chatPanel, String myUsername) {
        this.chatPanel  = chatPanel;
        this.myUsername = myUsername;
    }

    @Override
    public void onFrame(String frame) {
        SwingUtilities.invokeLater(() -> dispatch(frame));
    }

    @Override
    public void onDisconnected() {
        SwingUtilities.invokeLater(() ->
            chatPanel.appendSystemMessage("Mat ket noi voi server."));
    }

    // Dispatcher

    private void dispatch(String frame) {
        if (frame == null || frame.isEmpty()) return;




































































































































































































































        if (frame.equals(Protocol.PONG)) { chatPanel.onPong(); return; }

























    }

    // Helper

    private long parseLong(String s) {
        return Long.parseLong(s);
    }





























































}
