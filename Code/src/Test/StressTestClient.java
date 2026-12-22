package Test;

import java.io.*;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

public class StressTestClient {

    static AtomicInteger loginOk    = new AtomicInteger(0);
    static AtomicInteger loginFail  = new AtomicInteger(0);
    static AtomicInteger msgSentOk  = new AtomicInteger(0);
    static AtomicInteger msgFail    = new AtomicInteger(0);

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port    = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
        int numClients = args.length > 2 ? Integer.parseInt(args[2]) : 5;
        int numMsgs    = args.length > 3 ? Integer.parseInt(args[3]) : 10;

        System.out.println("===== BAT DAU TEST =====");
        System.out.println("Host: " + host + "  Port: " + port);
        System.out.println("So client gia lap: " + numClients);
        System.out.println("So tin nhan moi client gui: " + numMsgs);
        System.out.println("=========================");

        long startAll = System.currentTimeMillis();
        Thread[] threads = new Thread[numClients];

        for (int i = 0; i < numClients; i++) {
            final int id = i;
            threads[i] = new Thread(() -> runOneClient(host, port, id, numMsgs));
            threads[i].start();
        }

        for (Thread t : threads) t.join();

        long endAll = System.currentTimeMillis();

        System.out.println("\n===== KET QUA TONG =====");
        System.out.println("Tong thoi gian chay: " + (endAll - startAll) + " ms");
        System.out.println("Login thanh cong: " + loginOk.get() + " / " + numClients);
        System.out.println("Login that bai  : " + loginFail.get());
        System.out.println("Tin nhan gui OK : " + msgSentOk.get() + " / " + (numClients * numMsgs));
        System.out.println("Tin nhan loi    : " + msgFail.get());
        System.out.println("=========================");
    }

    private static void runOneClient(String host, int port, int id, int numMsgs) {
        String username = "stress_" + id + "_" + System.currentTimeMillis() % 100000;
        String password = "123456";

        try (Socket socket = new Socket(host, port)) {
            socket.setTcpNoDelay(true);
            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), "UTF-8"));
            PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);

            // Dang ky tai khoan test (moi client 1 ten rieng, tranh trung)
            out.println("REGISTER:" + username + ":" + password);
            String regResp = in.readLine();
            System.out.println("[Client " + id + "] REGISTER -> " + regResp);

            // Dang nhap
            long t0 = System.currentTimeMillis();
            out.println("LOGIN:" + username + ":" + password);
            String loginResp = readUntilAuth(in);
            long t1 = System.currentTimeMillis();

            if (loginResp != null && loginResp.startsWith("AUTH_OK")) {
                loginOk.incrementAndGet();
                System.out.println("[Client " + id + "] Login OK trong " + (t1 - t0) + " ms");
            } else {
                loginFail.incrementAndGet();
                System.out.println("[Client " + id + "] Login THAT BAI: " + loginResp);
                return;
            }

            // Gui tin nhan lien tuc vao GROUP
            for (int m = 0; m < numMsgs; m++) {
                try {
                    long ts = System.currentTimeMillis();
                    out.println("GROUP:test-msg-" + id + "-" + m + "-" + ts);
                    msgSentOk.incrementAndGet();
                    Thread.sleep(20); // giam 20ms giua cac tin, co the chinh de tang do "stress"
                } catch (Exception e) {
                    msgFail.incrementAndGet();
                }
            }

            out.println("LOGOUT");
            System.out.println("[Client " + id + "] Da gui xong " + numMsgs + " tin, ngat ket noi.");

        } catch (IOException e) {
            loginFail.incrementAndGet();
            System.out.println("[Client " + id + "] LOI KET NOI: " + e.getMessage());
        }
    }

    // Doc cac dong tra ve tu server cho den khi gap AUTH_OK / AUTH_FAIL
    private static String readUntilAuth(BufferedReader in) {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("AUTH_OK") || line.startsWith("AUTH_FAIL")) {
                    return line;
                }
            }
        } catch (IOException e) {
            return "READ_ERROR:" + e.getMessage();
        }
        return null;
    }
}
