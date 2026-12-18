package Server;

import Logging.SystemLogger;

import java.io.*;
import java.net.*;
import java.util.Properties;

/**
 * Entry point cua Server.
 *
 * Khoi dong: chay main() -> lang nghe port tu config.properties (mac dinh 8080)
 * Moi client ket noi -> tao ClientHandler tren thread rieng.
 */
public class Server {

    public static void main(String[] args) {
        int port = readPort();
        UserManager userManager = new UserManager();

        SystemLogger.info("NetChat Server khoi dong tren cong " + port);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            serverSocket.setReuseAddress(true);
            SystemLogger.info("Dang cho client ket noi...");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                clientSocket.setTcpNoDelay(true);   // giam latency, ping chinh xac hon
                SystemLogger.info("Client moi ket noi: "
                    + clientSocket.getInetAddress().getHostAddress()
                    + ":" + clientSocket.getPort());

                ClientHandler handler = new ClientHandler(clientSocket, userManager);
                Thread t = new Thread(handler, "client-" + clientSocket.getPort());
                t.setDaemon(true);
                t.start();
            }

        } catch (IOException e) {
            SystemLogger.error("Server loi: " + e.getMessage());
            System.exit(1);
        }
    }

    /** Doc server.port tu config.properties, mac dinh 8080. */
    private static int readPort() {
        try (FileInputStream fis = new FileInputStream("config.properties")) {
            Properties p = new Properties();
            p.load(fis);
            int port = Integer.parseInt(p.getProperty("server.port", "8080").trim());
            if (port < 1 || port > 65535) throw new NumberFormatException("Port ngoai pham vi");
            return port;
        } catch (Exception e) {
            SystemLogger.warning("Khong doc duoc config, dung port mac dinh 8080. Ly do: " + e.getMessage());
            return 8080;
        }
    }
}
