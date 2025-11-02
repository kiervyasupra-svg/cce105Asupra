package finallll;



public class Passenger {
    private String name;
    private String flightNo;
    private String seatNo;

    public Passenger(String name, String flightNo, String seatNo) {
        this.name = name;
        this.flightNo = flightNo;
        this.seatNo = seatNo;
    }

    public String getName() { return name; }
    public String getFlightNo() { return flightNo; }
    public String getSeatNo() { return seatNo; }
}
