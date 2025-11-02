package finallll;


import java.io.*;
import java.util.*;

public class SeatManager {
    private final Map<String, List<Passenger>> reservations = new HashMap<>();
    private final PriorityQueue<WaitlistCustomer> waitlist = new PriorityQueue<>();
    private final int TOTAL_SEATS = 10;

    public SeatManager() {
        reservations.put("Flight-101", new ArrayList<>());
    }

    public void reserveSeat(Passenger passenger) {
        reservations.get(passenger.getFlightNo()).add(passenger);
        saveData();
    }

    public WaitlistCustomer addToWaitlist(String name, String flightNo) {
        WaitlistCustomer wc = new WaitlistCustomer(name, flightNo);
        waitlist.add(wc);
        saveData();
        return wc;
    }

    public Passenger cancelReservation(String passengerName) {
        for (List<Passenger> list : reservations.values()) {
            for (Passenger p : list) {
                if (p.getName().equalsIgnoreCase(passengerName)) {
                    list.remove(p);
                    saveData();
                    return p;
                }
            }
        }
        return null;
    }

    public WaitlistCustomer offerSeatToNextWaitlist(String flightNo) {
        if (waitlist.isEmpty()) return null;
        WaitlistCustomer next = waitlist.poll();
        Passenger p = new Passenger(next.getName(), flightNo, "AUTO");
        reserveSeat(p);
        saveData();
        return next;
    }

    public int getAvailableSeats(String flightNo) {
        return TOTAL_SEATS - reservations.get(flightNo).size();
    }

    public PriorityQueue<WaitlistCustomer> getWaitlist() {
        return new PriorityQueue<>(waitlist);
    }

    private void saveData() {
        try (PrintWriter pw = new PrintWriter("reservations.txt")) {
            for (Map.Entry<String, List<Passenger>> entry : reservations.entrySet()) {
                for (Passenger p : entry.getValue()) {
                    pw.println(p.getFlightNo() + "," + p.getName() + "," + p.getSeatNo());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        try (PrintWriter pw = new PrintWriter("waitlist.txt")) {
            for (WaitlistCustomer wc : waitlist) {
                pw.println(wc.getFlightNo() + "," + wc.getName() + "," + wc.getDateAdded());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
