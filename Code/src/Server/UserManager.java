package Server;

import Database.MessageRepository;
import Database.RoomRepository;
import Logging.SystemLogger;
import model.Protocol;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Quan ly toan bo user va phong.
 *
 * Phong duoc luu vao DB (RoomRepository) khi tao,
 * va duoc khoi phuc tu DB khi server khoi dong (loadRoomsFromDB).
 */
public class UserManager {

    private final ConcurrentHashMap<String, ClientHandler> clients   = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>          joinTimes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ChatRoom>      rooms     = new ConcurrentHashMap<>();
    private final AtomicInteger                            roomSeq   = new AtomicInteger(1);

    private final RoomRepository    roomRepo = new RoomRepository();
    private final MessageRepository msgRepo  = new MessageRepository();

    // So tin nhan gan nhat lay ve khi gui lich su DM (dong bo voi ClientHandler.HISTORY_LIMIT)
    private static final int HISTORY_LIMIT = 200;

    // Khoi tao: load phong tu DB de khoi phuc sau restart
    public UserManager() {
        loadRoomsFromDB();
    }

    public static class ChatRoom {
        public final String      roomId;
        public final String      roomName;
        public final String      creator;
        public final Set<String> members;

        public ChatRoom(String roomId, String roomName, String creator, Set<String> members) {
            this.roomId   = roomId;
            this.roomName = roomName;
            this.creator  = creator;
            this.members  = Collections.synchronizedSet(new LinkedHashSet<>(members));
        }
    }

    // ── Khoi phuc phong tu DB ─────────────────────────────────────────────────

    private void loadRoomsFromDB() {
        List<String[]> rows = roomRepo.getAllRooms();
        int maxSeq = 0;
        for (String[] row : rows) {
            // row = [room_id, room_name, creator, members_csv]
            String roomId   = row[0];
            String roomName = row[1];
            String creator  = row[2];
            String membersCsv = row[3];

            Set<String> members = new LinkedHashSet<>();
            for (String m : membersCsv.split(",")) {
                String name = m.trim();
                if (!name.isEmpty()) members.add(name);
            }
            rooms.put(roomId, new ChatRoom(roomId, roomName, creator, members));

            // Track so thu tu cao nhat de roomSeq tiep tuc dung
            try {
                String numPart = roomId.replaceAll("[^0-9]", "");
                if (!numPart.isEmpty()) {
                    int n = Integer.parseInt(numPart);
                    if (n > maxSeq) maxSeq = n;
                }
            } catch (Exception ignored) {}
        }
        roomSeq.set(maxSeq + 1);
        SystemLogger.info("[UserManager] Da khoi phuc " + rooms.size() + " phong tu DB.");
    }

    // ── Register / Unregister ─────────────────────────────────────────────────

    public synchronized void register(String username, ClientHandler handler) {
        clients.put(username, handler);
        joinTimes.put(username, System.currentTimeMillis());
        SystemLogger.info("User dang nhap: " + username + " | Online: " + clients.size());

        // 1. Gui ROOM_LIST + lich su tung phong
        sendRoomListAndHistoryToUser(username, handler);

        // 2. Gui DM_LIST + lich su tung cuoc DM
        sendDMListAndHistoryToUser(username, handler);

        // 3. Gui USER_LIST hien tai
        handler.send(Protocol.build(Protocol.USER_LIST, buildUserList()));

        // 3. Thong bao cho nguoi khac
        long epoch = joinTimes.get(username);
        broadcastExcept(Protocol.build(Protocol.USER_JOIN, username + "|" + epoch), username);

        // 4. Cap nhat USER_LIST cho tat ca
        broadcastAll(Protocol.build(Protocol.USER_LIST, buildUserList()));
    }

    public synchronized void unregister(String username) {
        if (username == null || !clients.containsKey(username)) return;
        clients.remove(username);
        joinTimes.remove(username);
        SystemLogger.info("User ngat ket noi: " + username + " | Con: " + clients.size());
        long leftAt = System.currentTimeMillis();
        broadcastAll(Protocol.build(Protocol.USER_LEFT, username + "|" + leftAt));
        broadcastAll(Protocol.build(Protocol.USER_LIST, buildUserList()));
    }

    // ── Broadcast ─────────────────────────────────────────────────────────────

    public synchronized boolean isOnline(String username) { return clients.containsKey(username); }

    public synchronized void broadcastAll(String frame) {
        for (ClientHandler h : clients.values()) h.send(frame);
    }

    public synchronized void broadcastExcept(String frame, String exclude) {
        for (Map.Entry<String, ClientHandler> e : clients.entrySet())
            if (!e.getKey().equals(exclude)) e.getValue().send(frame);
    }

    public synchronized void broadcastGroupMessage(String msgId, String sender,
                                                    String content, long sentAt) {
        broadcastAll(Protocol.build(Protocol.MSG_GROUP, msgId, sender,
                     String.valueOf(sentAt), content));
    }

    public synchronized void broadcastGroupFile(String msgId, String sender,
                                                String fileName, String base64, long sentAt) {
        broadcastAll(Protocol.build(Protocol.FILE_MSG_GROUP, msgId, sender,
                     String.valueOf(sentAt), fileName, base64));
    }

    public synchronized void sendPrivateMessage(String msgId, String from, String to,
                                                 String content, long sentAt) {
        String frame = Protocol.build(Protocol.MSG_PRIVATE, msgId, from, to,
                                      String.valueOf(sentAt), content);
        ClientHandler toH   = clients.get(to);
        ClientHandler fromH = clients.get(from);
        if (toH   != null) toH.send(frame);
        if (fromH != null && fromH != toH) fromH.send(frame);
    }

    public synchronized void sendPrivateFile(String msgId, String from, String to,
                                             String fileName, String base64, long sentAt) {
        String frame = Protocol.build(Protocol.FILE_MSG_PRIVATE, msgId, from, to,
                                      String.valueOf(sentAt), fileName, base64);
        ClientHandler toH   = clients.get(to);
        ClientHandler fromH = clients.get(from);
        if (toH   != null) toH.send(frame);
        if (fromH != null && fromH != toH) fromH.send(frame);
    }

    public synchronized void broadcastTyping(String username, String status) {
        broadcastExcept(Protocol.build(Protocol.TYPING, username, status), username);
    }

    public synchronized List<String> getOnlineUsers() { return new ArrayList<>(clients.keySet()); }
    public synchronized int getCount() { return clients.size(); }

    // ── Phong rieng ───────────────────────────────────────────────────────────

    public synchronized String createRoom(String creator, String roomName, Set<String> members) {
        String roomId = "R" + roomSeq.getAndIncrement();
        members.add(creator);
        ChatRoom room = new ChatRoom(roomId, roomName, creator, members);
        rooms.put(roomId, room);

        // Luu vao DB ngay lap tuc
        roomRepo.saveRoom(roomId, roomName, creator, members);

        String memberList = String.join(",", room.members);
        String frame = Protocol.build(Protocol.ROOM_INVITED, roomId, roomName, creator, memberList);
        for (String member : room.members) {
            ClientHandler h = clients.get(member);
            if (h != null) h.send(frame);
        }
        SystemLogger.info("[ROOM] Tao phong '" + roomName + "' id=" + roomId
            + " members=" + memberList);
        return roomId;
    }

    public synchronized void broadcastRoomMessage(String msgId, String roomId,
                                                   String sender, String content, long sentAt) {
        ChatRoom room = rooms.get(roomId);
        if (room == null) return;
        String frame = Protocol.build(Protocol.MSG_ROOM, msgId, roomId, room.roomName,
                                      sender, String.valueOf(sentAt), content);
        for (String member : room.members) {
            ClientHandler h = clients.get(member);
            if (h != null) h.send(frame);
        }
    }

    public synchronized void broadcastRoomFile(String msgId, String roomId,
                                               String sender, String fileName,
                                               String base64, long sentAt) {
        ChatRoom room = rooms.get(roomId);
        if (room == null) return;
        String frame = Protocol.build(Protocol.FILE_MSG_ROOM, msgId, roomId, room.roomName,
                                      sender, String.valueOf(sentAt), fileName, base64);
        for (String member : room.members) {
            ClientHandler h = clients.get(member);
            if (h != null) h.send(frame);
        }
    }

    public synchronized void leaveRoom(String username, String roomId) {
        ChatRoom room = rooms.get(roomId);
        ClientHandler self = clients.get(username);
        if (room == null) {
            if (self != null) self.send(Protocol.build(Protocol.ERROR, "Phong khong ton tai"));
            return;
        }
        if (!room.members.contains(username)) {
            if (self != null) self.send(Protocol.build(Protocol.ERROR, "Ban khong o trong phong nay"));
            return;
        }

        room.members.remove(username);
        if (room.members.isEmpty()) {
            rooms.remove(roomId);
            roomRepo.deleteRoom(roomId);
        } else {
            roomRepo.updateRoomMembers(roomId, room.members);
            String frame = Protocol.build(Protocol.ROOM_MEMBER_LEFT, roomId, username);
            for (String member : room.members) {
                ClientHandler h = clients.get(member);
                if (h != null) h.send(frame);
            }
        }

        if (self != null) self.send(Protocol.build(Protocol.ROOM_LEFT, roomId, room.roomName));
        SystemLogger.info("[ROOM] " + username + " roi phong '" + room.roomName + "' id=" + roomId);
    }

    public synchronized void updateRoomMembers(String requester, String roomId, Set<String> newMembers) {
        ChatRoom room = rooms.get(roomId);
        ClientHandler requesterHandler = clients.get(requester);
        if (room == null) {
            if (requesterHandler != null) requesterHandler.send(Protocol.build(Protocol.ERROR, "Phong khong ton tai"));
            return;
        }
        if (!room.creator.equals(requester)) {
            if (requesterHandler != null) requesterHandler.send(Protocol.build(Protocol.ERROR, "Chi nguoi tao phong moi duoc sua thanh vien"));
            return;
        }

        Set<String> oldMembers = new LinkedHashSet<>(room.members);
        newMembers.add(room.creator);
        newMembers.removeIf(name -> name == null || name.trim().isEmpty());
        if (newMembers.isEmpty()) newMembers.add(room.creator);

        room.members.clear();
        room.members.addAll(newMembers);
        roomRepo.updateRoomMembers(roomId, room.members);

        Set<String> added = new LinkedHashSet<>(room.members);
        added.removeAll(oldMembers);
        Set<String> removed = new LinkedHashSet<>(oldMembers);
        removed.removeAll(room.members);

        String memberList = String.join(",", room.members);
        String invitedFrame = Protocol.build(Protocol.ROOM_INVITED, roomId, room.roomName, requester, memberList);
        for (String member : added) {
            ClientHandler h = clients.get(member);
            if (h != null) {
                h.send(invitedFrame);
                h.sendRoomHistory(roomId, room.roomName);
            }
        }

        for (String member : removed) {
            ClientHandler h = clients.get(member);
            if (h != null) h.send(Protocol.build(Protocol.ROOM_LEFT, roomId, room.roomName));
        }

        String updateFrame = Protocol.build(Protocol.ROOM_INVITED, roomId, room.roomName, requester, memberList);
        for (String member : room.members) {
            if (added.contains(member)) continue;
            ClientHandler h = clients.get(member);
            if (h != null) h.send(updateFrame);
        }

        SystemLogger.info("[ROOM] Cap nhat phong '" + room.roomName + "' id=" + roomId
            + " members=" + memberList);
    }

    /**
     * Gui ROOM_LIST + lich su tung phong cho user moi login.
     */
    private void sendDMListAndHistoryToUser(String username, ClientHandler handler) {
        List<String> partners = msgRepo.getDMPartners(username);
        if (partners.isEmpty()) return;
        // Gui DM_LIST de client tao lai cac tab
        handler.send(Protocol.build(Protocol.DM_LIST, String.join(",", partners)));
        // Gui lich su tung cuoc DM
        for (String partner : partners) {
            sendDMHistory(username, partner, handler);
        }
    }

    /** Gui lich su DM khi client mo tab (on-demand). */
    public synchronized void sendDMHistory(String requester, String otherUser) {
        ClientHandler handler = clients.get(requester);
        if (handler == null) return;
        sendDMHistory(requester, otherUser, handler);
    }

    private void sendDMHistory(String requester, String otherUser, ClientHandler handler) {
        List<String[]> history = msgRepo.getRecentPrivateMessages(requester, otherUser, HISTORY_LIMIT);
        if (history.isEmpty()) return;
        handler.send(Protocol.HISTORY_START + ":DM:" + otherUser);
        for (String[] row : history) {
            String msgId    = row[0];
            String sender   = row[1];
            String receiver = row[2];
            String content  = "1".equals(row[5]) ? Protocol.RECALLED_PLACEHOLDER : row[3];
            String epochMs  = row[4];
            handler.send(Protocol.build(Protocol.MSG_PRIVATE, msgId, sender, receiver, epochMs, content));
        }
        handler.send(Protocol.HISTORY_END + ":DM:" + otherUser);
    }

    private void sendRoomListAndHistoryToUser(String username, ClientHandler handler) {
        StringBuilder sb = new StringBuilder();
        List<ChatRoom> userRooms = new ArrayList<>();

        for (ChatRoom room : rooms.values()) {
            if (!room.members.contains(username)) continue;
            if (sb.length() > 0) sb.append(";");
            sb.append(room.roomId)
              .append("|").append(room.roomName)
              .append("|").append(room.creator)
              .append("|").append(String.join(",", room.members));
            userRooms.add(room);
        }
        if (sb.length() > 0) {
            handler.send(Protocol.build(Protocol.ROOM_LIST, sb.toString()));
            for (ChatRoom room : userRooms) {
                handler.sendRoomHistory(room.roomId, room.roomName);
            }
        }
    }

    // ── DM history on-demand ──────────────────────────────────────────────────

    public synchronized ChatRoom getRoom(String roomId) { return rooms.get(roomId); }

    // ── Edit / Recall ─────────────────────────────────────────────────────────

    public synchronized void broadcastEdited(String msgId, String newContent, String context) {
        broadcastByContext(Protocol.build(Protocol.MSG_EDITED, msgId, context, newContent), context);
    }

    public synchronized void broadcastRecalled(String msgId, String sender, String context) {
        broadcastByContext(Protocol.build(Protocol.MSG_RECALLED, msgId, context, sender), context);
    }

    private void broadcastByContext(String frame, String context) {
        if ("GROUP".equals(context)) {
            broadcastAll(frame);
        } else if (context.startsWith("PRIVATE:")) {
            String[] p = context.split(":", 3);
            if (p.length >= 3) {
                ClientHandler h1 = clients.get(p[1]);
                ClientHandler h2 = clients.get(p[2]);
                if (h1 != null) h1.send(frame);
                if (h2 != null && h1 != h2) h2.send(frame);
            }
        } else if (context.startsWith("ROOM:")) {
            ChatRoom room = rooms.get(context.substring(5));
            if (room != null)
                for (String m : room.members) {
                    ClientHandler h = clients.get(m);
                    if (h != null) h.send(frame);
                }
        }
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String buildUserList() {
        if (clients.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String u : clients.keySet()) {
            if (sb.length() > 0) sb.append(",");
            long epoch = joinTimes.getOrDefault(u, System.currentTimeMillis());
            sb.append(u).append("|").append(epoch);
        }
        return sb.toString();
    }
}
