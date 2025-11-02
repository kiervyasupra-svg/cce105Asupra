package finallll;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.List;
import java.util.ArrayList;

/**
 * Single-file Airline Reservation System
 * - Seat selection A1..A10 (manual)
 * - PriorityQueue waitlist (earlier join time = higher priority)
 * - Waitlist table (right) shows Position, Name, Flight, Date Added
 * - Auto-save reservations (reservations.txt) and waitlist (waitlist.txt)
 * - Cancel -> next matching waitlist passenger gets offered seat selection
 *
 * Class name: main
 */
public class main extends JFrame implements ActionListener {
    // GUI components
    private JTextField nameField;
    private JSpinner dateSpinner;
    private JTable flightTable;
    private DefaultTableModel flightModel;
    private JTable waitlistTable;
    private DefaultTableModel waitlistModel;
    private JButton reserveButton, viewButton, cancelButton;

    // Files
    private final File reservationFile = new File("reservations.txt");
    private final File waitlistFile = new File("waitlist.txt");

    // ADT: reserved seats map (flightNo -> set of seat strings)
    private final Map<String, Set<String>> reservedSeatsMap = new HashMap<>();

    // ADT: PriorityQueue waitlist (earlier timestamp = higher priority)
    private final PriorityQueue<WaitlistCustomer> waitlist =
            new PriorityQueue<>(Comparator.comparingLong(WaitlistCustomer::getTimestamp));

    // date formatter for waitlist display
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    // Flights initial data (flightNo, origin, destination, flightDate, availableSeats)
    private final Object[][] initialFlights = {
            {"F001", "CALINAN", "ROXAS", "2025-10-05", 10},
            {"F002", "CALINAN", "BANGKEROHAN", "2025-10-06", 10},
            {"F003", "TORIL", "ROXAS", "2025-10-07", 10},
            {"F004", "MINTAL", "ROXAS", "2025-10-08", 10},
            {"F005", "SM ECOLAND", "BANGKEROHAN", "2025-10-09", 10}
    };

    public main() {
        super("Airline Reservation System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1200, 600);
        setLayout(new BorderLayout(8, 8));

        // Top panel (name + date)
        JPanel top = new JPanel();
        top.add(new JLabel("Passenger Name:"));
        nameField = new JTextField(14);
        top.add(nameField);

        top.add(new JLabel("Reservation Date:"));
        SpinnerDateModel sm = new SpinnerDateModel(new Date(), null, null, Calendar.DAY_OF_MONTH);
        dateSpinner = new JSpinner(sm);
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
        top.add(dateSpinner);

        add(top, BorderLayout.NORTH);

        // Center: flights table
        String[] flightCols = {"Flight No", "Origin", "Destination", "Flight Date", "Available Seats"};
        flightModel = new DefaultTableModel(initialFlights, flightCols) {
            // Make cells not editable
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        flightTable = new JTable(flightModel);
        add(new JScrollPane(flightTable), BorderLayout.CENTER);

        // Right: waitlist table with Position, Name, Flight, Date Added
        String[] waitCols = {"Position", "Passenger", "Flight", "Date Added"};
        waitlistModel = new DefaultTableModel(waitCols, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        waitlistTable = new JTable(waitlistModel);
        JScrollPane waitScroll = new JScrollPane(waitlistTable);
        waitScroll.setPreferredSize(new Dimension(360, 0));
        add(waitScroll, BorderLayout.EAST);

        // Bottom: buttons
        JPanel bottom = new JPanel();
        reserveButton = new JButton("Reserve (choose seat)");
        viewButton = new JButton("View Reservations");
        cancelButton = new JButton("Cancel Reservation");
        reserveButton.addActionListener(this);
        viewButton.addActionListener(this);
        cancelButton.addActionListener(this);
        bottom.add(reserveButton);
        bottom.add(viewButton);
        bottom.add(cancelButton);
        add(bottom, BorderLayout.SOUTH);

        // Load files to memory (reservations and waitlist)
        loadReservationsIntoMemory();
        loadWaitlistFromFile();
        refreshWaitlistTable();

        setLocationRelativeTo(null);
        setVisible(true);
    }

    // --- Action handler ---
    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == reserveButton) onReserve();
        else if (e.getSource() == viewButton) onViewReservations();
        else if (e.getSource() == cancelButton) onCancel();
    }

    // Reserve: if seats>0 show seat dialog, else add to waitlist
    private void onReserve() {
        int row = flightTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Please select a flight first!");
            return;
        }

        String passenger = nameField.getText().trim();
        if (passenger.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter passenger name!");
            return;
        }

        String flightNo = flightModel.getValueAt(row, 0).toString();
        String flightDateStr = flightModel.getValueAt(row, 3).toString();

        // validate date vs flight date
        Date selDate = (Date) dateSpinner.getValue();
        LocalDate reservationDate = selDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate flightDate = LocalDate.parse(flightDateStr);
        if (reservationDate.isAfter(flightDate)) {
            JOptionPane.showMessageDialog(this,
                    "Invalid reservation date! Must be on or before flight date: " + flightDate,
                    "Date Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int available = (int) flightModel.getValueAt(row, 4);
        Set<String> reserved = reservedSeatsMap.computeIfAbsent(flightNo, k -> new HashSet<>());

        if (available <= 0) {
            // flight full -> add to waitlist
            WaitlistCustomer w = new WaitlistCustomer(passenger, flightNo);
            waitlist.add(w);
            saveWaitlistToFile();
            refreshWaitlistTable();
            JOptionPane.showMessageDialog(this, "Flight is full. " + passenger + " added to waitlist.");
            nameField.setText("");
            return;
        }

        // open seat dialog showing seats A1..A10
        openSeatDialogForReservation(passenger, flightNo, row, reserved);
    }

    // Show seat selection dialog for normal reservation (A1..A10)
    private void openSeatDialogForReservation(String passenger, String flightNo, int flightRow, Set<String> reservedSeats) {
        JDialog seatDialog = new JDialog(this, "Select Seat - " + flightNo, true);
        seatDialog.setSize(420, 300);
        seatDialog.setLayout(new BorderLayout());

        // seats A1..A10 laid as single row or two rows; we'll show two rows of 5 each
        JPanel seatsPanel = new JPanel(new GridLayout(2, 5, 8, 8));
        Map<String, JButton> btnMap = new HashMap<>();
        final String[] selected = {null};

        for (int i = 1; i <= 10; i++) {
            String seat = "A" + i;
            JButton b = new JButton(seat);
            b.setOpaque(true);
            if (reservedSeats.contains(seat)) {
                b.setBackground(Color.RED);
                b.setEnabled(true); // user can click occupied seat to join waitlist
                b.addActionListener(ae -> {
                    int choice = JOptionPane.showConfirmDialog(seatDialog,
                            "Seat " + seat + " is already occupied.\nAdd " + passenger + " to waitlist for " + flightNo + "?",
                            "Seat occupied", JOptionPane.YES_NO_OPTION);
                    if (choice == JOptionPane.YES_OPTION) {
                        WaitlistCustomer w = new WaitlistCustomer(passenger, flightNo);
                        waitlist.add(w);
                        saveWaitlistToFile();
                        refreshWaitlistTable();
                        JOptionPane.showMessageDialog(seatDialog, passenger + " added to waitlist.");
                        seatDialog.dispose();
                        nameField.setText("");
                    }
                });
            } else {
                b.setBackground(Color.GREEN);
                b.addActionListener(ae -> {
                    // reset other free buttons
                    btnMap.forEach((s, btn) -> {
                        if (!reservedSeats.contains(s)) btn.setBackground(Color.GREEN);
                    });
                    b.setBackground(Color.YELLOW);
                    selected[0] = seat;
                });
            }
            btnMap.put(seat, b);
            seatsPanel.add(b);
        }

        JButton confirm = new JButton("Confirm Seat");
        confirm.addActionListener(ae -> {
            if (selected[0] == null) {
                JOptionPane.showMessageDialog(seatDialog, "Select a free seat or click an occupied seat to join waitlist.");
                return;
            }
            // confirm reservation
            reservedSeats.add(selected[0]);
            // update available seats
            int row = findFlightRow(flightNo);
            if (row != -1) {
                int curr = (int) flightModel.getValueAt(row, 4);
                if (curr > 0) flightModel.setValueAt(curr - 1, row, 4);
            }
            // save reservation
            Reservation r = new Reservation(nameField.getText().trim(), flightNo, selected[0]);
            saveReservationToFile(r);
            JOptionPane.showMessageDialog(seatDialog, "Reservation confirmed!\nName: " + r.name + "\nFlight: " + r.flightNo + "\nSeat: " + r.seat);
            seatDialog.dispose();
            nameField.setText("");
        });

        seatDialog.add(seatsPanel, BorderLayout.CENTER);
        seatDialog.add(confirm, BorderLayout.SOUTH);
        seatDialog.setLocationRelativeTo(this);
        seatDialog.setVisible(true);
    }

    // Find row index for a flight number in the flight table
    private int findFlightRow(String flightNo) {
        for (int i = 0; i < flightModel.getRowCount(); i++) {
            if (flightModel.getValueAt(i, 0).equals(flightNo)) return i;
        }
        return -1;
    }

    // View reservations (reads file)
    private void onViewReservations() {
        if (!reservationFile.exists() || reservationFile.length() == 0) {
            JOptionPane.showMessageDialog(this, "No reservations found!");
            return;
        }
        StringBuilder sb = new StringBuilder("Confirmed Reservations:\n\n");
        try (BufferedReader br = new BufferedReader(new FileReader(reservationFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split(",");
                if (p.length < 3) continue;
                sb.append("Name: ").append(p[0].trim())
                        .append(" | Flight: ").append(p[1].trim())
                        .append(" | Seat: ").append(p[2].trim()).append("\n");
            }
        } catch (IOException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error reading reservations file!");
        }
        JOptionPane.showMessageDialog(this, sb.toString());
    }

    // Cancel reservation (by name) -> rewrite reservations file -> free seat -> offer next waitlist passenger for that flight
    private void onCancel() {
        String nameToCancel = JOptionPane.showInputDialog(this, "Enter passenger name to cancel:");
        if (nameToCancel == null || nameToCancel.trim().isEmpty()) return;

        if (!reservationFile.exists()) {
            JOptionPane.showMessageDialog(this, "No reservations found!");
            return;
        }

        List<String> remaining = new ArrayList<>();
        boolean found = false;
        // use arrays to allow lambda / inner usage if needed (though here used locally)
        final String[] canceledFlight = {""};
        final String[] canceledSeat = {""};

        try (BufferedReader br = new BufferedReader(new FileReader(reservationFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",");
                if (parts.length < 3) continue;
                String nm = parts[0].trim();
                String fno = parts[1].trim();
                String seat = parts[2].trim();
                if (nm.equalsIgnoreCase(nameToCancel.trim())) {
                    found = true;
                    canceledFlight[0] = fno;
                    canceledSeat[0] = seat;
                    // free seat in memory
                    Set<String> reserved = reservedSeatsMap.computeIfAbsent(fno, k -> new HashSet<>());
                    reserved.remove(seat);
                } else {
                    remaining.add(line);
                }
            }
        } catch (IOException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error reading reservations file!");
            return;
        }

        if (!found) {
            JOptionPane.showMessageDialog(this, "No reservation found for " + nameToCancel);
            return;
        }

        // rewrite file without canceled reservation
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(reservationFile))) {
            for (String r : remaining) bw.write(r + "\n");
        } catch (IOException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error updating reservations file!");
        }

        // update available seats column
        for (int i = 0; i < flightModel.getRowCount(); i++) {
            if (flightModel.getValueAt(i, 0).equals(canceledFlight[0])) {
                int curr = (int) flightModel.getValueAt(i, 4);
                flightModel.setValueAt(curr + 1, i, 4);
                break;
            }
        }

        // find next waitlist passenger for this flight (earliest by timestamp)
        WaitlistCustomer chosen = null;
        for (WaitlistCustomer w : waitlist) {
            if (w.getFlightNo().equals(canceledFlight[0])) {
                // pick earliest among these (PQ already ordered by timestamp, but iteration order is not guaranteed)
                // so build a list and sort
                List<WaitlistCustomer> temp = new ArrayList<>();
                for (WaitlistCustomer x : waitlist) if (x.getFlightNo().equals(canceledFlight[0])) temp.add(x);
                temp.sort(Comparator.comparingLong(WaitlistCustomer::getTimestamp));
                if (!temp.isEmpty()) chosen = temp.get(0);
                break;
            }
        }

        if (chosen != null) {
            // remove chosen from PQ
            waitlist.remove(chosen);
            saveWaitlistToFile();
            refreshWaitlistTable();

            // Offer seat selection to chosen (on EDT)
            final WaitlistCustomer toOffer = chosen;
            SwingUtilities.invokeLater(() -> openSeatDialogForWaitlistOffer(toOffer, canceledFlight[0]));
        }

        JOptionPane.showMessageDialog(this, "Reservation cancelled successfully!");
    }

    // Show seat selection for the waitlisted passenger being offered a seat (only free seats)
    private void openSeatDialogForWaitlistOffer(WaitlistCustomer w, String flightNo) {
        Set<String> reserved = reservedSeatsMap.computeIfAbsent(flightNo, k -> new HashSet<>());
        List<String> available = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            String s = "A" + i;
            if (!reserved.contains(s)) available.add(s);
        }

        if (available.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No seats available to offer to " + w.getName());
            return;
        }

        JDialog dlg = new JDialog(this, "Offer seat to " + w.getName(), true);
        dlg.setSize(420, 300);
        dlg.setLayout(new BorderLayout());

        JPanel p = new JPanel(new GridLayout(0, 5, 8, 8));
        Map<String, JButton> btns = new HashMap<>();
        final String[] chosen = {null};
        for (String s : available) {
            JButton b = new JButton(s);
            b.setBackground(Color.GREEN);
            b.addActionListener(ae -> {
                chosen[0] = s;
                btns.values().forEach(bb -> bb.setBackground(Color.GREEN));
                b.setBackground(Color.YELLOW);
            });
            btns.put(s, b);
            p.add(b);
        }

        JButton confirm = new JButton("Assign Seat to " + w.getName());
        confirm.addActionListener(ae -> {
            if (chosen[0] == null) {
                JOptionPane.showMessageDialog(dlg, "Please choose a seat to assign.");
                return;
            }
            // assign seat
            reserved.add(chosen[0]);

            // update flight table seats
            int row = findFlightRow(flightNo);
            if (row != -1) {
                int curr = (int) flightModel.getValueAt(row, 4);
                if (curr > 0) flightModel.setValueAt(curr - 1, row, 4);
            }

            // save reservation & persist waitlist update
            saveReservationToFile(new Reservation(w.getName(), flightNo, chosen[0]));
            saveWaitlistToFile();
            refreshWaitlistTable();

            JOptionPane.showMessageDialog(dlg, w.getName() + " assigned seat " + chosen[0] + " on " + flightNo);
            dlg.dispose();
        });

        dlg.add(new JScrollPane(p), BorderLayout.CENTER);
        dlg.add(confirm, BorderLayout.SOUTH);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    // --- File operations ---

    // Save a single reservation (append)
    private void saveReservationToFile(Reservation r) {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(reservationFile, true))) {
            bw.write(r.toString());
            bw.newLine();
        } catch (IOException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error saving reservation to file!");
        }
    }

    // Load reservations into reservedSeatsMap and update available seats
    private void loadReservationsIntoMemory() {
        if (!reservationFile.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(reservationFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split(",");
                if (p.length < 3) continue;
                String flightNo = p[1].trim();
                String seat = p[2].trim();
                Set<String> set = reservedSeatsMap.computeIfAbsent(flightNo, k -> new HashSet<>());
                set.add(seat);
            }
            // adjust available seats in table
            for (int i = 0; i < flightModel.getRowCount(); i++) {
                String fno = flightModel.getValueAt(i, 0).toString();
                int reservedCount = reservedSeatsMap.getOrDefault(fno, Collections.emptySet()).size();
                flightModel.setValueAt(10 - reservedCount, i, 4);
            }
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    // Save entire waitlist (rewrite file)
    private void saveWaitlistToFile() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(waitlistFile))) {
            // write each entry: name,flight,timestamp
            // We'll get ordered list by timestamp
            List<WaitlistCustomer> list = new ArrayList<>(waitlist);
            list.sort(Comparator.comparingLong(WaitlistCustomer::getTimestamp));
            for (WaitlistCustomer w : list) {
                bw.write(w.getName() + "," + w.getFlightNo() + "," + w.getTimestamp());
                bw.newLine();
            }
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    // Load waitlist from file (rebuild PQ)
    private void loadWaitlistFromFile() {
        if (!waitlistFile.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(waitlistFile))) {
            String line;
            waitlist.clear();
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split(",");
                if (p.length < 3) continue;
                String name = p[0].trim();
                String flight = p[1].trim();
                long ts;
                try { ts = Long.parseLong(p[2].trim()); }
                catch (NumberFormatException ex) { ts = System.currentTimeMillis(); }
                WaitlistCustomer w = new WaitlistCustomer(name, flight, ts);
                waitlist.add(w);
            }
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    // Rewrite waitlist file after changes or when adding
    private void saveWaitlistToFileAndRefresh() {
        saveWaitlistToFile();
        refreshWaitlistTable();
    }

    // public wrapper used in other methods to persist waitlist immediately
    private void saveWaitlistToFileAndUI() {
        saveWaitlistToFile();
        refreshWaitlistTable();
    }

    // Save waitlist (alias)
    private void saveWaitlistToFileAlias() { saveWaitlistToFile(); }

    // Refresh waitlist table UI (positions recalculated)
    private void refreshWaitlistTable() {
        // build ordered list by timestamp
        List<WaitlistCustomer> list = new ArrayList<>(waitlist);
        list.sort(Comparator.comparingLong(WaitlistCustomer::getTimestamp));
        // clear model
        waitlistModel.setRowCount(0);
        int pos = 1;
        for (WaitlistCustomer w : list) {
            waitlistModel.addRow(new Object[]{pos, w.getName(), w.getFlightNo(), dateFmt.format(new Date(w.getTimestamp()))});
            pos++;
        }
    }

    // --- Helper data classes ---
    private static class WaitlistCustomer {
        private final String name;
        private final String flightNo;
        private final long timestamp;

        // used when adding new
        public WaitlistCustomer(String name, String flightNo) {
            this.name = name;
            this.flightNo = flightNo;
            this.timestamp = System.currentTimeMillis();
        }

        // used when loading from file with saved timestamp
        public WaitlistCustomer(String name, String flightNo, long timestamp) {
            this.name = name;
            this.flightNo = flightNo;
            this.timestamp = timestamp;
        }

        public String getName() { return name; }
        public String getFlightNo() { return flightNo; }
        public long getTimestamp() { return timestamp; }

        @Override
        public String toString() { return name + "," + flightNo + "," + timestamp; }
    }

    private static class Reservation {
        private final String name;
        private final String flightNo;
        private final String seat;

        public Reservation(String name, String flightNo, String seat) {
            this.name = name;
            this.flightNo = flightNo;
            this.seat = seat;
        }

        @Override
        public String toString() { // used for saving to file
            return name + "," + flightNo + "," + seat;
        }
    }

    // Main
    public static void main(String[] args) {
        // ensure GUI on EDT
        SwingUtilities.invokeLater(() -> new main());
    }
}
