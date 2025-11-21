package tcpapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class ClientGUI extends JFrame {
    private final JPanel displayPanel = new JPanel(new BorderLayout());
    private final JTextArea logArea = new JTextArea();
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;

    // thread listener
    private Thread listenerThread;
    private volatile boolean running = false;

    public ClientGUI() {
        // --- UI setup (giữ nguyên giao diện của bạn) ---
        setTitle("Digital Assistant Client - TCP Clock");
        setSize(950, 650);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE); // xử lý đóng thủ công để đóng socket sạch
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(12, 12));
        getContentPane().setBackground(new Color(240, 245, 250));

        JLabel header = new JLabel("📌 Chọn chức năng hiển thị", SwingConstants.CENTER);
        header.setFont(new Font("Segoe UI", Font.BOLD, 20));
        header.setBorder(new EmptyBorder(10, 10, 10, 10));
        header.setOpaque(true);
        header.setBackground(new Color(60, 120, 200));
        header.setForeground(Color.WHITE);
        add(header, BorderLayout.NORTH);

        // --- Thanh nút ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
        String[] buttons = {"Time VN", "Time Mỹ", "Time Anh", "Date", "DateTime"};
        for (String b : buttons) {
            JButton btn = new JButton(b);
            btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
            btn.setBackground(new Color(80, 140, 220));
            btn.setForeground(Color.WHITE);
            btn.setFocusPainted(false);
            btn.setPreferredSize(new Dimension(120, 40));
            btn.addActionListener(e -> onCommand(b));
            buttonPanel.add(btn);
        }
        add(buttonPanel, BorderLayout.SOUTH);

        // --- Khu hiển thị ---
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(0.7);
        split.setBorder(null);

        displayPanel.setBackground(Color.WHITE);
        JLabel welcome = new JLabel("<html><center><h2>Welcome</h2><p>Bấm nút để hiển thị</p></center></html>", SwingConstants.CENTER);
        welcome.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        displayPanel.add(welcome, BorderLayout.CENTER);
        split.setLeftComponent(displayPanel);

        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Log"));
        split.setRightComponent(logScroll);

        add(split, BorderLayout.CENTER);

        // Khi đóng cửa sổ -> đóng socket + dừng listener
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownAndExit();
            }
        });

        setVisible(true);

        // --- Kết nối server và start listener ---
        connectToServer();
    }

    private void connectToServer() {
        try {
            socket = new Socket("localhost", 12345);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            log("✅ Kết nối tới server thành công: " + socket.getRemoteSocketAddress());

            // start listener thread
            running = true;
            listenerThread = new Thread(this::listenFromServer, "Server-Listener");
            listenerThread.setDaemon(true);
            listenerThread.start();

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "❌ Không thể kết nối tới server.\nHãy chạy server trước!",
                    "Lỗi kết nối", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    // Thread luôn lắng nghe server. Nếu server đóng -> readLine() trả về null -> showServerDisconnected()
    private void listenFromServer() {
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                final String msg = line;
                // Log các tin nhắn server trả về (nếu có)
                SwingUtilities.invokeLater(() -> log("📥 Từ server: " + msg));
            }
            // nếu ra khỏi vòng while do line == null => server đã đóng kết nối
            if (running) {
                showServerDisconnected();
            }
        } catch (IOException e) {
            if (running) {
                showServerDisconnected();
            }
        }
    }

    private void onCommand(String cmd) {
        log("Button: " + cmd);

        // ánh xạ nút → lệnh gửi server
        String serverCmd = "";
        switch (cmd) {
            case "Time VN": serverCmd = "TIMEVN"; break;
            case "Time Mỹ": serverCmd = "TIMEMY"; break;
            case "Time Anh": serverCmd = "TIMEANH"; break;
            case "Date": serverCmd = "DATEVN"; break;
            case "DateTime": serverCmd = "DATETIME"; break;
        }

        // gửi lệnh sang server (không chờ phản hồi ở đây)
        if (!serverCmd.isEmpty()) {
            try {
                out.println(serverCmd);
                out.flush();
                log("📤 Gửi lệnh tới server: " + serverCmd);
            } catch (Exception ex) {
                // nếu lỗi khi gửi -> coi như mất kết nối
                showServerDisconnected();
                return;
            }
        }

        // hiển thị giao diện như code cũ (analog clock / calendar)
        displayPanel.removeAll();
        switch (cmd) {
            case "Time VN":
                displayPanel.add(new AnalogClockContainer("Asia/Ho_Chi_Minh", "Giờ Việt Nam"), BorderLayout.CENTER);
                break;
            case "Time Mỹ":
                displayPanel.add(new AnalogClockContainer("America/New_York", "Giờ Mỹ (New York)"), BorderLayout.CENTER);
                break;
            case "Time Anh":
                displayPanel.add(new AnalogClockContainer("Europe/London", "Giờ Anh (London)"), BorderLayout.CENTER);
                break;
            case "Date":
                displayPanel.add(new CalendarPanel(), BorderLayout.CENTER);
                break;
            case "DateTime":
                JSplitPane p = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
                p.setResizeWeight(0.5);
                p.setLeftComponent(new AnalogClockContainer("Asia/Ho_Chi_Minh", "Giờ Việt Nam"));
                p.setRightComponent(new CalendarPanel());
                displayPanel.add(p, BorderLayout.CENTER);
                break;
        }

        displayPanel.revalidate();
        displayPanel.repaint();
    }

    // Hiển thị thông báo và thoát client khi server disconnect
    private void showServerDisconnected() {
        running = false;
        // đóng tài nguyên
        try { if (in != null) in.close(); } catch (IOException ignored) {}
        try { if (out != null) out.close(); } catch (Exception ignored) {}
        try { if (socket != null && !socket.isClosed()) socket.close(); } catch (IOException ignored) {}

        SwingUtilities.invokeLater(() -> {
            log("❌ Mất kết nối với server!");
            JOptionPane.showMessageDialog(this,
                    "Server đã đóng hoặc mất kết nối. Ứng dụng sẽ thoát.",
                    "Mất kết nối", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        });
    }

    // Shutdown sạch khi đóng cửa sổ
    private void shutdownAndExit() {
        running = false;
        try {
            if (listenerThread != null && listenerThread.isAlive()) listenerThread.interrupt();
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
        dispose();
        System.exit(0);
    }

    private void log(String s) {
        logArea.append("[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + s + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    // --- Analog Clock ---
    static class AnalogClockContainer extends JPanel {
        public AnalogClockContainer(String zoneId, String title) {
            setLayout(new BorderLayout());
            setBackground(Color.WHITE);
            AnalogClockPanel clock = new AnalogClockPanel(zoneId);
            add(clock, BorderLayout.CENTER);

            JLabel digital = new JLabel("", SwingConstants.CENTER);
            digital.setFont(new Font("Consolas", Font.BOLD, 28));
            digital.setBorder(new EmptyBorder(8, 8, 8, 8));
            add(digital, BorderLayout.SOUTH);

            JLabel header = new JLabel(title, SwingConstants.CENTER);
            header.setFont(new Font("Segoe UI", Font.BOLD, 18));
            header.setForeground(new Color(60, 120, 200));
            add(header, BorderLayout.NORTH);

            Timer t = new Timer(1000, e -> {
                ZonedDateTime zdt = ZonedDateTime.now(ZoneId.of(zoneId));
                digital.setText(zdt.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            });
            t.setInitialDelay(0);
            t.start();
        }
    }

    static class AnalogClockPanel extends JComponent {
        private final Timer repaintTimer;
        private final String zoneId;
        public AnalogClockPanel(String zoneId) {
            this.zoneId = zoneId;
            setPreferredSize(new Dimension(420, 420));
            repaintTimer = new Timer(1000, e -> repaint());
            repaintTimer.start();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            int size = Math.min(w, h) - 40;
            int cx = w / 2, cy = h / 2, r = size / 2;

            GradientPaint gp = new GradientPaint(0, 0, new Color(240, 240, 255), w, h, new Color(200, 220, 255));
            g.setPaint(gp);
            g.fillOval(cx - r - 10, cy - r - 10, (r + 10) * 2, (r + 10) * 2);

            g.setColor(new Color(50, 90, 160));
            g.setStroke(new BasicStroke(6f));
            g.drawOval(cx - r, cy - r, r * 2, r * 2);

            g.setColor(Color.BLACK);
            for (int i = 0; i < 60; i++) {
                double ang = Math.toRadians(i * 6 - 90);
                int len = (i % 5 == 0) ? 15 : 6;
                int x1 = cx + (int) ((r - 5) * Math.cos(ang));
                int y1 = cy + (int) ((r - 5) * Math.sin(ang));
                int x2 = cx + (int) ((r - len) * Math.cos(ang));
                int y2 = cy + (int) ((r - len) * Math.sin(ang));
                g.drawLine(x1, y1, x2, y2);
            }

            ZonedDateTime now = ZonedDateTime.now(ZoneId.of(zoneId));
            int hour = now.getHour() % 12;
            int minute = now.getMinute();
            int second = now.getSecond();

            double secAng = second * 6;
            double minAng = minute * 6 + second * 0.1;
            double hourAng = hour * 30 + minute * 0.5;

            drawHand(g, cx, cy, hourAng, r * 0.5, 8f, new Color(30, 30, 30));
            drawHand(g, cx, cy, minAng, r * 0.7, 5f, new Color(30, 100, 200));
            drawHand(g, cx, cy, secAng, r * 0.85, 2f, Color.RED);

            g.setColor(Color.BLACK);
            g.fillOval(cx - 6, cy - 6, 12, 12);
            g.dispose();
        }

        private void drawHand(Graphics2D g, int cx, int cy, double angDeg, double len, float width, Color color) {
            double rad = Math.toRadians(angDeg - 90);
            int x2 = cx + (int) (len * Math.cos(rad));
            int y2 = cy + (int) (len * Math.sin(rad));
            g.setColor(color);
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(cx, cy, x2, y2);
        }
    }

    // --- Calendar ---
    static class CalendarPanel extends JPanel {
        public CalendarPanel() {
            setLayout(new BorderLayout(8, 8));
            setBackground(Color.WHITE);

            LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            YearMonth ym = YearMonth.of(today.getYear(), today.getMonth());
            int days = ym.lengthOfMonth();
            LocalDate first = ym.atDay(1);
            int startDow = first.getDayOfWeek().getValue() % 7;

            JPanel grid = new JPanel(new GridLayout(0, 7, 5, 5));
            grid.setBackground(Color.WHITE);
            grid.setBorder(new EmptyBorder(10, 10, 10, 10));

            String[] hd = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
            for (String s : hd) {
                JLabel l = new JLabel(s, SwingConstants.CENTER);
                l.setFont(new Font("Segoe UI", Font.BOLD, 14));
                l.setForeground(new Color(50, 90, 160));
                grid.add(l);
            }
            for (int i = 0; i < startDow; i++) grid.add(new JLabel(""));

            for (int d = 1; d <= days; d++) {
                JLabel day = new JLabel(String.valueOf(d), SwingConstants.CENTER);
                day.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                day.setOpaque(true);
                if (d == today.getDayOfMonth()) {
                    day.setBackground(new Color(255, 210, 120));
                    day.setFont(new Font("Segoe UI", Font.BOLD, 16));
                    day.setBorder(BorderFactory.createLineBorder(Color.ORANGE, 2));
                } else {
                    day.setBackground(Color.WHITE);
                }
                grid.add(day);
            }

            JLabel header = new JLabel(ym.getMonth().toString() + " " + ym.getYear(), SwingConstants.CENTER);
            header.setFont(new Font("Segoe UI", Font.BOLD, 20));
            header.setForeground(new Color(50, 90, 160));
            add(header, BorderLayout.NORTH);
            add(grid, BorderLayout.CENTER);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ClientGUI::new);
    }
}
