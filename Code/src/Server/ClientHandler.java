package Server;

import Database.MessageRepository;
import Database.UserRepository;
import Logging.SystemLogger;
import model.Protocol;

import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.*;

/**
 * Moi client ket noi -> mot ClientHandler.
 *
 * Flow sau login:
 *   AUTH_OK -> sendGroupHistory -> userManager.register (gui ROOM_LIST + lich su phong + USER_LIST)
 *
 * Frame moi them: GET_DM_HISTORY:otherUser
 *   -> server gui lich su DM on-demand (khi client mo tab DM lan dau)
 */
public class ClientHandler implements Runnable {

    private final Socket            socket;
    private final UserManager       userManager;
    private final UserRepository    userRepo = new UserRepository();
    private final MessageRepository msgRepo  = new MessageRepository();

    private PrintWriter out;
    private String      username = null;

    // So tin nhan gan nhat lay ve khi gui lich su (GROUP / ROOM)
    private static final int HISTORY_LIMIT = 200;

    public ClientHandler(Socket socket, UserManager userManager) {
        this.socket      = socket;
        this.userManager = userManager;
    }

    @Override
    public void run() {
        try (
            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), "UTF-8"));
            PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true)
        ) {
            this.out = writer;
            String line;
            while ((line = in.readLine()) != null) handleFrame(line.trim());
        } catch (IOException e) {
            SystemLogger.warning("Mat ket noi: " +
                (username != null ? username : socket.getInetAddress().getHostAddress()));
        } finally {
            cleanup();
        }
    }

    // ── Dispatcher ────────────────────────────────────────────────────────────

    private void handleFrame(String frame) {
        if (frame.isEmpty()) return;

        if (username == null) {
            if (frame.startsWith(Protocol.LOGIN + ":"))    handleLogin(frame);
            else if (frame.startsWith("REGISTER:"))        handleRegister(frame);
            else send(Protocol.build(Protocol.AUTH_FAIL, "Chua dang nhap"));
            return;
        }

        if      (frame.equals(Protocol.PING))                          send(Protocol.PONG);
        else if (frame.equals(Protocol.LOGOUT))                        cleanup();
        else if (frame.startsWith(Protocol.GROUP + ":"))               handleGroup(frame);
        else if (frame.startsWith(Protocol.PRIVATE + ":"))             handlePrivate(frame);
        else if (frame.startsWith(Protocol.ROOM_CREATE + ":"))         handleRoomCreate(frame);
        else if (frame.startsWith(Protocol.ROOM_MSG + ":"))            handleRoomMsg(frame);
        else if (frame.startsWith(Protocol.LEAVE_ROOM + ":"))          handleLeaveRoom(frame);
        else if (frame.startsWith(Protocol.ROOM_MEMBERS_UPDATE + ":")) handleRoomMembersUpdate(frame);
        else if (frame.startsWith(Protocol.EDIT_MSG + ":"))            handleEditMsg(frame);
        else if (frame.startsWith(Protocol.DELETE_MSG + ":"))          { /* local only */ }
        else if (frame.startsWith(Protocol.RECALL_MSG + ":"))          handleRecallMsg(frame);
        else if (frame.startsWith(Protocol.GET_DM_HISTORY + ":"))      handleGetDMHistory(frame);
        else if (frame.startsWith(Protocol.FILE_SEND + ":"))           handleFileSend(frame);
        else if (frame.startsWith(Protocol.AVATAR_SET + ":"))          handleAvatarSet(frame);
        else if (frame.startsWith(Protocol.TYPING + ":")) {
            String[] p = Protocol.parse(frame, 2);
            if (p.length == 2) userManager.broadcastTyping(username, p[1]);
        }
    }

    // ── Dang nhap ─────────────────────────────────────────────────────────────

    private void handleLogin(String frame) {
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 3) { send(Protocol.build(Protocol.AUTH_FAIL, "Sai dinh dang")); return; }
        String uname = p[1].trim();
        String pass  = p[2].trim();

        if (uname.isEmpty() || uname.length() > 32) {
            send(Protocol.build(Protocol.AUTH_FAIL, "Ten nguoi dung khong hop le")); return;
        }
        if (userManager.isOnline(uname)) {
            send(Protocol.build(Protocol.AUTH_FAIL, "'" + uname + "' dang duoc su dung")); return;
        }
        if (!userRepo.authenticateUser(uname, pass)) {
            send(Protocol.build(Protocol.AUTH_FAIL, "Sai ten dang nhap hoac mat khau")); return;
        }

        this.username = uname;
        send(Protocol.build(Protocol.AUTH_OK, username));

        // Gui avatar truoc history de tin nhan cu render dung avatar ngay tu dau.
        sendKnownAvatars();

        // Gui lich su phong chung (50 tin gan nhat)
        sendGroupHistory();

        // Dang ky -> tu dong gui ROOM_LIST + lich su phong + USER_LIST + broadcast JOIN
        userManager.register(username, this);
        SystemLogger.info("LOGIN OK: " + username);
    }

    private void sendKnownAvatars() {
        Map<String, String> avatars = userRepo.getAllAvatars();
        for (Map.Entry<String, String> entry : avatars.entrySet()) {
            String base64 = readAvatarBase64(entry.getValue());
            if (base64 != null) send(Protocol.build(Protocol.AVATAR_UPDATE, entry.getKey(), base64));
        }
    }

    private String readAvatarBase64(String avatarPath) {
        if (avatarPath == null || avatarPath.trim().isEmpty()) return null;
        try {
            byte[] data = Files.readAllBytes(Paths.get(avatarPath));
            return Base64.getEncoder().encodeToString(data);
        } catch (IOException e) {
            SystemLogger.warning("Khong doc duoc avatar: " + avatarPath);
            return null;
        }
    }

    // ── Dang ky tai khoan moi ─────────────────────────────────────────────────

    private void handleRegister(String frame) {
        // Frame: REGISTER:username:password
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 3) { send("REGISTER_FAIL:Sai dinh dang"); return; }
        String uname = p[1].trim();
        String pass  = p[2].trim();

        if (uname.isEmpty() || uname.length() > 32) {
            send("REGISTER_FAIL:Ten nguoi dung khong hop le (1-32 ky tu)"); return;
        }
        if (pass.length() < 4) {
            send("REGISTER_FAIL:Mat khau qua ngan (toi thieu 4 ky tu)"); return;
        }
        if (!uname.matches("[a-zA-Z0-9_]+")) {
            send("REGISTER_FAIL:Ten chi duoc chua chu cai, so va dau gach duoi"); return;
        }
        if (userRepo.registerUser(uname, pass)) {
            send("REGISTER_OK:" + uname);
            SystemLogger.info("REGISTER OK: " + uname);
        } else {
            send("REGISTER_FAIL:Ten '" + uname + "' da ton tai");
        }
    }

    // ── Lich su phong chung ───────────────────────────────────────────────────

    private void sendGroupHistory() {
        List<String[]> history = msgRepo.getRecentGroupMessages(HISTORY_LIMIT);
        if (history.isEmpty()) return;
        send(Protocol.HISTORY_START + ":GROUP");
        for (String[] row : history) {
            // row = [msg_id, sender, content, epochMs, is_recalled]
            String content = "1".equals(row[4]) ? Protocol.RECALLED_PLACEHOLDER : row[2];
            send(Protocol.build(Protocol.MSG_GROUP, row[0], row[1], row[3], content));
        }
        send(Protocol.HISTORY_END + ":GROUP");
    }

    /**
     * Gui lich su phong rieng (goi tu UserManager).
     */
    public void sendRoomHistory(String roomId, String roomName) {
        List<String[]> history = msgRepo.getRecentRoomMessages(roomId, HISTORY_LIMIT);
        if (history.isEmpty()) return;
        send(Protocol.HISTORY_START + ":ROOM:" + roomId + ":" + roomName);
        for (String[] row : history) {
            // row = [msg_id, sender, content, epochMs, is_recalled]
            String content = "1".equals(row[4]) ? Protocol.RECALLED_PLACEHOLDER : row[2];
            send(Protocol.build(Protocol.MSG_ROOM, row[0], roomId, roomName, row[1], row[3], content));
        }
        send(Protocol.HISTORY_END + ":ROOM:" + roomId);
    }

    // ── Chat handlers ─────────────────────────────────────────────────────────

    private void handleGroup(String frame) {
        String[] p = Protocol.parse(frame, 2);
        if (p.length < 2 || p[1].trim().isEmpty()) return;
        String content = p[1].trim();
        String msgId   = Protocol.newMsgId();
        long   sentAt  = Protocol.nowEpoch();
        msgRepo.saveMessage(msgId, username, "GROUP", content, sentAt);
        userManager.broadcastGroupMessage(msgId, username, content, sentAt);
    }

    private void handlePrivate(String frame) {
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 3 || p[2].trim().isEmpty()) return;
        String to      = p[1].trim();
        String content = p[2].trim();
        if (to.equals(username)) {
            send(Protocol.build(Protocol.ERROR, "Khong the nhan rieng cho chinh minh")); return;
        }
        if (!userManager.isOnline(to)) {
            send(Protocol.build(Protocol.ERROR, "'" + to + "' khong online")); return;
        }
        String msgId  = Protocol.newMsgId();
        long   sentAt = Protocol.nowEpoch();
        msgRepo.saveMessage(msgId, username, to, content, sentAt);
        userManager.sendPrivateMessage(msgId, username, to, content, sentAt);
    }

    private void handleRoomCreate(String frame) {
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 2 || p[1].trim().isEmpty()) {
            send(Protocol.build(Protocol.ERROR, "Ten phong khong duoc trong")); return;
        }
        String roomName = p[1].trim();
        Set<String> members = new LinkedHashSet<>();
        members.add(username);
        if (p.length >= 3 && !p[2].trim().isEmpty())
            for (String m : p[2].split(",")) { String n = m.trim(); if (!n.isEmpty()) members.add(n); }
        userManager.createRoom(username, roomName, members);
    }

    private void handleRoomMsg(String frame) {
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 3 || p[2].trim().isEmpty()) return;
        String roomId  = p[1].trim();
        String content = p[2].trim();
        UserManager.ChatRoom room = userManager.getRoom(roomId);
        if (room == null) { send(Protocol.build(Protocol.ERROR, "Phong khong ton tai")); return; }
        if (!room.members.contains(username)) {
            send(Protocol.build(Protocol.ERROR, "Ban khong o trong phong nay")); return;
        }
        String msgId  = Protocol.newMsgId();
        long   sentAt = Protocol.nowEpoch();
        msgRepo.saveMessage(msgId, username, "ROOM:" + roomId, content, sentAt);
        userManager.broadcastRoomMessage(msgId, roomId, username, content, sentAt);
    }

    private void handleLeaveRoom(String frame) {
        String[] p = Protocol.parse(frame, 2);
        if (p.length < 2 || p[1].trim().isEmpty()) return;
        userManager.leaveRoom(username, p[1].trim());
    }

    private void handleRoomMembersUpdate(String frame) {
        String[] p = Protocol.parse(frame, 3);
        if (p.length < 2 || p[1].trim().isEmpty()) return;
        String roomId = p[1].trim();
        Set<String> members = new LinkedHashSet<>();
        members.add(username);
        if (p.length >= 3 && !p[2].trim().isEmpty()) {
            for (String m : p[2].split(",")) {
                String n = m.trim();
                if (!n.isEmpty()) members.add(n);
            }
        }
        userManager.updateRoomMembers(username, roomId, members);
    }

    private void handleFileSend(String frame) {
        String[] p = Protocol.parse(frame, 5);
        if (p.length < 4) return;
        String targetType = p[1].trim();
        String target = "";
        String fileName;
        String base64;

        if ("GROUP".equals(targetType)) {
            fileName = p[2].trim();
            base64 = p[3];
        } else {
            if (p.length < 5) return;
            target = p[2].trim();
            fileName = p[3].trim();
            base64 = p[4];
        }
        if (fileName.isEmpty() || base64.isEmpty()) return;

        long fileSize;
        try {
            fileSize = Base64.getDecoder().decode(base64).length;
        } catch (IllegalArgumentException e) {
            send(Protocol.build(Protocol.ERROR, "File khong hop le"));
            return;
        }
        if (fileSize > Protocol.FILE_MAX_BYTES) {
            send(Protocol.build(Protocol.ERROR, "File qua lon (toi da 5 MB)"));
            return;
        }

        String msgId = Protocol.newMsgId();
        long sentAt = Protocol.nowEpoch();
        if ("GROUP".equals(targetType)) {
            msgRepo.saveFileMessage(msgId, username, "GROUP", fileName, fileSize, sentAt);
            userManager.broadcastGroupFile(msgId, username, fileName, base64, sentAt);
        } else if ("PRIVATE".equals(targetType)) {
            if (target.equals(username) || !userManager.isOnline(target)) {
                send(Protocol.build(Protocol.ERROR, "'" + target + "' khong online"));
                return;
            }
            msgRepo.saveFileMessage(msgId, username, target, fileName, fileSize, sentAt);
            userManager.sendPrivateFile(msgId, username, target, fileName, base64, sentAt);
        } else if ("ROOM".equals(targetType)) {
            UserManager.ChatRoom room = userManager.getRoom(target);
            if (room == null || !room.members.contains(username)) {
                send(Protocol.build(Protocol.ERROR, "Ban khong o trong phong nay"));
                return;
            }
            msgRepo.saveFileMessage(msgId, username, "ROOM:" + target, fileName, fileSize, sentAt);
            userManager.broadcastRoomFile(msgId, target, username, fileName, base64, sentAt);
        }
    }

    private void handleAvatarSet(String frame) {
        String[] p = Protocol.parse(frame, 2);
        if (p.length < 2 || p[1].trim().isEmpty()) return;
        String base64 = p[1].trim();
        byte[] data;
        try {
            data = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            send(Protocol.build(Protocol.ERROR, "Avatar khong hop le"));
            return;
        }
        if (data.length > Protocol.AVATAR_MAX_BYTES) {
            send(Protocol.build(Protocol.ERROR, "Avatar qua lon (toi da 100 KB)"));
            return;
        }
        try {
            Path dir = Paths.get("avatars");
            Files.createDirectories(dir);
            Path file = dir.resolve(username + ".avatar");
            Files.write(file, data);
            String avatarPath = file.toString().replace('\\', '/');
            userRepo.saveAvatarPath(username, avatarPath);
            userManager.broadcastAll(Protocol.build(Protocol.AVATAR_UPDATE, username, base64));
        } catch (IOException e) {
            SystemLogger.error("Loi luu avatar: " + e.getMessage());
            send(Protocol.build(Protocol.ERROR, "Khong the luu avatar"));
        }
    }

    // ── Get DM history on-demand ──────────────────────────────────────────────

    private void handleGetDMHistory(String frame) {
        // GET_DM_HISTORY:otherUser
        String[] p = Protocol.parse(frame, 2);
        if (p.length < 2 || p[1].trim().isEmpty()) return;
        String otherUser = p[1].trim();
        userManager.sendDMHistory(username, otherUser);
    }

    // ── Edit / Recall ─────────────────────────────────────────────────────────

    private void handleEditMsg(String frame) {
        // EDIT_MSG:msgId:context:noiDungMoi
        String[] parsed = parseEditFrame(frame);
        if (parsed == null || parsed[2].trim().isEmpty()) return;
        String msgId      = parsed[0];
        String context    = parsed[1];
        String newContent = parsed[2].trim();

        // Xac thuc quyen: chi cho sua neu msgId thuc su thuoc ve username
        // dang gui yeu cau. Chan ca truong hop client bi bypass (nut UI
        // bi vo hieu hoa nhung frame van co the gui thang qua socket).
        String owner = msgRepo.getMessageSender(msgId);
        if (owner == null || !owner.equals(username)) {
            send(Protocol.build(Protocol.ERROR, "Ban khong co quyen sua tin nhan nay"));
            SystemLogger.warning("[EDIT-DENY] " + username + " co gang sua msgId=" + msgId
                + " (chu so huu that su: " + owner + ")");
            return;
        }

        // Luu noi dung moi vao DB truoc, chi broadcast neu luu thanh cong
        if (!msgRepo.updateMessageContent(msgId, newContent, username)) {
            send(Protocol.build(Protocol.ERROR, "Khong the luu noi dung da sua"));
            return;
        }

        userManager.broadcastEdited(msgId, newContent, context);
        SystemLogger.info("[EDIT] " + username + " msgId=" + msgId);
    }

    private String[] parseEditFrame(String frame) {
        String prefix = Protocol.EDIT_MSG + ":";
        if (!frame.startsWith(prefix)) return null;
        String rest = frame.substring(prefix.length());
        int msgEnd = rest.indexOf(':');
        if (msgEnd <= 0) return null;
        String msgId = rest.substring(0, msgEnd).trim();
        String tail = rest.substring(msgEnd + 1);

        if (tail.startsWith("GROUP:")) {
            return new String[]{ msgId, "GROUP", tail.substring("GROUP:".length()) };
        }
        if (tail.startsWith("ROOM:")) {
            int roomEnd = tail.indexOf(':', "ROOM:".length());
            if (roomEnd < 0) return null;
            String context = tail.substring(0, roomEnd);
            String content = tail.substring(roomEnd + 1);
            return new String[]{ msgId, context, content };
        }
        if (tail.startsWith("PRIVATE:")) {
            int first = tail.indexOf(':', "PRIVATE:".length());
            if (first < 0) return null;
            int second = tail.indexOf(':', first + 1);
            if (second < 0) return null;
            String context = tail.substring(0, second);
            String content = tail.substring(second + 1);
            return new String[]{ msgId, context, content };
        }
        return null;
    }

    private void handleRecallMsg(String frame) {
        // RECALL_MSG:msgId:context
        String[] parsed = parseRecallFrame(frame);
        if (parsed == null) return;
        String msgId   = parsed[0];
        String context = parsed[1];

        // Xac thuc quyen tuong tu handleEditMsg
        String owner = msgRepo.getMessageSender(msgId);
        if (owner == null || !owner.equals(username)) {
            send(Protocol.build(Protocol.ERROR, "Ban khong co quyen thu hoi tin nhan nay"));
            SystemLogger.warning("[RECALL-DENY] " + username + " co gang thu hoi msgId=" + msgId
                + " (chu so huu that su: " + owner + ")");
            return;
        }

        if (!msgRepo.markRecalled(msgId, username)) {
            send(Protocol.build(Protocol.ERROR, "Khong the thu hoi tin nhan"));
            return;
        }

        userManager.broadcastRecalled(msgId, username, context);
        SystemLogger.info("[RECALL] " + username + " msgId=" + msgId);
    }

    private String[] parseRecallFrame(String frame) {
        String prefix = Protocol.RECALL_MSG + ":";
        if (!frame.startsWith(prefix)) return null;
        String rest = frame.substring(prefix.length());
        int msgEnd = rest.indexOf(':');
        if (msgEnd <= 0) return null;
        String msgId = rest.substring(0, msgEnd).trim();
        String context = rest.substring(msgEnd + 1).trim();
        if (msgId.isEmpty() || context.isEmpty()) return null;
        return new String[]{ msgId, context };
    }

    // ── Tien ich ──────────────────────────────────────────────────────────────

    public void send(String frame) { if (out != null) out.println(frame); }

    private void cleanup() {
        if (username != null) {
            String u = username; username = null;
            userManager.unregister(u);
        }
        try { if (!socket.isClosed()) socket.close(); } catch (IOException ignored) {}
    }
}
