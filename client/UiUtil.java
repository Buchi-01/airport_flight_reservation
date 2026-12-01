package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.io.IOException;

final class UiUtil {
    // Aviation color palette
    static final Color BG_CANVAS = new Color(244, 247, 251);
    static final Color BG_CARD = Color.WHITE;
    static final Color BG_SUBTLE = new Color(248, 250, 252);
    static final Color BORDER_LIGHT = new Color(218, 226, 238);
    static final Color BORDER_FOCUS = new Color(37, 99, 235);

    static final Color NAVY_DARK = new Color(15, 41, 74);
    static final Color NAVY_MID = new Color(26, 67, 118);
    static final Color PRIMARY = new Color(29, 111, 232);
    static final Color PRIMARY_HOVER = new Color(21, 91, 196);
    static final Color SECONDARY_BG = new Color(238, 242, 247);
    static final Color SECONDARY_HOVER = new Color(224, 231, 240);
    static final Color DANGER = new Color(220, 38, 38);
    static final Color DANGER_HOVER = new Color(185, 28, 28);
    static final Color SUCCESS = new Color(22, 163, 74);
    static final Color SUCCESS_HOVER = new Color(21, 128, 61);

    static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    static final Color TEXT_MUTED = new Color(100, 116, 139);
    static final Color ROW_ALT = new Color(248, 250, 253);
    static final Color ROW_SELECT = new Color(224, 236, 255);

    // Typography
    static final String FONT_FAMILY = chooseFontFamily();
    static final Font FONT_TITLE = new Font(FONT_FAMILY, Font.BOLD, 19);
    static final Font FONT_SUBTITLE = new Font(FONT_FAMILY, Font.PLAIN, 13);
    static final Font FONT_SECTION = new Font(FONT_FAMILY, Font.BOLD, 14);
    static final Font FONT_BODY = new Font(FONT_FAMILY, Font.PLAIN, 13);
    static final Font FONT_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    static final Font FONT_SMALL = new Font(FONT_FAMILY, Font.PLAIN, 12);
    static final Font FONT_SMALL_BOLD = new Font(FONT_FAMILY, Font.BOLD, 12);

    private UiUtil() {}

    private static String chooseFontFamily() {
        String[] preferred = {"Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "SansSerif"};
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String p : preferred) {
            for (String a : available) {
                if (a.equalsIgnoreCase(p)) return a;
            }
        }
        return Font.SANS_SERIF;
    }

    static void initLookAndFeel() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }

        UIManager.put("Panel.background", BG_CANVAS);
        UIManager.put("OptionPane.background", BG_CARD);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BOLD);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Label.foreground", TEXT_PRIMARY);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("TextArea.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("TabbedPane.font", FONT_BOLD);
        UIManager.put("TabbedPane.contentOpaque", Boolean.FALSE);
        UIManager.put("SplitPane.background", BG_CANVAS);
    }

    static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    /** Each argument of the response is one table row; columns are separated by a tab. */
    static void fill(DefaultTableModel m, Message resp) {
        m.setRowCount(0);
        for (String row : resp.getArgs()) m.addRow(row.split(Protocol.FIELD_SEP, -1));
    }

    /** Sends a request; shows an error dialog when it fails. Returns null on network failure. */
    static Message call(Component parent, Client client, Message req) {
        try {
            Message r = client.request(req);
            if (!r.isOk())
                JOptionPane.showMessageDialog(parent, r.arg(0), "Error", JOptionPane.ERROR_MESSAGE);
            return r;
        } catch (IOException e) {
            JOptionPane.showMessageDialog(parent, "Connection problem: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    static void info(Component parent, String text) {
        JOptionPane.showMessageDialog(parent, text, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    static JButton primaryButton(String text) {
        return new StyledButton(text, PRIMARY, PRIMARY_HOVER, Color.WHITE, null);
    }

    static JButton secondaryButton(String text) {
        return new StyledButton(text, SECONDARY_BG, SECONDARY_HOVER, TEXT_PRIMARY, BORDER_LIGHT);
    }

    static JButton dangerButton(String text) {
        return new StyledButton(text, DANGER, DANGER_HOVER, Color.WHITE, null);
    }

    static JButton successButton(String text) {
        return new StyledButton(text, SUCCESS, SUCCESS_HOVER, Color.WHITE, null);
    }

    static void styleField(JTextComponent field) {
        field.setFont(FONT_BODY);
        field.setForeground(TEXT_PRIMARY);
        field.setBackground(Color.WHITE);
        field.setCaretColor(PRIMARY);
        Border normal = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(6, 10, 6, 10));
        Border focused = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_FOCUS, 1, true),
                new EmptyBorder(6, 10, 6, 10));
        field.setBorder(normal);
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { field.setBorder(focused); }
            @Override public void focusLost(FocusEvent e) { field.setBorder(normal); }
        });
    }

    static void styleCombo(JComboBox<?> combo) {
        combo.setFont(FONT_BODY);
        combo.setBackground(Color.WHITE);
        combo.setForeground(TEXT_PRIMARY);
    }

    static JPanel cardPanel(LayoutManager layout, int padV, int padH) {
        JPanel p = new JPanel(layout);
        p.setBackground(BG_CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(padV, padH, padV, padH)));
        return p;
    }

    static JPanel labeledField(String labelText, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 5));
        p.setOpaque(false);
        JLabel l = new JLabel(labelText);
        l.setFont(FONT_SMALL_BOLD);
        l.setForeground(TEXT_MUTED);
        p.add(l, BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    static JPanel headerBanner(String titleText, String subtitleText) {
        JPanel banner = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(0, 0, NAVY_DARK, getWidth(), getHeight(), NAVY_MID);
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                // Subtle decorative arcs
                g2.setColor(new Color(255, 255, 255, 16));
                g2.fillOval(getWidth() - 140, -50, 200, 200);
                g2.fillOval(getWidth() - 60, 20, 120, 120);
                g2.dispose();
            }
        };
        banner.setBorder(new EmptyBorder(18, 22, 18, 22));

        JComponent icon = new PlaneIcon(34, new Color(125, 185, 255));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(titleText);
        title.setFont(FONT_TITLE);
        title.setForeground(Color.WHITE);

        JLabel sub = new JLabel(subtitleText);
        sub.setFont(FONT_SUBTITLE);
        sub.setForeground(new Color(199, 218, 245));

        text.add(title);
        text.add(Box.createVerticalStrut(3));
        text.add(sub);

        banner.add(icon, BorderLayout.WEST);
        banner.add(text, BorderLayout.CENTER);
        return banner;
    }

    static JScrollPane wrapTable(JTable table) {
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT, 1));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    static void styleTable(JTable table, int statusCol, int... centeredCols) {
        styleTable(table, new int[]{statusCol}, centeredCols);
    }

    static void styleTable(JTable table, int[] statusCols, int... centeredCols) {
        table.setFont(FONT_BODY);
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(235, 240, 247));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(ROW_SELECT);
        table.setSelectionForeground(NAVY_DARK);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_SMALL_BOLD);
        header.setBackground(new Color(241, 245, 251));
        header.setForeground(NAVY_DARK);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 36));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());

        java.util.Set<Integer> centered = new java.util.HashSet<>();
        for (int c : centeredCols) centered.add(c);
        java.util.Set<Integer> statusSet = new java.util.HashSet<>();
        for (int c : statusCols) statusSet.add(c);

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                super.getTableCellRendererComponent(tbl, value, isSelected, false, row, col);
                setBorder(new EmptyBorder(0, 10, 0, 10));
                setFont(col == 0 ? FONT_BOLD : FONT_BODY);
                setHorizontalAlignment(centered.contains(col) ? SwingConstants.CENTER : SwingConstants.LEFT);
                if (isSelected) {
                    setBackground(ROW_SELECT);
                    setForeground(NAVY_DARK);
                } else {
                    setBackground(row % 2 == 0 ? Color.WHITE : ROW_ALT);
                    setForeground(TEXT_PRIMARY);
                }
                return this;
            }
        };

        for (int i = 0; i < table.getColumnCount(); i++) {
            if (statusSet.contains(i)) {
                table.getColumnModel().getColumn(i).setCellRenderer(new StatusBadgeRenderer());
            } else {
                table.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
            }
        }
    }

    static JLabel pillBadge(String text, Color bg, Color fg) {
        JLabel badge = new JLabel(text, SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setOpaque(false);
        badge.setBackground(bg);
        badge.setForeground(fg);
        badge.setFont(FONT_SMALL_BOLD);
        badge.setBorder(new EmptyBorder(3, 10, 3, 10));
        return badge;
    }

    /** Clean stylized airplane vector icon drawn with Java2D. */
    static final class PlaneIcon extends JComponent {
        private final int size;
        private final Color color;

        PlaneIcon(int size, Color color) {
            this.size = size;
            this.color = color;
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double s = size / 24.0;
            g2.scale(s, s);
            g2.setColor(color);
            Path2D plane = new Path2D.Double();
            plane.moveTo(21, 16);
            plane.lineTo(21, 14);
            plane.lineTo(13, 9);
            plane.lineTo(13, 3.5);
            plane.curveTo(13, 2.67, 12.33, 2, 11.5, 2);
            plane.curveTo(10.67, 2, 10, 2.67, 10, 3.5);
            plane.lineTo(10, 9);
            plane.lineTo(2, 14);
            plane.lineTo(2, 16);
            plane.lineTo(10, 13.5);
            plane.lineTo(10, 19);
            plane.lineTo(8, 20.5);
            plane.lineTo(8, 22);
            plane.lineTo(11.5, 21);
            plane.lineTo(15, 22);
            plane.lineTo(15, 20.5);
            plane.lineTo(13, 19);
            plane.lineTo(13, 13.5);
            plane.closePath();
            g2.fill(plane);
            g2.dispose();
        }
    }

    private static final class StyledButton extends JButton {
        private final Color normalBg;
        private final Color hoverBg;
        private final Color borderColor;
        private boolean hovered = false;

        StyledButton(String text, Color bg, Color hover, Color fg, Color borderColor) {
            super(text);
            this.normalBg = bg;
            this.hoverBg = hover;
            this.borderColor = borderColor;
            setFont(FONT_BOLD);
            setForeground(fg);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 16, 8, 16));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = !isEnabled() ? new Color(203, 213, 225)
                    : (getModel().isPressed() ? hoverBg.darker() : (hovered ? hoverBg : normalBg));
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setFont(FONT_SMALL_BOLD);
            setBackground(new Color(241, 245, 251));
            setForeground(NAVY_DARK);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_LIGHT),
                    new EmptyBorder(0, 10, 0, 10)));
            setHorizontalAlignment(SwingConstants.LEFT);
            return this;
        }
    }

    private static final class StatusBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            String status = value == null ? "" : value.toString().trim();
            JPanel cell = new JPanel(new GridBagLayout());
            cell.setBackground(isSelected ? ROW_SELECT : (row % 2 == 0 ? Color.WHITE : ROW_ALT));
            if (status.isEmpty()) return cell;

            Color bg, fg;
            String upper = status.toUpperCase();
            if (upper.equals("ON TIME") || upper.equals("CONFIRMED") || upper.equals("BOARDING")) {
                bg = new Color(220, 252, 231);
                fg = new Color(22, 101, 52);
            } else if (upper.startsWith("DELAYED")) {
                bg = new Color(254, 243, 199);
                fg = new Color(146, 64, 14);
            } else if (upper.equals("CANCELLED")) {
                bg = new Color(254, 226, 226);
                fg = new Color(185, 28, 28);
            } else {
                bg = new Color(226, 232, 240);
                fg = new Color(51, 65, 85);
            }
            JLabel badge = pillBadge(status, bg, fg);
            cell.add(badge);
            return cell;
        }
    }
}
