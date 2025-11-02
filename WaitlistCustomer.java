package finallll;

import java.time.LocalDate;

public class WaitlistCustomer implements Comparable<WaitlistCustomer> {
    private String name;
    private String flightNo;
    private LocalDate dateAdded;

    public WaitlistCustomer(String name, String flightNo) {
        this.name = name;
        this.flightNo = flightNo;
        this.dateAdded = LocalDate.now();
    }

    public String getName() { return name; }
    public String getFlightNo() { return flightNo; }
    public LocalDate getDateAdded() { return dateAdded; }

    @Override
    public int compareTo(WaitlistCustomer other) {
        return this.dateAdded.compareTo(other.dateAdded);
    }
}
