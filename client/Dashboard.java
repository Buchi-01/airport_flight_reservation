package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class Dashboard extends JFrame {
    private int notifCount = 0;

    public Dashboard(Client client, String role, String name) {
        super("Airport Reservation System - " + name + " (" + role + ")");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(UiUtil.BG_CANVAS);
        setLayout(new BorderLayout());
        boolean admin = "ADMIN".equals(role);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UiUtil.FONT_BOLD);
        tabs.setBorder(new EmptyBorder(10, 14, 14, 14));
        tabs.setBackground(UiUtil.BG_CANVAS);

        BookingHistory history = admin ? null : new BookingHistory(client);
        Runnable onBooked = admin ? null : history::refresh;
        FlightSearch search = new FlightSearch(client, this, !admin, onBooked);
        tabs.addTab("  Flights  ", search);

        if (admin) {
            tabs.addTab("  Admin Management  ", new AdminPanel(client));
        } else {
            tabs.addTab("  My Bookings  ", history);

            JTextArea log = new JTextArea();
            log.setEditable(false);
            log.setFont(new Font(UiUtil.FONT_FAMILY, Font.PLAIN, 13));
            log.setForeground(UiUtil.TEXT_PRIMARY);
            log.setBackground(Color.WHITE);
            log.setLineWrap(true);
            log.setWrapStyleWord(true);
            log.setBorder(new EmptyBorder(12, 14, 12, 14));

            JPanel notifPanel = new JPanel(new BorderLayout(0, 10));
            notifPanel.setBackground(UiUtil.BG_CANVAS);
            notifPanel.setBorder(new EmptyBorder(12, 6, 6, 6));

            JPanel notifHeader = UiUtil.cardPanel(new BorderLayout(), 10, 14);
            JLabel notifTitle = new JLabel("Live Flight Status Updates");
            notifTitle.setFont(UiUtil.FONT_SECTION);
            JButton clearLog = UiUtil.secondaryButton("Clear Log");
            clearLog.addActionListener(e -> {
                log.setText("");
                notifCount = 0;
                tabs.setTitleAt(2, "  Notifications  ");
            });
            notifHeader.add(notifTitle, BorderLayout.WEST);
            notifHeader.add(clearLog, BorderLayout.EAST);

            JScrollPane logScroll = new JScrollPane(log);
            logScroll.setBorder(BorderFactory.createLineBorder(UiUtil.BORDER_LIGHT, 1));
            notifPanel.add(notifHeader, BorderLayout.NORTH);
            notifPanel.add(logScroll, BorderLayout.CENTER);

            tabs.addTab("  Notifications  ", notifPanel);

            client.setNotificationListener(msg -> SwingUtilities.invokeLater(() -> {
                String ts = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
                log.append("[" + ts + "]  " + msg + "\n");
                notifCount++;
                tabs.setTitleAt(2, "  Notifications (" + notifCount + ")  ");
                search.refresh();
                history.refresh();
                JOptionPane.showMessageDialog(this, msg, "Flight Notification", JOptionPane.WARNING_MESSAGE);
            }));

            // Fetch any notifications generated while this passenger was offline
            Message pending = UiUtil.call(this, client, new Message(Protocol.NOTIFICATIONS));
            if (pending != null && pending.isOk() && !pending.getArgs().isEmpty()) {
                StringBuilder summary = new StringBuilder();
                for (String item : pending.getArgs()) {
                    log.append(item + "\n");
                    notifCount++;
                    summary.append("• ").append(item).append("\n");
                }
                tabs.setTitleAt(2, "  Notifications (" + notifCount + ")  ");
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                        this,
                        "Flight updates while you were away:\n\n" + summary,
                        "Flight Notifications (" + notifCount + ")",
                        JOptionPane.WARNING_MESSAGE));
            }
        }

        // Top Navigation Bar
        JPanel top = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, UiUtil.NAVY_DARK, getWidth(), 0, UiUtil.NAVY_MID));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        top.setBorder(new EmptyBorder(12, 20, 12, 20));

        JPanel brandLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandLeft.setOpaque(false);
        brandLeft.add(new UiUtil.PlaneIcon(24, new Color(125, 185, 255)));
        JLabel appTitle = new JLabel("Airport Flight Portal");
        appTitle.setFont(new Font(UiUtil.FONT_FAMILY, Font.BOLD, 17));
        appTitle.setForeground(Color.WHITE);
        brandLeft.add(appTitle);
        brandLeft.add(Box.createHorizontalStrut(4));
        brandLeft.add(UiUtil.pillBadge(role,
                admin ? new Color(254, 243, 199) : new Color(219, 234, 254),
                admin ? new Color(146, 64, 14) : new Color(30, 64, 175)));

        JPanel userRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        userRight.setOpaque(false);
        JLabel userLabel = new JLabel("Signed in as " + name);
        userLabel.setFont(UiUtil.FONT_BODY);
        userLabel.setForeground(new Color(215, 228, 245));

        JButton logout = UiUtil.secondaryButton("Logout");
        logout.addActionListener(e -> {
            try { client.request(new Message(Protocol.LOGOUT)); } catch (IOException ignored) { }
            client.setNotificationListener(null);
            new LoginFrame(client).setVisible(true);
            dispose();
        });
        userRight.add(userLabel);
        userRight.add(logout);

        top.add(brandLeft, BorderLayout.WEST);
        top.add(userRight, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        setSize(980, 620);
        setMinimumSize(new Dimension(820, 520));
        setLocationRelativeTo(null);
    }
}
