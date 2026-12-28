package UI;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/**
 * UserListPanel - Sidebar 3 tab (Phong chat / Online / Offline).
 * Giai doan 1 (TV6): Dung khung giao dien va cac ham stub.
 */
public class UserListPanel extends JPanel {

    // Callbacks
    public interface UserClickListener {
        void onUserClicked(String username);
    }

    public interface RoomClickListener {
        void onRoomClicked(String roomId, String roomName);
    }

    public interface RoomLeaveListener {
        void onRoomLeave(String roomId);
    }

    public interface RoomManageListener {
        void onRoomManage(String roomId, String roomName);
    }

    public interface MyAvatarClickListener {
        void onMyAvatarRightClicked();
    }

    // Data
    private final Map<String, Long>   onlineMap  = new LinkedHashMap<>();
    private final Map<String, Long>   offlineMap = new LinkedHashMap<>();
    private final Map<String, String> roomMap    = new LinkedHashMap<>();
    private final Map<String, Image>  avatarMap  = new HashMap<>();

    // Models
    private final DefaultListModel<String> onlineModel  = new DefaultListModel<>();
    private final DefaultListModel<String> offlineModel = new DefaultListModel<>();
    private final DefaultListModel<String> roomIdModel  = new DefaultListModel<>();
    private final DefaultListModel<String> roomLblModel = new DefaultListModel<>();

    // Lists
    private final JList<String> onlineList;
    private final JList<String> offlineList;
    private final JList<String> roomList;

    // Labels / badges
    private final JLabel lblOnlineBadge;
    private final JLabel lblOfflineBadge;
    private final JLabel lblRoomBadge;

    // Tab buttons
    private final JButton btnTabRoom;
    private final JButton btnTabOnline;
    private final JButton btnTabOffline;

    // Tab content cards
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel     cardPanel;

    private static final String CARD_ROOMS   = "ROOMS";
    private static final String CARD_ONLINE  = "ONLINE";
    private static final String CARD_OFFLINE = "OFFLINE";

    // State
    private String                myUsername = "";
    private UserClickListener     clickListener;
    private RoomClickListener     roomClickListener;
    private RoomLeaveListener     roomLeaveListener;
    private RoomManageListener    roomManageListener;
    private MyAvatarClickListener myAvatarClickListener;
    private String                activeCard = CARD_ROOMS;

    public UserListPanel() {
        setLayout(new BorderLayout());
        setBackground(DarkTheme.BG2);
        setPreferredSize(new Dimension(220, 0));
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, DarkTheme.BORDER));

        lblRoomBadge    = makeBadge("0", DarkTheme.PRIMARY);
        lblOnlineBadge  = makeBadge("0", DarkTheme.ONLINE);
        lblOfflineBadge = makeBadge("0", DarkTheme.TEXT3);

        btnTabRoom    = makeTabButton("💬", "Phòng", CARD_ROOMS);
        btnTabOnline  = makeTabButton("●",  "Online", CARD_ONLINE);
        btnTabOffline = makeTabButton("○",  "Offline", CARD_OFFLINE);

        JPanel tabBar = new JPanel(new GridLayout(1, 3, 0, 0));
        tabBar.setBackground(DarkTheme.BG);
        tabBar.setPreferredSize(new Dimension(0, 42));
        tabBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, DarkTheme.BORDER));
        tabBar.add(btnTabRoom);
        tabBar.add(btnTabOnline);
        tabBar.add(btnTabOffline);

        roomList    = makeList(roomLblModel, "ROOM");
        onlineList  = makeList(onlineModel,  "ONLINE");
        offlineList = makeList(offlineModel, "OFFLINE");

        cardPanel = new JPanel(cardLayout);
        cardPanel.setBackground(DarkTheme.BG2);

        cardPanel.add(buildRoomCard(), CARD_ROOMS);
        cardPanel.add(buildUserCard(onlineList,  lblOnlineBadge,  "● ONLINE",  DarkTheme.ONLINE), CARD_ONLINE);
        cardPanel.add(buildUserCard(offlineList, lblOfflineBadge, "○ OFFLINE", DarkTheme.TEXT3),  CARD_OFFLINE);

        add(tabBar,    BorderLayout.NORTH);
        add(cardPanel, BorderLayout.CENTER);

        selectTab(CARD_ROOMS);
        addRoom("GROUP", "Phòng chung");
    }

    // Public API

    public void setMyUsername(String name)                        { this.myUsername = name; }
    public void setUserClickListener(UserClickListener l)         { this.clickListener = l; }
    public void setRoomClickListener(RoomClickListener l)         { this.roomClickListener = l; }
    public void setRoomLeaveListener(RoomLeaveListener l)         { this.roomLeaveListener = l; }
    public void setRoomManageListener(RoomManageListener l)       { this.roomManageListener = l; }
    public void setMyAvatarClickListener(MyAvatarClickListener l) { this.myAvatarClickListener = l; }

    public int getOnlineCount() { return onlineMap.size(); }

    public List<String> getOnlineUserNames() {
        return new ArrayList<>(onlineMap.keySet());
    }

    public List<String> getKnownUserNames() {
        LinkedHashSet<String> users = new LinkedHashSet<>();
        users.addAll(onlineMap.keySet());
        users.addAll(offlineMap.keySet());
        return new ArrayList<>(users);
    }

    // === TV6: AVATAR (GD2 stub) ===
    public void setUserAvatar(String username, String base64Data) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.4)
    }

    // === TV3: SIDEBAR & ROOMS (GD2 stubs) ===
    public void setOnlineUsersWithTime(Map<String, Long> userEpochMap) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void addOnlineUser(String name, long epochJoin) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void removeOnlineUser(String name, long epochLeft) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.1)
    }

    public void addRoom(String roomId, String roomName) {
        // Stub GD1 - TV3 cai dat day du o GD2 (muc 3.3)
    }

    public void removeRoom(String roomId) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.4)
    }

    public static String formatTimeAgo(long epochMillis) {
        return "";
    }

    // Rebuild helpers

    private void rebuildOnlineList() {
        onlineModel.clear();
        for (String u : onlineMap.keySet()) onlineModel.addElement(u);
        lblOnlineBadge.setText(String.valueOf(onlineModel.size()));
        onlineList.repaint();
    }

    private void rebuildOfflineList() {
        offlineModel.clear();
        for (String u : offlineMap.keySet()) offlineModel.addElement(u);
        lblOfflineBadge.setText(String.valueOf(offlineModel.size()));
        offlineList.repaint();
    }

    private void rebuildRoomList() {
        roomIdModel.clear();
        roomLblModel.clear();
        for (Map.Entry<String, String> e : roomMap.entrySet()) {
            roomIdModel.addElement(e.getKey());
            roomLblModel.addElement(e.getValue());
        }
        lblRoomBadge.setText(String.valueOf(roomMap.size()));
        roomList.repaint();
    }

    private void refreshOfflineLabels() {
        offlineList.repaint();
    }

    // Tab switching

    private void selectTab(String card) {
        activeCard = card;
        cardLayout.show(cardPanel, card);
        updateTabStyles();
    }

    private void updateTabStyles() {
        styleTab(btnTabRoom,    activeCard.equals(CARD_ROOMS));
        styleTab(btnTabOnline,  activeCard.equals(CARD_ONLINE));
        styleTab(btnTabOffline, activeCard.equals(CARD_OFFLINE));
    }

    private void styleTab(JButton btn, boolean active) {
        btn.setForeground(active ? DarkTheme.PRIMARY : DarkTheme.TEXT3);
        btn.setBackground(active ? DarkTheme.SURFACE : DarkTheme.BG);
        btn.setFont(new Font("Segoe UI", active ? Font.BOLD : Font.PLAIN, 11));
        btn.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, active ? 2 : 0, 0, DarkTheme.PRIMARY),
            BorderFactory.createEmptyBorder(6, 4, 6, 4)
        ));
    }

    // Build helpers

    private JButton makeTabButton(String icon, String label, String card) {
        JButton btn = new JButton("<html><center>" + icon + "<br><small>" + label + "</small></center></html>");
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> selectTab(card));
        return btn;
    }

    private JPanel buildRoomCard() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(DarkTheme.BG2);

        JPanel header = buildSectionHeader("💬  PHÒNG CHAT", lblRoomBadge);
        JScrollPane scroll = DarkTheme.makeScrollPane(roomList);
        scroll.setBackground(DarkTheme.BG2);
        scroll.getViewport().setBackground(DarkTheme.BG2);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildUserCard(JList<String> list, JLabel badge, String title, Color badgeColor) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(DarkTheme.BG2);

        JPanel header = buildSectionHeader(title, badge);
        JScrollPane scroll = DarkTheme.makeScrollPane(list);
        scroll.setBackground(DarkTheme.BG2);
        scroll.getViewport().setBackground(DarkTheme.BG2);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildSectionHeader(String title, JLabel badge) {
        JLabel lbl = new JLabel(title);
        lbl.setFont(DarkTheme.FONT_LABEL);
        lbl.setForeground(DarkTheme.TEXT3);

        JPanel row = new JPanel(new BorderLayout());
        row.setBackground(DarkTheme.BG2);
        row.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        row.add(lbl,   BorderLayout.WEST);
        row.add(badge, BorderLayout.EAST);
        return row;
    }

    private JList<String> makeList(DefaultListModel<String> model, String kind) {
        JList<String> list = new JList<>(model);
        list.setBackground(DarkTheme.BG2);
        list.setForeground(DarkTheme.TEXT);
        list.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        list.setFixedCellHeight(52);
        return list;
    }

    private JLabel makeBadge(String text, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(DarkTheme.FONT_MONO);
        l.setForeground(color);
        l.setHorizontalAlignment(SwingConstants.CENTER);
        l.setBorder(BorderFactory.createEmptyBorder(1, 7, 1, 7));
        return l;
    }

    // Popup stubs (GD2: TV3 room popup & TV6 avatar popup)
    private void showRoomPopup(JList<String> list, MouseEvent e) {
        // Stub GD1 - TV3 cai dat o GD2 (muc 3.4)
    }

    private void showMyAvatarPopup(JList<String> list, DefaultListModel<String> model, MouseEvent e) {
        // Stub GD1 - TV6 cai dat o GD2 (muc 6.4)
    }
}
