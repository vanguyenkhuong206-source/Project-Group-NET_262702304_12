package UI;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.FileInputStream;
import java.util.Properties;

/**
 * LoginPanel — Màn hình đăng nhập.
 *
 * Thay đổi so với bản gốc:
 *  - Có ô nhập Password
 *  - Đọc host/port mặc định từ config.properties
 *  - Callback LoginListener trả về password
 *  - Sử dụng ChatFrame.doLogin() để xử lý kết nối thực sự
 */
public class LoginPanel extends JPanel {

    @FunctionalInterface
    public interface LoginListener {
        void onConnect(String username, String password, String host, int port);
        default void onRegister(String username, String password, String host, int port) {}
    }

    private final JTextField     tfUsername = new JTextField(15);
    private final JTextField     tfHost     = new JTextField("127.0.0.1", 15);
    private final JTextField     tfPort     = new JTextField("8080", 15);
    private final JPasswordField tfPassword = new JPasswordField(15);
    private final JButton        btnConnect = new JButton("Kết nối");
    private final JButton        btnRegister = new JButton("Đăng ký");
    private final JLabel         lblStatus  = new JLabel(" ");
    private       LoginListener  loginListener;


















    public LoginPanel() {
        setLayout(new GridLayout(0, 2, 6, 6));
        add(new JLabel("Tên người dùng"));
        add(tfUsername);
        add(new JLabel("Mật khẩu"));
        add(tfPassword);
        add(new JLabel("Server IP"));
        add(tfHost);
        add(new JLabel("Port"));
        add(tfPort);
        add(btnConnect);
        add(btnRegister);
        add(lblStatus);
        btnConnect.addActionListener(e -> doConnect());
        btnRegister.addActionListener(e -> doRegister());
    }









































































































































































    private void doRegister() {
        if (loginListener != null) loginListener.onRegister(tfUsername.getText().trim(),
            getPassword(), tfHost.getText().trim(), Integer.parseInt(tfPort.getText().trim()));
    }

    private void doConnect() {
        if (loginListener != null) loginListener.onConnect(tfUsername.getText().trim(),
            getPassword(), tfHost.getText().trim(), Integer.parseInt(tfPort.getText().trim()));
    }























































    public void showStatus(String msg)              { lblStatus.setText(msg); }
    public void showStatus(String msg, Color color) { lblStatus.setForeground(color); lblStatus.setText(msg); }


    public String getPassword() { return new String(tfPassword.getPassword()); }
    public void resetConnectButton() {
        SwingUtilities.invokeLater(() -> {
            btnConnect.setEnabled(true);
            btnRegister.setEnabled(true);
        });
    }
    public void setLoginListener(LoginListener l) { this.loginListener = l; }

    // Entry point

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("NetChat — Đăng nhập");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(420, 560);
            frame.setLocationRelativeTo(null);

            LoginPanel panel = new LoginPanel();

            frame.add(panel);

            panel.setLoginListener(new LoginListener() {
                @Override
                public void onConnect(String username, String password, String host, int port) {
                    ChatFrame.doLogin(frame, panel, username, password, host, port);
                }

                @Override
                public void onRegister(String username, String password, String host, int port) {
                    ChatFrame.doRegister(frame, panel, username, password, host, port);
                }
            });

            frame.setVisible(true);
        });
    }


















































































































}
