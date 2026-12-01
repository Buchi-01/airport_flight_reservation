package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Network layer of the client + program entry point. */
public class Client {
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private final String endpoint;
    private final Socket socket;
    private final PrintWriter out;
    private final BlockingQueue<Message> replies = new LinkedBlockingQueue<>();
    private volatile Consumer<String> notificationListener;

    public Client(String host, int port) throws IOException {
        this.endpoint = host + ":" + port;
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        // Reader thread: server pushes (NOTIFY) go to the listener, normal replies go to the queue
        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    Message m = Message.decode(line);
                    if (Protocol.NOTIFY.equals(m.getType())) {
                        Consumer<String> l = notificationListener;
                        if (l != null) l.accept(m.arg(0));
                    } else {
                        replies.put(m);
                    }
                }
            } catch (Exception ignored) { }
            replies.offer(new Message(Protocol.ERR, "Connection to server lost"));
        });
        reader.setDaemon(true);
        reader.start();
    }

    public String getEndpoint() { return endpoint; }

    public void setNotificationListener(Consumer<String> l) { this.notificationListener = l; }

    public synchronized Message request(Message m) throws IOException {
        replies.clear();
        out.println(m.encode());
        if (out.checkError()) throw new IOException("Cannot send to server");
        try {
            Message r = replies.poll(15, TimeUnit.SECONDS);
            if (r == null) throw new IOException("Server timed out");
            return r;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted");
        }
    }

    private static final class Endpoint {
        final String host;
        final int port;
        Endpoint(String host, int port) { this.host = host; this.port = port; }
    }

    private static Endpoint parseEndpoint(String rawHost, String rawPort) {
        String h = rawHost == null ? "" : rawHost.trim();
        int port = Protocol.PORT;
        int colon = h.lastIndexOf(':');
        if (colon > 0 && colon < h.length() - 1 && !h.contains("]")) {
            String maybePort = h.substring(colon + 1).trim();
            if (maybePort.matches("\\d+")) {
                h = h.substring(0, colon).trim();
                rawPort = maybePort;
            }
        }
        if (rawPort != null && !rawPort.isBlank()) {
            port = Integer.parseInt(rawPort.trim());
        }
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Port must be between 1 and 65535");
        return new Endpoint(h, port);
    }

    private static Endpoint promptServerHost(String initialHost, int initialPort) {
        JDialog dlg = new JDialog((Frame) null, "Connect to Airport Server", true);
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dlg.getContentPane().setBackground(UiUtil.BG_CANVAS);
        dlg.setLayout(new BorderLayout());

        dlg.add(UiUtil.headerBanner("Airport Reservation Client",
                "Connect to the central flight server (default port " + Protocol.PORT + ")"), BorderLayout.NORTH);

        JTextField hostField = new JTextField(initialHost, 20);
        JTextField portField = new JTextField(String.valueOf(initialPort), 6);
        UiUtil.styleField(hostField);
        UiUtil.styleField(portField);

        JPanel fieldsRow = new JPanel(new BorderLayout(10, 0));
        fieldsRow.setOpaque(false);
        fieldsRow.add(UiUtil.labeledField("Server IP Address or Hostname", hostField), BorderLayout.CENTER);
        fieldsRow.add(UiUtil.labeledField("Port", portField), BorderLayout.EAST);

        JLabel tip = new JLabel("Same PC: localhost  |  Other PC on Wi-Fi/LAN: server IP (e.g. 192.168.1.10)");
        tip.setFont(UiUtil.FONT_SMALL);
        tip.setForeground(UiUtil.TEXT_MUTED);

        JPanel formStack = new JPanel(new BorderLayout(0, 8));
        formStack.setOpaque(false);
        formStack.add(fieldsRow, BorderLayout.CENTER);
        formStack.add(tip, BorderLayout.SOUTH);

        JPanel card = UiUtil.cardPanel(new BorderLayout(0, 14), 18, 20);
        card.add(formStack, BorderLayout.CENTER);

        JButton cancelBtn = UiUtil.secondaryButton("Cancel");
        JButton connectBtn = UiUtil.primaryButton("Connect");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(cancelBtn);
        actions.add(connectBtn);
        card.add(actions, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(UiUtil.BG_CANVAS);
        body.setBorder(new EmptyBorder(16, 18, 18, 18));
        body.add(card, BorderLayout.CENTER);

        dlg.add(body, BorderLayout.CENTER);
        dlg.getRootPane().setDefaultButton(connectBtn);

        final Endpoint[] result = {null};
        connectBtn.addActionListener(e -> {
            try {
                Endpoint ep = parseEndpoint(hostField.getText(), portField.getText());
                if (ep.host.isEmpty()) {
                    UiUtil.info(dlg, "Please enter a server IP address or hostname.");
                    return;
                }
                result[0] = ep;
                dlg.dispose();
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(dlg, "Invalid port number (use 1 - 65535).",
                        "Invalid Port", JOptionPane.WARNING_MESSAGE);
            }
        });
        cancelBtn.addActionListener(e -> dlg.dispose());

        dlg.pack();
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(null);
        dlg.setVisible(true);
        return result[0];
    }

    public static void main(String[] args) {
        UiUtil.initLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            String host = "localhost";
            int port = Protocol.PORT;
            boolean tryDirect = false;

            if (args.length >= 1 && !args[0].isBlank()) {
                try {
                    Endpoint ep = parseEndpoint(args[0], args.length >= 2 ? args[1] : null);
                    host = ep.host;
                    port = ep.port;
                    tryDirect = true;
                } catch (IllegalArgumentException ignored) { }
            }

            while (true) {
                Endpoint ep;
                if (tryDirect) {
                    ep = new Endpoint(host, port);
                    tryDirect = false;
                } else {
                    ep = promptServerHost(host, port);
                    if (ep == null) return;
                    host = ep.host;
                    port = ep.port;
                }

                try {
                    Client c = new Client(ep.host, ep.port);
                    new LoginFrame(c).setVisible(true);
                    return;
                } catch (IOException e) {
                    JOptionPane.showMessageDialog(null,
                            "Cannot connect to " + ep.host + ":" + ep.port + "\n"
                                    + "Reason: " + e.getMessage() + "\n\n"
                                    + "Check that:\n"
                                    + "1. The Airport Server is running.\n"
                                    + "2. Both PCs are on the same Wi-Fi / LAN.\n"
                                    + "3. The IP/port match and firewall allows TCP port " + ep.port + ".",
                            "Connection failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        });
    }
}
