package Client;

import Logging.SystemLogger;
import model.Protocol;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Lop Client thuan - chiu trach nhiem ket noi mang.
 * UI (ChatFrame) dang ky MessageListener de nhan frame tu server.
 */
public class Client {

    public interface MessageListener {
        void onFrame(String frame);
        default void onDisconnected() {}
    }

    private Socket          socket;
    private PrintWriter     writer;
    private BufferedReader  reader;
    private boolean         running  = false;
    private MessageListener listener;

    // Buffer cac frame khi chua co listener that
    private final List<String> pendingFrames  = new ArrayList<>();
    private       boolean      listenerIsReal = false;

    // Timeout ket noi (ms) - tranh treo vo han khi IP sai hoac firewall chan
    private static final int CONNECT_TIMEOUT_MS = 5000;

    // Connect

    public boolean connect(String host, int port) {
        try {
            socket = new Socket(host, port);
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            running = true;
            startReceiver();
            return true;
        } catch (IOException e) {
            SystemLogger.error("Loi ket noi: " + e.getMessage());
            return false;
        }
    }












    // Send helpers

    public void sendLogin(String username, String password) {
        send(Protocol.build(Protocol.LOGIN, username, password));
    }

    public void sendGroup(String content) {

    }

    public void sendPrivate(String toUser, String content) {

    }

    public void sendTyping(boolean isTyping) {

    }

    public void sendPing() {
        send(Protocol.PING);
    }

    public void sendLogout() {
        send(Protocol.LOGOUT);
    }


    public void sendCreateRoom(String roomName, List<String> members) {


    }


    public void sendRoomMessage(String roomId, String content) {

    }


    public void sendLeaveRoom(String roomId) {

    }

    public void sendUpdateRoomMembers(String roomId, List<String> members) {

    }


    public void sendEditMsg(String msgId, String context, String newContent) {

    }


    public void sendDeleteMsg(String msgId, String context) {

    }


    public void sendRecallMsg(String msgId, String context) {

    }

    public void sendGetDMHistory(String otherUser) {

    }







































































































    public void sendAvatarSet(String base64Data) {

    }

    public String sendFile(File file, String targetType, String target) {
        return null;



















    }

    public void sendFileData(String fileName, String base64Data, String targetType, String target) {







    }

    // Raw send

    public void send(String frame) {
        if (writer != null && running) writer.println(frame);
    }

    // Receive loop

    private void startReceiver() {
        Thread t = new Thread(() -> {
            try {
                String line;
                while (running && (line = reader.readLine()) != null) {
                    dispatchFrame(line);
                }
            } catch (IOException e) {
                if (running) SystemLogger.warning("Mat ket noi server.");
            } finally {
                running = false;
                if (listener != null) listener.onDisconnected();
            }
        }, "receive-thread");
        t.setDaemon(true);
        t.start();
    }

    private synchronized void dispatchFrame(String frame) {
        if (listenerIsReal) {
            if (listener != null) listener.onFrame(frame);
        } else {
            boolean isAuth = frame.startsWith(Protocol.AUTH_OK   + ":")
                          || frame.startsWith(Protocol.AUTH_FAIL + ":");
            if (isAuth) {
                if (listener != null) listener.onFrame(frame);
            } else {
                pendingFrames.add(frame);
            }
        }
    }

    // Disconnect

    public void disconnect() {
        running = false;
        try {
            if (writer != null) writer.close();
            if (reader != null) reader.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
        SystemLogger.info("Da ngat ket noi.");
    }

    public synchronized void setListener(MessageListener listener) {
        this.listener      = listener;
        this.listenerIsReal = false;
    }

    public synchronized void setRealListener(MessageListener listener) {
        this.listener       = listener;
        this.listenerIsReal = true;
        List<String> toReplay = new ArrayList<>(pendingFrames);
        pendingFrames.clear();
        for (String frame : toReplay) {
            listener.onFrame(frame);
        }
    }

    /**
     * Dung cho luong dang ky: lang nghe tat ca frame tu server
     * (ke ca REGISTER_OK / REGISTER_FAIL truoc khi login).
     */
    public synchronized void setRawListener(MessageListener rawListener) {
        this.listener       = rawListener;
        this.listenerIsReal = true;
    }

    /** Gui bat ky frame thu cong (dung cho REGISTER). */
    public void sendRaw(String frame) { send(frame); }

    public MessageListener getListener() { return listener; }
    public boolean isConnected() { return running; }
}
