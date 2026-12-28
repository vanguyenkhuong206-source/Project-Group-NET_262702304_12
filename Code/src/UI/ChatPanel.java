package UI;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/**
 * ChatPanel - Man hinh chat chinh.
 * Giai doan 1 (TV6): Dung khung giao dien chinh, tab bar, input bar, ping va cac ham stub.
 */
public class ChatPanel extends JPanel {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Callbacks tu ChatFrame
    public interface ChatListener {
        void onSendMessage(String text);
        void onDisconnect();
        void onTyping(boolean isTyping);
        void onCreateRoom(String roomName, List<String> members);
        void onLeaveRoom(String roomId);
        void onManageRoom(String roomId, String roomName);
        void onSendRoomMessage(String roomId, String content);
        void onSendPrivate(String toUser, String content);
        void onEditMsg(String msgId, String context, String newContent);
        void onDeleteMsg(String msgId, String context);
        void onRecallMsg(String msgId, String context);
        void onRequestDMHistory(String otherUser);
        void onSendFile(File file);
        void onForwardText(String targetType, String targetId, String content);
        void onForwardFile(String targetType, String targetId, String fileName, String base64Data);
        void onChangeAvatar(File file);
    }

    // Tab types
    private static final String TAB_GROUP   = "GROUP";
    private static final String TAB_ROOM    = "ROOM";
    private static final String TAB_PRIVATE = "PRIVATE";

    private static class TabInfo {
        String type;
        String id;
        String label;
        String htmlBody;
        String lastSender;

        TabInfo(String type, String id, String label) {
            this.type       = type;
            this.id         = id;
            this.label      = label;
            this.htmlBody   = "";
            this.lastSender = "";
        }
    }

    // Fields
    private final UserListPanel            userListPanel;
    private final JTextPane                chatPane;
    private final JTextArea                inputArea;
    private final JLabel                   lblPing;
    private final JLabel                   lblConnInfo;
    private final JLabel                   lblTyping;
    private final JLabel                   lblOnlineStatus;
    private final JLabel                   lblRoomTitle;
    private final JTextField               searchField;
    private       String                   myUsername = "";
    private       ChatListener             chatListener;
    private       long                     pingSentAt = 0;

    // Maps cho GD2 (TV4 search, TV5 edit/recall/forward, TV6 file/avatar)
    private final Map<String, Boolean>     msgOwnerMap    = new HashMap<>();
    private final Map<String, String>      msgTextMap     = new HashMap<>();
    private final Map<String, String>      msgSenderMap   = new HashMap<>();
    private final Map<String, String>      msgFileNameMap = new HashMap<>();
    private final Map<String, String>      msgFileDataMap = new HashMap<>();
    private final Map<String, String>      avatarMap      = new HashMap<>();

    private       boolean                  historyMode = false;

    // Tab management
    private final List<TabInfo>            tabs           = new ArrayList<>();
    private       TabInfo                  currentTab     = null;
    private final JPanel                   tabBarPanel;
    private final Map<String, TabInfo>     tabMap         = new LinkedHashMap<>();
    private final Map<String, String>      roomCreatorMap = new HashMap<>();
    private final Map<String, Set<String>> roomMembersMap = new HashMap<>();

    public ChatPanel() {
        setLayout(new BorderLayout());
        setBackground(DarkTheme.BG);

        userListPanel   = new UserListPanel();
        chatPane        = buildChatPane();
        inputArea       = buildInputArea();
        lblPing         = buildPingLabel();
        lblConnInfo     = new JLabel("Chua ket noi");
        lblTyping       = new JLabel(" ");
        lblOnlineStatus = new JLabel("● 0 thanh vien online");
        lblRoomTitle    = new JLabel("Phong chung");
        searchField     = new JTextField();
        tabBarPanel     = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));

        styleLabels();
        tabBarPanel.setBackground(DarkTheme.BG2);

        addOrSelectTab(TAB_GROUP, "GROUP", "Phong chung");

        add(buildHeader(),   BorderLayout.NORTH);
        add(buildCenter(),   BorderLayout.CENTER);
        add(buildInputBar(), BorderLayout.SOUTH);

        userListPanel.setUserClickListener(username -> {
            if (!username.equals(myUsername)) {
                addOrSelectTab(TAB_PRIVATE, username, username);
            }
        });

        userListPanel.setRoomClickListener((roomId, roomName) -> {
            if ("GROUP".equals(roomId)) {
                addOrSelectTab(TAB_GROUP, "GROUP", "Phong chung");
            } else {
                addOrSelectTab(TAB_ROOM, roomId, roomName);
            }
        });

        userListPanel.setRoomLeaveListener(roomId -> {
            if (chatListener != null) chatListener.onLeaveRoom(roomId);
        });
        userListPanel.setRoomManageListener((roomId, roomName) -> {
            if (chatListener != null) chatListener.onManageRoom(roomId, roomName);
        });
    }

    // Tab management

    public void addOrSelectTab(String type, String id, String label) {
        if (tabMap.containsKey(id)) {
            switchTab(tabMap.get(id));
            return;
        }
        TabInfo tab = new TabInfo(type, id, label);
        tabs.add(tab);
        tabMap.put(id, tab);
        rebuildTabBar();
        switchTab(tab);

        if (TAB_PRIVATE.equals(type) && chatListener != null) {
            chatListener.onRequestDMHistory(id);
        }
    }

    private void switchTab(TabInfo tab) {
        currentTab = tab;
        chatPane.setText(buildHtmlBase(tab.htmlBody));
        scrollChatToBottom();
        SwingUtilities.invokeLater(() -> {
            String prefix = tab.type.equals(TAB_PRIVATE) ? "@" : "# ";
            lblRoomTitle.setText(prefix + tab.label);
        });
        rebuildTabBar();
    }

    private void rebuildTabBar() {
        tabBarPanel.removeAll();
        for (TabInfo t : tabs) {
            tabBarPanel.add(buildTabButton(t));
        }
        JButton addBtn = new JButton("+");
        addBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        addBtn.setForeground(DarkTheme.TEXT3);
        addBtn.setBackground(DarkTheme.BG2);
        addBtn.setBorderPainted(false);
        addBtn.setFocusPainted(false);
        addBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addBtn.setToolTipText("Tao phong moi");
        addBtn.addActionListener(e -> { if (chatListener != null) triggerCreateRoom(); });
        tabBarPanel.add(addBtn);
        tabBarPanel.revalidate();
        tabBarPanel.repaint();
    }

    private JButton buildTabButton(TabInfo t) {
        boolean isActive = (currentTab != null && currentTab.id.equals(t.id));
        String prefix = t.type.equals(TAB_PRIVATE) ? "@" : "# ";
        JButton btn = new JButton(prefix + t.label);
        btn.setFont(new Font("Segoe UI", isActive ? Font.BOLD : Font.PLAIN, 12));
        btn.setForeground(isActive ? DarkTheme.PRIMARY : DarkTheme.TEXT3);
        btn.setBackground(isActive ? DarkTheme.SURFACE : DarkTheme.BG2);
        btn.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, isActive ? 2 : 0, 0, DarkTheme.PRIMARY),
            new EmptyBorder(4, 10, 4, 10)
        ));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> switchTab(t));
        return btn;
    }

    private void triggerCreateRoom() {
        if (chatListener != null) chatListener.onCreateRoom(null, null);
    }

    // Header

    private JPanel buildHeader() {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(DarkTheme.BG2);
        outer.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, DarkTheme.BORDER));
        outer.add(tabBarPanel, BorderLayout.NORTH);

        JPanel info = new JPanel(new BorderLayout());
        info.setOpaque(false);
        info.setBorder(new EmptyBorder(8, 14, 8, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        lblRoomTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblRoomTitle.setForeground(DarkTheme.TEXT);

        JPanel roomInfo = new JPanel();
        roomInfo.setLayout(new BoxLayout(roomInfo, BoxLayout.Y_AXIS));
        roomInfo.setOpaque(false);
        roomInfo.add(lblRoomTitle);
        roomInfo.add(lblOnlineStatus);
        left.add(roomInfo);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        lblConnInfo.setFont(DarkTheme.FONT_MONO);
        lblConnInfo.setForeground(DarkTheme.TEXT3);
        right.add(lblConnInfo);
        right.add(buildSeparator());
        right.add(lblPing);

        JButton btnDisc = DarkTheme.makeIconButton("x Ngat ket noi", "Ngat ket noi");
        btnDisc.setForeground(DarkTheme.DANGER);
        btnDisc.addActionListener(e -> {
            int r = JOptionPane.showConfirmDialog(this,
                "Ban co muon ngat ket noi khong?", "Xac nhan",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (r == JOptionPane.YES_OPTION && chatListener != null)
                chatListener.onDisconnect();
        });
        right.add(btnDisc);

        info.add(left,  BorderLayout.WEST);
        info.add(right, BorderLayout.EAST);
        outer.add(info, BorderLayout.CENTER);
        return outer;
    }

    // Center

    private JPanel buildCenter() {
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(DarkTheme.BG);

        JScrollPane chatScroll = DarkTheme.makeScrollPane(chatPane);

        JPanel chatArea = new JPanel(new BorderLayout());
        chatArea.setBackground(DarkTheme.BG);
        chatArea.add(chatScroll, BorderLayout.CENTER);
        lblTyping.setBorder(new EmptyBorder(4, 16, 4, 0));
        chatArea.add(lblTyping, BorderLayout.SOUTH);

        center.add(userListPanel, BorderLayout.WEST);
        center.add(chatArea,      BorderLayout.CENTER);
        return center;
    }

    // Input bar

    private JPanel buildInputBar() {
        JPanel bar = new JPanel(new BorderLayout(8, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(DarkTheme.BG2);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(DarkTheme.BORDER);
                g2.fillRect(0, 0, getWidth(), 1);
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(10, 14, 10, 14));

        JPanel inputWrap = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(DarkTheme.SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(DarkTheme.BORDER2);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
            }
        };
        inputWrap.setOpaque(false);
        inputWrap.setBorder(new EmptyBorder(4, 10, 4, 8));
        inputWrap.add(inputArea, BorderLayout.CENTER);

        JButton sendBtn = buildSendButton();
        JButton fileBtn = DarkTheme.makeIconButton("File", "Gui file");
        fileBtn.setPreferredSize(new Dimension(58, 48));
        fileBtn.addActionListener(e -> chooseAndSendFile());
        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        rightBtns.setOpaque(false);
        rightBtns.add(fileBtn);
        rightBtns.add(sendBtn);

        JPanel main = new JPanel(new BorderLayout(6, 0));
        main.setOpaque(false);
        main.add(inputWrap, BorderLayout.CENTER);
        main.add(rightBtns, BorderLayout.EAST);

        bar.add(main, BorderLayout.CENTER);
        return bar;
    }

    private JButton buildSendButton() {
        JButton sendBtn = new JButton("▶");
        sendBtn.setPreferredSize(new Dimension(48, 48));
        sendBtn.setBackground(DarkTheme.PRIMARY);
        sendBtn.setForeground(Color.WHITE);
        sendBtn.setBorderPainted(false);
        sendBtn.setFocusPainted(false);
        sendBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sendBtn.setToolTipText("Gui (Enter)");
        sendBtn.addActionListener(e -> sendCurrentMessage());
        return sendBtn;
    }

    // Chat pane & input area

    private JTextPane buildChatPane() {
        JTextPane pane = new JTextPane();
        pane.setEditable(false);
        pane.setBackground(DarkTheme.BG);
        pane.setForeground(DarkTheme.TEXT);
        pane.setFont(DarkTheme.FONT_BODY);
        pane.setBorder(new EmptyBorder(12, 16, 12, 16));
        pane.setContentType("text/html");
        pane.setText(buildHtmlBase(""));
        return pane;
    }

    private JTextArea buildInputArea() {
        JTextArea area = new JTextArea(2, 20);
        area.setFont(DarkTheme.FONT_BODY);
        area.setBackground(DarkTheme.SURFACE);
        area.setForeground(DarkTheme.TEXT);
        area.setCaretColor(DarkTheme.PRIMARY);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(new EmptyBorder(4, 2, 4, 2));
        area.setOpaque(false);
        area.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) {
                    e.consume();
                    sendCurrentMessage();
                }
            }
            @Override public void keyTyped(KeyEvent e) {
                if (chatListener != null) chatListener.onTyping(true);
            }
        });
        return area;
    }

    // === TV6: FILE & AVATAR (GD2 stubs) ===

    private void chooseAndSendFile() {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.1)
    }

    public void chooseAvatar() {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.4)
    }

    public void setUserAvatar(String username, String base64Data) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.4)
    }

    public void appendFileMessage(String msgId, String sender, String fileName,
                                  String base64Data, long timestamp, boolean isOwn) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.2)
    }

    public void appendPrivateFileMessage(String msgId, String from, String to,
                                         String fileName, String base64Data,
                                         long timestamp, boolean isOwn) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.2)
    }

    public void appendRoomFileMessage(String msgId, String roomId, String roomName,
                                      String sender, String fileName,
                                      String base64Data, long timestamp) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.2)
    }

    // === GD2 STUBS FOR TV2, TV3, TV4, TV5 ===

    public void appendMessage(String msgId, String sender, String text,
                              long timestamp, boolean isOwn) {
        // Stub GD1 - TV2 cai dat o GD2 (muc 2.2)
    }

    public void appendMessage(String msgId, String sender, String text, boolean isOwn) {
        appendMessage(msgId, sender, text, System.currentTimeMillis(), isOwn);
    }

    public void appendPrivateMessage(String msgId, String from, String to,
                                     String content, long timestamp, boolean isOwn) {
        // Stub GD1 - TV2 cai dat o GD2 (muc 2.3)
    }

    public void appendPrivateMessage(String msgId, String from, String to,
                                     String content, boolean isOwn) {
        appendPrivateMessage(msgId, from, to, content, System.currentTimeMillis(), isOwn);
    }

    public void appendRoomMessage(String msgId, String roomId, String roomName,
                                  String sender, String content, long timestamp) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.3)
    }

    public void appendRoomMessage(String msgId, String roomId, String roomName,
                                  String sender, String content) {
        appendRoomMessage(msgId, roomId, roomName, sender, content, System.currentTimeMillis());
    }

    public void appendHistorySeparator(String scope) {
        // Stub GD1 - TV4 cai dat o GD2 (muc 4.3)
    }

    public void setHistoryMode(boolean historyMode) {
        this.historyMode = historyMode;
    }

    public void applyEdit(String msgId, String newContent, String context) {
        // Stub GD1 - TV5 cai dat o GD2 (muc 5.2)
    }

    public void applyDelete(String msgId, String context) {
        // Stub GD1 - TV5 cai dat o GD2 (muc 5.3)
    }

    public void applyRecall(String msgId, String context, boolean isMine) {
        // Stub GD1 - TV5 cai dat o GD2 (muc 5.3)
    }

    // System message & HTML base (GD1 active)

    public void appendSystemMessage(String text) {
        if (currentTab == null) return;
        String html = "<div style='text-align:center;margin:12px 0;'>"
                    + "<span style='background:#1a1e3570;color:#94a3b8;"
                    + "border-radius:10px;padding:5px 14px;"
                    + "font-size:12px;border:1px solid #2a3060;'>"
                    + "i " + escHtml(text) + "</span></div>";
        appendToTab(currentTab, html);
    }

    private void appendToTab(TabInfo tab, String htmlFragment) {
        tab.htmlBody += htmlFragment;
        if (currentTab != null && currentTab.id.equals(tab.id)) {
            chatPane.setText(buildHtmlBase(tab.htmlBody));
            if (!historyMode) {
                scrollChatToBottom();
            }
        }
    }

    private String buildHtmlBase(String body) {
        return "<html><body style='"
             + "font-family:Segoe UI,sans-serif;"
             + "font-size:13px;"
             + "color:#e2e8f0;"
             + "background:#0d0f1a;"
             + "margin:0;padding:0;'>"
             + body
             + "</body></html>";
    }

    private void scrollChatToBottom() {
        SwingUtilities.invokeLater(() -> {
            JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, chatPane);
            if (sp != null) sp.getVerticalScrollBar().setValue(sp.getVerticalScrollBar().getMaximum());
        });
    }

    // Public API (GD1 active + stubs)

    public void setMyUsername(String name) {
        this.myUsername = name;
        userListPanel.setMyUsername(name);
    }

    public void setConnInfo(String info) {
        SwingUtilities.invokeLater(() -> lblConnInfo.setText(info));
    }

    public void markPingSent() { pingSentAt = System.currentTimeMillis(); }

    public void onPong() {
        if (pingSentAt == 0) return;
        long ms = System.currentTimeMillis() - pingSentAt;
        pingSentAt = 0;
        SwingUtilities.invokeLater(() -> {
            lblPing.setText("⚡ " + ms + " ms");
            lblPing.setForeground(ms < 50 ? DarkTheme.ONLINE :
                                  ms < 150 ? DarkTheme.WARNING : DarkTheme.DANGER);
        });
    }

    public void setOnlineUsersWithTime(Map<String, Long> userEpochMap) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void addOnlineUser(String name, long epochJoin) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void removeOnlineUser(String name, long epochLeft) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void showTyping(String text) {
        SwingUtilities.invokeLater(() -> lblTyping.setText(text));
    }

    public void clearChat() {
        if (currentTab != null) {
            currentTab.htmlBody   = "";
            currentTab.lastSender = "";
            chatPane.setText(buildHtmlBase(""));
        }
    }

    public void restoreDMTab(String partner) {
        // Stub GD1 - TV4 cai dat o GD2 (muc 4.2)
    }

    public void onRoomInvited(String roomId, String roomName) {
        onRoomInvited(roomId, roomName, "", "");
    }

    public void onRoomInvited(String roomId, String roomName, String creator, String membersCsv) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.3)
    }

    public void onRoomLeft(String roomId, String roomName) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.4)
    }

    public UserListPanel getUserListPanel()   { return userListPanel; }
    public String getRoomCreator(String id)   { return roomCreatorMap.getOrDefault(id, ""); }
    public Set<String> getRoomMembers(String id) {
        return new LinkedHashSet<>(roomMembersMap.getOrDefault(id, Collections.emptySet()));
    }
    public void setChatListener(ChatListener l) { this.chatListener = l; }
    public void requestInputFocus()             { inputArea.requestFocus(); }
    public String getCurrentTabType()           { return currentTab != null ? currentTab.type : TAB_GROUP; }
    public String getCurrentTabId()             { return currentTab != null ? currentTab.id   : "GROUP"; }

    // Send

    private void sendCurrentMessage() {
        String text = inputArea.getText().trim();
        if (text.isEmpty() || chatListener == null) return;

        if (currentTab == null || TAB_GROUP.equals(currentTab.type)) {
            chatListener.onSendMessage(text);
        } else if (TAB_PRIVATE.equals(currentTab.type)) {
            chatListener.onSendPrivate(currentTab.id, text);
        } else if (TAB_ROOM.equals(currentTab.type)) {
            chatListener.onSendRoomMessage(currentTab.id, text);
        }
        chatListener.onTyping(false);
        inputArea.setText("");
        inputArea.requestFocus();
    }

    // Helpers

    private Set<String> parseMembers(String membersCsv) {
        Set<String> members = new LinkedHashSet<>();
        if (membersCsv == null || membersCsv.trim().isEmpty()) return members;
        for (String part : membersCsv.split(",")) {
            String name = part.trim();
            if (!name.isEmpty()) members.add(name);
        }
        return members;
    }

    private void styleLabels() {
        lblConnInfo.setFont(DarkTheme.FONT_MONO);
        lblConnInfo.setForeground(DarkTheme.TEXT3);
        lblTyping.setFont(DarkTheme.FONT_SMALL);
        lblTyping.setForeground(DarkTheme.TEXT3);
        lblOnlineStatus.setFont(DarkTheme.FONT_SMALL);
        lblOnlineStatus.setForeground(DarkTheme.ONLINE);
        lblRoomTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblRoomTitle.setForeground(DarkTheme.TEXT);
    }

    private JLabel buildPingLabel() {
        JLabel l = new JLabel("⚡ --ms");
        l.setFont(DarkTheme.FONT_MONO);
        l.setForeground(DarkTheme.ONLINE);
        l.setBorder(new DarkTheme.RoundBorder(new Color(0x06b6d4), 10, 3));
        return l;
    }

    private JSeparator buildSeparator() {
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(1, 16));
        sep.setForeground(DarkTheme.BORDER2);
        return sep;
    }

    private static String escHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String colorToHex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
