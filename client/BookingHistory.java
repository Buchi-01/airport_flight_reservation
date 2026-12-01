package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class BookingHistory extends JPanel {
    private final Client client;
    private final DefaultTableModel model = UiUtil.model(
            "Booking ID", "Flight", "From", "To", "Departure", "Flight Status", "Seat", "Booking Status");
    private final JTable table = new JTable(model);
    private final JLabel countLabel = new JLabel("0 bookings");

    public BookingHistory(Client client) {
        this.client = client;
        setLayout(new BorderLayout(0, 12));
        setBackground(UiUtil.BG_CANVAS);
        setBorder(new EmptyBorder(12, 6, 6, 6));

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        UiUtil.styleTable(table, new int[]{5, 7}, 0, 1, 6);

        JButton refreshBtn = UiUtil.secondaryButton("Refresh");
        JButton cancelBtn = UiUtil.dangerButton("Cancel Selected Booking");

        JPanel topCard = UiUtil.cardPanel(new BorderLayout(), 10, 14);
        JPanel topLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        topLeft.setOpaque(false);
        JLabel title = new JLabel("Your Reservations");
        title.setFont(UiUtil.FONT_SECTION);
        countLabel.setFont(UiUtil.FONT_SMALL_BOLD);
        countLabel.setForeground(UiUtil.TEXT_MUTED);
        topLeft.add(title);
        topLeft.add(countLabel);
        topCard.add(topLeft, BorderLayout.WEST);
        topCard.add(refreshBtn, BorderLayout.EAST);

        JPanel bottomCard = UiUtil.cardPanel(new BorderLayout(), 10, 14);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        actions.add(cancelBtn);
        bottomCard.add(actions, BorderLayout.WEST);

        add(topCard, BorderLayout.NORTH);
        add(UiUtil.wrapTable(table), BorderLayout.CENTER);
        add(bottomCard, BorderLayout.SOUTH);

        refreshBtn.addActionListener(e -> refresh());
        cancelBtn.addActionListener(e -> {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) { UiUtil.info(this, "Select a booking first"); return; }
            int row = table.convertRowIndexToModel(viewRow);
            String id = (String) model.getValueAt(row, 0);
            if (!"CONFIRMED".equals(model.getValueAt(row, 7))) {
                UiUtil.info(this, "This booking is already cancelled");
                return;
            }
            int ok = JOptionPane.showConfirmDialog(this, "Cancel booking " + id + "?",
                    "Confirm cancellation", JOptionPane.YES_NO_OPTION);
            if (ok != JOptionPane.YES_OPTION) return;
            Message r = UiUtil.call(this, client, new Message(Protocol.CANCEL, id));
            if (r != null && r.isOk()) UiUtil.info(this, r.arg(0));
            refresh();
        });
        refresh();
    }

    public void refresh() {
        Message r = UiUtil.call(this, client, new Message(Protocol.MY_BOOKINGS));
        if (r != null && r.isOk()) {
            UiUtil.fill(model, r);
            int n = model.getRowCount();
            countLabel.setText("•  " + n + (n == 1 ? " booking" : " bookings"));
        }
    }
}
