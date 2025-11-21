package tcpapp;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class ServerGUI extends JFrame {
    private JTextArea logArea;
    private ServerSocket serverSocket;

    public ServerGUI() {
        setTitle("Server - TCP Clock");
        setSize(600, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        logArea = new JTextArea();
        logArea.setEditable(false);
        add(new JScrollPane(logArea), BorderLayout.CENTER);

        setVisible(true);

        new Thread(this::startServer).start();
    }

    private void startServer() {
        try {
            serverSocket = new ServerSocket(12345);
            log("✅ Server đang lắng nghe tại cổng 12345...");

            while (true) {
                Socket socket = serverSocket.accept();
                log("🔗 Client kết nối: " + socket);

                new Thread(() -> handleClient(socket)).start();
            }
        } catch (IOException e) {
            log("❌ Lỗi server: " + e.getMessage());
        }
    }

    private void handleClient(Socket socket) {
        try (
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            String line;
            while ((line = in.readLine()) != null) {
                log("📥 Lệnh từ client: " + line);
                String response = processCommand(line);
                out.println(response);
                log("📤 Đã gửi kết quả về client");
            }
        } catch (IOException e) {
            log("❌ Lỗi client: " + e.getMessage());
        }
    }

    private String processCommand(String cmd) {
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");
        DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        return switch (cmd.toUpperCase()) {
            case "TIMEVN" -> "Giờ VN: " + LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(timeFmt);
            case "TIMEMY" -> "Giờ Mỹ: " + LocalTime.now(ZoneId.of("America/New_York")).format(timeFmt);
            case "TIMEANH" -> "Giờ Anh: " + LocalTime.now(ZoneId.of("Europe/London")).format(timeFmt);
            case "DATEVN" -> "Ngày VN: " + LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            case "DATEMY" -> "Ngày Mỹ: " + LocalDate.now(ZoneId.of("America/New_York"));
            case "DATEANH" -> "Ngày Anh: " + LocalDate.now(ZoneId.of("Europe/London"));
            case "DATETIME" -> "DateTime VN: " + LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(dtFmt);
            default -> "❌ Lệnh không hợp lệ!";
        };
    }

    private void log(String msg) {
        SwingUtilities.invokeLater(() -> logArea.append(msg + "\n"));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ServerGUI::new);
    }
}
