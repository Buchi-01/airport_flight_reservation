package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Dialog showing the seat map of one flight (rows 1..n, seats A-F, aisle between C and D). */
public class SeatSelection extends JDialog {
    private static final Color FREE_BG = new Color(220, 252, 231);
    private static final Color FREE_HOVER = new Color(187, 247, 208);
    private static final Color FREE_BORDER = new Color(74, 222, 128);
    private static final Color FREE_FG = new Color(22, 101, 52);

    private static final Color TAKEN_BG = new Color(254, 226, 226);
    private static final Color TAKEN_BORDER = new Color(252, 165, 165);
    private static final Color TAKEN_FG = new Color(185, 28, 28);

    private static final Color CHOSEN_BG = new Color(37, 99, 235);
    private static final Color CHOSEN_BORDER = new Color(29, 78, 216);

    private String selected;
    private SeatTile selectedBtn;

    /** Loads the seat map from the server, then shows the dialog. */
    public static void open(Window owner, Client client, String flightId, Runnable onBooked) {
        Message r = UiUtil.call(owner, client, new Message(Protocol.SEATS, flightId));
        if (r == null || !r.isOk()) return;
        int total = Integer.parseInt(r.arg(0));
        Set<String> booked = r.arg(1).isEmpty() ? new HashSet<>()
                : new HashSet<>(Arrays.asList(r.arg(1).split(",")));
        new SeatSelection(owner, client, flightId, total, booked, onBooked).setVisible(true);
    }

    private SeatSelection(Window owner, Client client, String flightId, int total,
                          Set<String> booked, Runnable onBooked) {
        super(owner, "Select Seat - Flight " + flightId, Dialog.ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(UiUtil.BG_CANVAS);
        setLayout(new BorderLayout());

        int available = Math.max(0, total - booked.size());
        add(UiUtil.headerBanner("Cabin Seat Map — Flight " + flightId,
                available + " of " + total + " seats available"), BorderLayout.NORTH);

        int rows = Math.max(1, total / 6);
        String letters = "ABCDEF";

        JLabel info = new JLabel("Click an available green seat to select", SwingConstants.LEFT);
        info.setFont(UiUtil.FONT_BOLD);
        info.setForeground(UiUtil.TEXT_MUTED);

        JPanel grid = new JPanel(new GridLayout(rows + 1, 7, 8, 8));
        grid.setBackground(Color.WHITE);
        grid.setBorder(new EmptyBorder(14, 18, 18, 18));

        for (int c = 0; c < 6; c++) {
            if (c == 3) {
                JLabel aisle = new JLabel("AISLE", SwingConstants.CENTER);
                aisle.setFont(new Font(UiUtil.FONT_FAMILY, Font.BOLD, 10));
                aisle.setForeground(UiUtil.TEXT_MUTED);
                grid.add(aisle);
            }
            JLabel colLbl = new JLabel(String.valueOf(letters.charAt(c)), SwingConstants.CENTER);
            colLbl.setFont(UiUtil.FONT_SMALL_BOLD);
            colLbl.setForeground(UiUtil.NAVY_DARK);
            grid.add(colLbl);
        }

        for (int row = 1; row <= rows; row++) {
            for (int c = 0; c < 6; c++) {
                if (c == 3) {
                    JLabel rowLbl = new JLabel(String.valueOf(row), SwingConstants.CENTER);
                    rowLbl.setFont(UiUtil.FONT_SMALL_BOLD);
                    rowLbl.setForeground(UiUtil.TEXT_MUTED);
                    grid.add(rowLbl);
                }
                String seat = row + "" + letters.charAt(c);
                boolean isBooked = booked.contains(seat);
                SeatTile b = new SeatTile(seat, isBooked);
                if (!isBooked) {
                    b.addActionListener(e -> {
                        if (selectedBtn != null) selectedBtn.setSelectedState(false);
                        selectedBtn = b;
                        selected = seat;
                        b.setSelectedState(true);
                        info.setText("Selected Seat: " + seat);
                        info.setForeground(UiUtil.NAVY_DARK);
                    });
                }
                grid.add(b);
            }
        }

        JPanel cabinHeader = new JPanel(new BorderLayout());
        cabinHeader.setBackground(new Color(241, 245, 251));
        cabinHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiUtil.BORDER_LIGHT),
                new EmptyBorder(8, 12, 8, 12)));
        JLabel frontLbl = new JLabel("FRONT OF CABIN", SwingConstants.CENTER);
        frontLbl.setFont(new Font(UiUtil.FONT_FAMILY, Font.BOLD, 11));
        frontLbl.setForeground(UiUtil.TEXT_MUTED);
        cabinHeader.add(frontLbl, BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(grid);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(540, Math.min(430, rows * 44 + 70)));

        JPanel cabinCard = new JPanel(new BorderLayout());
        cabinCard.setBackground(Color.WHITE);
        cabinCard.setBorder(BorderFactory.createLineBorder(UiUtil.BORDER_LIGHT, 1, true));
        cabinCard.add(cabinHeader, BorderLayout.NORTH);
        cabinCard.add(scroll, BorderLayout.CENTER);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 0));
        legend.setOpaque(false);
        legend.add(legendItem("Available", FREE_BG, FREE_BORDER));
        legend.add(legendItem("Booked", TAKEN_BG, TAKEN_BORDER));
        legend.add(legendItem("Your Choice", CHOSEN_BG, CHOSEN_BORDER));

        JPanel centerWrap = new JPanel(new BorderLayout(0, 12));
        centerWrap.setBackground(UiUtil.BG_CANVAS);
        centerWrap.setBorder(new EmptyBorder(14, 18, 10, 18));
        centerWrap.add(legend, BorderLayout.NORTH);
        centerWrap.add(cabinCard, BorderLayout.CENTER);

        JButton cancel = UiUtil.secondaryButton("Cancel");
        JButton confirm = UiUtil.primaryButton("Confirm Booking");
        cancel.addActionListener(e -> dispose());
        confirm.addActionListener(e -> {
            if (selected == null) { UiUtil.info(this, "Please choose a seat"); return; }
            Message r = UiUtil.call(this, client, new Message(Protocol.BOOK, flightId, selected));
            if (r != null && r.isOk()) {
                UiUtil.info(this, "Booking confirmed!\n\nBooking ID: " + r.arg(0)
                        + "\nFlight: " + flightId + "\nSeat: " + selected);
            }
            dispose();
            if (onBooked != null) onBooked.run();
        });

        JPanel bottomCard = UiUtil.cardPanel(new BorderLayout(12, 0), 12, 16);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(cancel);
        btns.add(confirm);
        bottomCard.add(info, BorderLayout.CENTER);
        bottomCard.add(btns, BorderLayout.EAST);

        JPanel bottomWrap = new JPanel(new BorderLayout());
        bottomWrap.setBackground(UiUtil.BG_CANVAS);
        bottomWrap.setBorder(new EmptyBorder(0, 18, 16, 18));
        bottomWrap.add(bottomCard, BorderLayout.CENTER);

        add(centerWrap, BorderLayout.CENTER);
        add(bottomWrap, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }

    private static JPanel legendItem(String label, Color fill, Color border) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        JComponent swatch = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 5, 5);
                g2.setColor(border);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 5, 5);
                g2.dispose();
            }
        };
        swatch.setPreferredSize(new Dimension(16, 16));
        JLabel text = new JLabel(label);
        text.setFont(UiUtil.FONT_SMALL_BOLD);
        text.setForeground(UiUtil.TEXT_MUTED);
        p.add(swatch);
        p.add(text);
        return p;
    }

    private static final class SeatTile extends JButton {
        private final boolean booked;
        private boolean chosen = false;
        private boolean hovered = false;

        SeatTile(String text, boolean booked) {
            super(text);
            this.booked = booked;
            setFont(UiUtil.FONT_SMALL_BOLD);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setPreferredSize(new Dimension(56, 36));
            setMargin(new Insets(2, 4, 2, 4));
            if (booked) {
                setEnabled(false);
                setForeground(TAKEN_FG);
            } else {
                setForeground(FREE_FG);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
                });
            }
        }

        void setSelectedState(boolean chosen) {
            this.chosen = chosen;
            setForeground(chosen ? Color.WHITE : FREE_FG);
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = booked ? TAKEN_BG : (chosen ? CHOSEN_BG : (hovered ? FREE_HOVER : FREE_BG));
            Color border = booked ? TAKEN_BORDER : (chosen ? CHOSEN_BORDER : FREE_BORDER);
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            g2.setColor(border);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            // Subtle top seat-headrest bar
            g2.setColor(chosen ? new Color(255, 255, 255, 75) : border);
            g2.fillRoundRect(10, 3, getWidth() - 20, 3, 3, 3);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
