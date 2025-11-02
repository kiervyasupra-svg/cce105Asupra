package finallll;


//Represents a confirmed reservation (OOP + File Handling)
public class Reservation {
 private final String name;
 private final String flightNo;
 private final String seat;

 public Reservation(String name, String flightNo, String seat) {
     this.name = name;
     this.flightNo = flightNo;
     this.seat = seat;
 }

 @Override
 public String toString() {
     return name + "," + flightNo + "," + seat;
 }
}
