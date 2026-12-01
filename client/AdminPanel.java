package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Admin: add / update / remove flights and see every reservation. */
public class AdminPanel extends JPanel {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Pattern DELAY_PATTERN = Pattern.compile("\\(\\+(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\)");

    private final Client client;
    private final DefaultTableModel flightModel = UiUtil.model(
            "Flight", "From", "To", "Departure", "Arrival", "Status", "Total Seats", "Available");
    private final DefaultTableModel resModel = UiUtil.model(
            "Booking ID", "Passenger", "Email", "Flight", "Seat", "Status");
    private final JTable flightTable = new JTable(flightModel);
    private final JTable resTable = new JTable(resModel);

    private final JTextField id = new JTextField(7), src = new JTextField(9), dst = new JTextField(9),
            dep = new JTextField(15), arr = new JTextField(15), seats = new JTextField(5),
            delayHrs = new JTextField(5);
    private final JComboBox<String> status = new JComboBox<>(
            new String[]{"ON TIME", "DELAYED", "BOARDING", "DEPARTED", "CANCELLED"});

    private String loadedFlightId = "";
    private String loadedDep = "";
    private String loadedArr = "";
    private int loadedDelayMinutes = 0;

    public AdminPanel(Client client) {
        this.client = client;
        setLayout(new BorderLayout(0, 12));
        setBackground(UiUtil.BG_CANVAS);
        setBorder(new EmptyBorder(12, 6, 6, 6));

        UiUtil.styleField(id);
        UiUtil.styleField(src);
        UiUtil.styleField(dst);
        UiUtil.styleField(dep);
        UiUtil.styleField(arr);
        UiUtil.styleField(seats);
        UiUtil.styleField(delayHrs);
        UiUtil.styleCombo(status);
        delayHrs.setToolTipText("Enter delay in hours (e.g. 2 or 1.5) when status is DELAYED");
        delayHrs.setEnabled(false);

        flightTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        flightTable.setAutoCreateRowSorter(true);
        resTable.setAutoCreateRowSorter(true);
        UiUtil.styleTable(flightTable, 5, 0, 6, 7);
        UiUtil.styleTable(resTable, 5, 0, 3, 4);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row1.setOpaque(false);
        row1.add(UiUtil.labeledField("Flight ID", id));
        row1.add(UiUtil.labeledField("From", src));
        row1.add(UiUtil.labeledField("To", dst));
        row1.add(UiUtil.labeledField("Total Seats", seats));

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row2.setOpaque(false);
        row2.add(UiUtil.labeledField("Departure (yyyy-MM-dd HH:mm)", dep));
        row2.add(UiUtil.labeledField("Arrival (yyyy-MM-dd HH:mm)", arr));
        row2.add(UiUtil.labeledField("Status", status));
        row2.add(UiUtil.labeledField("Delay (hrs)", delayHrs));

        JButton addBtn = UiUtil.primaryButton("Add Flight");
        JButton updBtn = UiUtil.successButton("Update Flight (Times / Status)");
        JButton remBtn = UiUtil.dangerButton("Remove Flight");
        JButton refBtn = UiUtil.secondaryButton("Refresh");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(addBtn);
        buttons.add(updBtn);
        buttons.add(remBtn);
        buttons.add(refBtn);

        JPanel fieldsStack = new JPanel();
        fieldsStack.setOpaque(false);
        fieldsStack.setLayout(new BoxLayout(fieldsStack, BoxLayout.Y_AXIS));
        fieldsStack.add(row1);
        fieldsStack.add(Box.createVerticalStrut(8));
        fieldsStack.add(row2);

        JPanel northCard = UiUtil.cardPanel(new BorderLayout(0, 12), 12, 14);
        northCard.add(fieldsStack, BorderLayout.CENTER);
        northCard.add(buttons, BorderLayout.SOUTH);
        add(northCard, BorderLayout.NORTH);

        JPanel topCard = titledTableCard("Flights (select a row to load into editor)", flightTable);
        JPanel bottomCard = titledTableCard("All Passenger Reservations", resTable);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topCard, bottomCard);
        split.setDividerLocation(210);
        split.setResizeWeight(0.52);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        status.addActionListener(e -> {
            boolean isDelayed = "DELAYED".equals(status.getSelectedItem());
            delayHrs.setEnabled(isDelayed);
            if (!isDelayed) delayHrs.setText("");
        });

        flightTable.getSelectionModel().addListSelectionListener(e -> {
            int r = flightTable.getSelectedRow();
            if (e.getValueIsAdjusting() || r < 0) return;
            loadedFlightId = val(r, 0);
            loadedDep = val(r, 3);
            loadedArr = val(r, 4);
            String rawStatus = val(r, 5);
            loadedDelayMinutes = parseDelayMinutes(rawStatus);
            String baseStatus = rawStatus.toUpperCase().startsWith("DELAYED") ? "DELAYED" : rawStatus;

            id.setText(loadedFlightId);
            src.setText(val(r, 1));
            dst.setText(val(r, 2));
            dep.setText(loadedDep);
            arr.setText(loadedArr);
            seats.setText(val(r, 6));
            status.setSelectedItem(baseStatus);
            delayHrs.setEnabled("DELAYED".equals(baseStatus));
            delayHrs.setText(loadedDelayMinutes > 0 ? formatHoursInput(loadedDelayMinutes) : "");
        });

        addBtn.addActionListener(e -> act(new Message(Protocol.ADD_FLIGHT, id.getText().trim(),
                src.getText().trim(), dst.getText().trim(), dep.getText().trim(), arr.getText().trim(),
                seats.getText().trim())));

        updBtn.addActionListener(e -> onUpdateFlight());

        remBtn.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "Remove flight " + id.getText() + " and its bookings?",
                    "Confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                act(new Message(Protocol.REMOVE_FLIGHT, id.getText().trim()));
        });
        refBtn.addActionListener(e -> refreshAll());
        refreshAll();
    }

    private void onUpdateFlight() {
        String fid = id.getText().trim();
        String depText = dep.getText().trim();
        String arrText = arr.getText().trim();
        String st = (String) status.getSelectedItem();
        int delayMinutes = 0;

        if ("DELAYED".equals(st)) {
            String rawHrs = delayHrs.getText().trim();
            if (!rawHrs.isEmpty()) {
                try {
                    double hrs = Double.parseDouble(rawHrs);
                    if (Double.isNaN(hrs) || Double.isInfinite(hrs) || hrs < 0) {
                        UiUtil.info(this, "Delay hours must be a positive number (e.g. 2 or 1.5).");
                        return;
                    }
                    delayMinutes = (int) Math.round(hrs * 60);
                } catch (NumberFormatException ex) {
                    UiUtil.info(this, "Enter a valid number of hours for Delay (e.g. 2 or 1.5).");
                    return;
                }
            }
            if (delayMinutes > 0 && fid.equalsIgnoreCase(loadedFlightId)
                    && depText.equals(loadedDep) && arrText.equals(loadedArr)) {
                int delta = delayMinutes - loadedDelayMinutes;
                if (delta != 0) {
                    try {
                        depText = LocalDateTime.parse(depText, FMT).plusMinutes(delta).format(FMT);
                        arrText = LocalDateTime.parse(arrText, FMT).plusMinutes(delta).format(FMT);
                        dep.setText(depText);
                        arr.setText(arrText);
                    } catch (DateTimeParseException ignored) { }
                }
            }
        }

        Message r = UiUtil.call(this, client,
                new Message(Protocol.UPDATE_FLIGHT, fid, depText, arrText, st, String.valueOf(delayMinutes)));
        if (r != null && r.isOk()) {
            loadedFlightId = fid;
            loadedDep = depText;
            loadedArr = arrText;
            loadedDelayMinutes = delayMinutes;
            UiUtil.info(this, r.arg(0));
        }
        refreshAll();
    }

    private static int parseDelayMinutes(String statusText) {
        Matcher m = DELAY_PATTERN.matcher(statusText);
        if (!m.find()) return 0;
        int h = m.group(1) != null ? Integer.parseInt(m.group(1)) : 0;
        int mins = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
        return h * 60 + mins;
    }

    private static String formatHoursInput(int minutes) {
        if (minutes % 60 == 0) return String.valueOf(minutes / 60);
        double hrs = Math.round((minutes / 60.0) * 100.0) / 100.0;
        return String.valueOf(hrs);
    }

    private static JPanel titledTableCard(String titleText, JTable table) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(UiUtil.BORDER_LIGHT, 1));

        JLabel title = new JLabel(titleText);
        title.setFont(UiUtil.FONT_SMALL_BOLD);
        title.setForeground(UiUtil.NAVY_DARK);
        title.setOpaque(true);
        title.setBackground(new Color(248, 250, 253));
        title.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiUtil.BORDER_LIGHT),
                new EmptyBorder(8, 12, 8, 12)));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);

        card.add(title, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private String val(int viewRow, int col) {
        return String.valueOf(flightModel.getValueAt(flightTable.convertRowIndexToModel(viewRow), col));
    }

    private void act(Message req) {
        Message r = UiUtil.call(this, client, req);
        if (r != null && r.isOk()) UiUtil.info(this, r.arg(0));
        refreshAll();
    }

    private void refreshAll() {
        Message f = UiUtil.call(this, client, new Message(Protocol.SEARCH, "-", "-"));
        if (f != null && f.isOk()) UiUtil.fill(flightModel, f);
        Message b = UiUtil.call(this, client, new Message(Protocol.ALL_BOOKINGS));
        if (b != null && b.isOk()) UiUtil.fill(resModel, b);
    }
}
