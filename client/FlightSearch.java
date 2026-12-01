package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class FlightSearch extends JPanel {
    private final Client client;
    private final DefaultTableModel model = UiUtil.model(
            "Flight", "From", "To", "Departure", "Arrival", "Status", "Total Seats", "Available");
    private final JTable table = new JTable(model);
    private final JTextField from = new JTextField(12), to = new JTextField(12);
    private final JLabel countLabel = new JLabel("0 flights");

    public FlightSearch(Client client, Window owner, boolean passenger, Runnable onBooked) {
        this.client = client;
        setLayout(new BorderLayout(0, 12));
        setBackground(UiUtil.BG_CANVAS);
        setBorder(new EmptyBorder(12, 6, 6, 6));

        UiUtil.styleField(from);
        UiUtil.styleField(to);
        JButton searchBtn = UiUtil.primaryButton("Search Flights");
        JButton allBtn = UiUtil.secondaryButton("Show All");

        JPanel topLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        topLeft.setOpaque(false);
        JLabel fromLbl = new JLabel("From");
        fromLbl.setFont(UiUtil.FONT_SMALL_BOLD);
        fromLbl.setForeground(UiUtil.TEXT_MUTED);
        JLabel toLbl = new JLabel("To");
        toLbl.setFont(UiUtil.FONT_SMALL_BOLD);
        toLbl.setForeground(UiUtil.TEXT_MUTED);

        topLeft.add(fromLbl);
        topLeft.add(from);
        topLeft.add(toLbl);
        topLeft.add(to);
        topLeft.add(searchBtn);
        topLeft.add(allBtn);

        countLabel.setFont(UiUtil.FONT_SMALL_BOLD);
        countLabel.setForeground(UiUtil.TEXT_MUTED);

        JPanel topCard = UiUtil.cardPanel(new BorderLayout(10, 0), 10, 14);
        topCard.add(topLeft, BorderLayout.CENTER);
        topCard.add(countLabel, BorderLayout.EAST);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        UiUtil.styleTable(table, 5, 0, 6, 7);

        add(topCard, BorderLayout.NORTH);
        add(UiUtil.wrapTable(table), BorderLayout.CENTER);

        from.addActionListener(e -> refresh());
        to.addActionListener(e -> refresh());
        searchBtn.addActionListener(e -> refresh());
        allBtn.addActionListener(e -> { from.setText(""); to.setText(""); refresh(); });

        if (passenger) {
            JButton bookBtn = UiUtil.primaryButton("Book Selected Flight (Choose Seat)");
            JButton subBtn = UiUtil.secondaryButton("Notify Me About This Flight");

            Runnable openSeats = () -> {
                String id = selectedFlight();
                if (id == null) return;
                SeatSelection.open(owner, client, id, () -> {
                    refresh();
                    if (onBooked != null) onBooked.run();
                });
            };

            JPanel bottom = UiUtil.cardPanel(new BorderLayout(), 10, 14);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            actions.setOpaque(false);
            actions.add(bookBtn);
            actions.add(subBtn);
            JLabel tip = new JLabel("Tip: Double-click any flight row to open seat map");
            tip.setFont(UiUtil.FONT_SMALL);
            tip.setForeground(UiUtil.TEXT_MUTED);
            bottom.add(actions, BorderLayout.WEST);
            bottom.add(tip, BorderLayout.EAST);
            add(bottom, BorderLayout.SOUTH);

            bookBtn.addActionListener(e -> openSeats.run());
            table.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) openSeats.run();
                }
            });
            subBtn.addActionListener(e -> {
                String id = selectedFlight();
                if (id == null) return;
                Message r = UiUtil.call(this, client, new Message(Protocol.SUBSCRIBE, id));
                if (r != null && r.isOk()) UiUtil.info(this, r.arg(0));
            });
        }
        refresh();
    }

    private String selectedFlight() {
        int row = table.getSelectedRow();
        if (row < 0) { UiUtil.info(this, "Select a flight first"); return null; }
        return (String) model.getValueAt(table.convertRowIndexToModel(row), 0);
    }

    public void refresh() {
        String f = from.getText().trim(), t = to.getText().trim();
        Message r = UiUtil.call(this, client,
                new Message(Protocol.SEARCH, f.isEmpty() ? "-" : f, t.isEmpty() ? "-" : t));
        if (r != null && r.isOk()) {
            UiUtil.fill(model, r);
            int n = model.getRowCount();
            countLabel.setText(n + (n == 1 ? " flight" : " flights"));
        }
    }
}
