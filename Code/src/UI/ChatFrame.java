package UI;

import Client.Client;
import Client.MessageReceiver;
import Logging.SystemLogger;
import model.Protocol;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

/**
 * ChatFrame - Cua so chat chinh sau khi dang nhap thanh cong.
 * Giai doan 1 (TV6): Dung khung cua so, ket noi Login/Register/Disconnect/Ping va stub dialog phong.
 */
public class ChatFrame extends JFrame {

    private final Client    client;
    private final ChatPanel chatPanel;
    private final String    username;

    private final Timer     pingTimer  = new Timer("ping-timer", true);
    private       TimerTask typingTask = null;
    private       boolean   isTyping   = false;

    private final List<String> onlineUsers = new ArrayList<>();

    public ChatFrame(String username, String host, int port, Client client) {
        this.username = username;
        this.client   = client;

        setTitle("NetChat - " + username);
        setSize(1020, 680);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        chatPanel = new ChatPanel();
        chatPanel.setMyUsername(username);
        chatPanel.setConnInfo(host + ":" + port);
        add(chatPanel);

        MessageReceiver receiver = new MessageReceiver(chatPanel, username);
        client.setRealListener(receiver);

        chatPanel.setChatListener(new ChatPanel.ChatListener() {

            @Override
            public void onSendMessage(String text) {
                client.sendGroup(text);
            }

            @Override
            public void onSendPrivate(String toUser, String content) {
                client.sendPrivate(toUser, content);
            }

            @Override
            public void onSendRoomMessage(String roomId, String content) {
                client.sendRoomMessage(roomId, content);
            }

            @Override
            public void onDisconnect() { doDisconnect(); }

            @Override
            public void onTyping(boolean typing) { handleTyping(typing); }

            @Override
            public void onCreateRoom(String roomName, List<String> members) {
                doCreateRoomDialog();
            }

            @Override
            public void onLeaveRoom(String roomId) {
                client.sendLeaveRoom(roomId);
            }

            @Override
            public void onManageRoom(String roomId, String roomName) {
                doManageRoomDialog(roomId, roomName);
            }

            @Override
            public void onEditMsg(String msgId, String context, String newContent) {
                client.sendEditMsg(msgId, context, newContent);
            }

            @Override
            public void onDeleteMsg(String msgId, String context) {
                client.sendDeleteMsg(msgId, context);
            }

            @Override
            public void onRecallMsg(String msgId, String context) {
                client.sendRecallMsg(msgId, context);
            }

            @Override
            public void onRequestDMHistory(String otherUser) {
                client.sendGetDMHistory(otherUser);
            }

            // === TV6: FILE UPLOAD (GD2 stub) ===
            @Override
            public void onSendFile(File file) {
                // Stub GD1 - TV6 cai dat o GD2 (muc 6.1)
            }

            // === TV5: FORWARD (GD2 stubs) ===
            @Override
            public void onForwardText(String targetType, String targetId, String content) {
                // Stub GD1 - TV5 cai dat o GD2 (muc 5.4)
            }

            @Override
            public void onForwardFile(String targetType, String targetId, String fileName, String base64Data) {
                // Stub GD1 - TV5 cai dat o GD2 (muc 5.4)
            }

            // === TV6: AVATAR UPLOAD (GD2 stub) ===
            @Override
            public void onChangeAvatar(File file) {
                // Stub GD1 - TV6 cai dat o GD2 (muc 6.3)
            }
        });

        chatPanel.getUserListPanel().setMyAvatarClickListener(() -> chatPanel.chooseAvatar());

        pingTimer.scheduleAtFixedRate(new TimerTask() {
            @Override public void run() {
                chatPanel.markPingSent();
                client.sendPing();
            }
        }, 3000, 5000);

        pingTimer.scheduleAtFixedRate(new TimerTask() {
            @Override public void run() {
                List<String> users = chatPanel.getUserListPanel().getOnlineUserNames();
                synchronized (onlineUsers) {
                    onlineUsers.clear();
                    onlineUsers.addAll(users);
                }
            }
        }, 1000, 3000);

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { doDisconnect(); }
        });

        chatPanel.appendSystemMessage("Chao mung " + username + " den phong chat!");
        chatPanel.requestInputFocus();
    }

    // === TV3: ROOM DIALOGS (GD2 stubs) ===

    private void doCreateRoomDialog() {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.3)
    }

    private void doManageRoomDialog(String roomId, String roomName) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.4)
    }

    // === TV2: TYPING DEBOUNCE (GD2 stub) ===

    private synchronized void handleTyping(boolean typing) {
        // Stub GD1 - TV2 cai dat o GD2 (muc 2.4)
    }

    // Ngat ket noi

    private void doDisconnect() {
        pingTimer.cancel();
        client.sendLogout();
        client.disconnect();
        dispose();
        SwingUtilities.invokeLater(() -> {
            LoginPanel loginPanel = new LoginPanel();
            JFrame loginFrame = new JFrame("NetChat - Dang nhap");
            loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            loginFrame.setSize(420, 540);
            loginFrame.setLocationRelativeTo(null);
            loginPanel.setLoginListener(new LoginPanel.LoginListener() {
                @Override
                public void onConnect(String uname, String password, String host, int port) {
                    doLogin(loginFrame, loginPanel, uname, password, host, port);
                }
                @Override
                public void onRegister(String uname, String password, String host, int port) {
                    doRegister(loginFrame, loginPanel, uname, password, host, port);
                }
            });
            loginFrame.add(loginPanel);
            loginFrame.setVisible(true);
        });
    }

    // Static: xu ly dang ky & dang nhap

    public static void doRegister(JFrame loginFrame, LoginPanel loginPanel,
                                  String uname, String password, String host, int port) {
        new Thread(() -> {
            Client c = null;
            try {
                c = new Client();
                SystemLogger.info("[REGISTER] Dang ket noi " + host + ":" + port + " cho user " + uname);
                if (!c.connect(host, port)) {
                    loginPanel.showStatus("Khong the ket noi server " + host + ":" + port);
                    loginPanel.resetConnectButton();
                    return;
                }

                final String[] result = { null };
                final Object   lock   = new Object();

                c.setRawListener(frame -> {
                    if (frame.startsWith("REGISTER_OK:") || frame.startsWith("REGISTER_FAIL:")) {
                        synchronized (lock) { result[0] = frame; lock.notifyAll(); }
                    }
                });

                c.sendRaw("REGISTER:" + uname + ":" + password);

                synchronized (lock) {
                    try { if (result[0] == null) lock.wait(5000); } catch (InterruptedException ignored) {}
                }
                String res = result[0];
                if (res == null) {
                    c.disconnect();
                    loginPanel.showStatus("Server khong phan hoi, thu lai sau.");
                    loginPanel.resetConnectButton();
                } else if (res.startsWith("REGISTER_OK:")) {
                    SystemLogger.info("[REGISTER] Nhan REGISTER_OK cho user " + uname);
                    c.disconnect();
                    try { Thread.sleep(100); } catch (InterruptedException ignored) {}
                    loginPanel.showStatus("Dang ky thanh cong, dang tu dong dang nhap...", new Color(0x22c55e));
                    doLogin(loginFrame, loginPanel, uname, password, host, port);
                } else {
                    c.disconnect();
                    String msg = res.contains(":") ? res.substring(res.indexOf(':') + 1) : "Dang ky that bai";
                    loginPanel.showStatus(msg);
                    loginPanel.resetConnectButton();
                }
            } catch (Throwable t) {
                SystemLogger.error("[REGISTER] Loi: " + t.getMessage());
                if (c != null) c.disconnect();
                loginPanel.showStatus("Loi: " + t.getMessage());
                loginPanel.resetConnectButton();
            }
        }, "RegisterThread").start();
    }

    public static void doLogin(JFrame loginFrame, LoginPanel loginPanel,
                               String uname, String password, String host, int port) {
        new Thread(() -> {
            Client c = null;
            try {
                c = new Client();
                if (!c.connect(host, port)) {
                    loginPanel.showStatus("Khong the ket noi server " + host + ":" + port);
                    loginPanel.resetConnectButton();
                    return;
                }
                SystemLogger.info("[LOGIN] Da ket noi " + host + ":" + port + " cho user " + uname);

                final String[] result = { null };
                final Object   lock   = new Object();

                c.setListener(frame -> {
                    if (frame.startsWith(Protocol.AUTH_OK   + ":") ||
                        frame.startsWith(Protocol.AUTH_FAIL + ":")) {
                        synchronized (lock) {
                            result[0] = frame;
                            lock.notifyAll();
                        }
                    }
                });

                c.sendLogin(uname, password);

                synchronized (lock) {
                    try { lock.wait(5000); } catch (InterruptedException ignored) {}
                }

                if (result[0] == null) {
                    loginPanel.showStatus("Server khong phan hoi (timeout 5s).");
                    loginPanel.resetConnectButton();
                    c.disconnect();
                    return;
                }

                if (result[0].startsWith(Protocol.AUTH_FAIL)) {
                    SystemLogger.info("[LOGIN] Nhan AUTH_FAIL cho user " + uname);
                    String[] p = Protocol.parse(result[0], 2);
                    loginPanel.showStatus(p.length > 1 ? p[1] : "Dang nhap that bai.");
                    loginPanel.resetConnectButton();
                    c.disconnect();
                    return;
                }

                SystemLogger.info("[LOGIN] Nhan AUTH_OK cho user " + uname);
                final Client loggedInClient = c;
                SwingUtilities.invokeLater(() -> {
                    loginFrame.setVisible(false);
                    loginFrame.dispose();
                    new ChatFrame(uname, host, port, loggedInClient).setVisible(true);
                });
            } catch (Throwable t) {
                SystemLogger.error("[LOGIN] Loi: " + t.getMessage());
                if (c != null) c.disconnect();
                loginPanel.showStatus("Loi: " + t.getMessage());
                loginPanel.resetConnectButton();
            }
        }, "login-thread").start();
    }
}
