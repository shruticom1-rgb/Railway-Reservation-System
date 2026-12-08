package com.railway.reservation;

import java.time.LocalDate;

public class Reservation {
    public final String pnr;
    public final String trainNumber;
    public final String trainName;
    public final int fare;
    public final String travelClass;
    public final String username;
    public final String passengerName;
    public final int passengerCount;
    public final LocalDate journeyDate;
    public int[] seats;
    public String status;

    public Reservation(String pnr, String trainNumber, String trainName, int fare, String travelClass,
                      String username, String passengerName, int passengerCount, LocalDate journeyDate,
                      int[] seats, String status) {
        this.pnr = pnr;
        this.trainNumber = trainNumber;
        this.trainName = trainName;
        this.fare = fare;
        this.travelClass = travelClass;
        this.username = username;
        this.passengerName = passengerName;
        this.passengerCount = passengerCount;
        this.journeyDate = journeyDate;
        this.seats = seats;
        this.status = status;
    }
}
