package com.hotel.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "bookings", indexes = {
    @Index(name = "idx_booking_status", columnList = "status"),
    @Index(name = "idx_booking_dates", columnList = "plannedCheckIn, plannedCheckOut"),
    @Index(name = "idx_booking_group", columnList = "bookingGroupId")
})
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne
    @JoinColumn(name = "room_id")
    private Room room;

    // Booking status: Reserved, CheckedIn, CheckedOut, Cancelled, Overdue
    private String status;

    // Planned dates entered at booking time
    private LocalDate plannedCheckIn;
    private LocalDate plannedCheckOut;

    // Actual timestamps set at real check-in / check-out
    private LocalDateTime actualCheckIn;
    private LocalDateTime actualCheckOut;

    private int guestCount;

    // Payment fields
    private double totalAmount;
    private double amountPaid;
    private String paymentStatus; // Paid, Pending, Partial

    // Cancellation policy
    private LocalDateTime cancellationDeadline;
    private double cancellationFee;

    // Late checkout surcharge added on actual checkout
    private double lateCheckoutCharge;

    @Column(length = 500)
    private String specialRequests;

    // To group multiple rooms booked at once
    private String bookingGroupId;

    // Extension features
    private boolean extensionRequested;
    private int extensionDays;

    private boolean housekeepingRequested;

    private LocalDateTime createdAt;

    public Booking() {
        this.status = "Reserved";
        this.paymentStatus = "Pending";
        this.lateCheckoutCharge = 0;
        this.amountPaid = 0;
        this.createdAt = LocalDateTime.now();
    }

    /** Calculate base total from room price × nights with early-bird discounts. */
    public void calculateTotal() {
        if (room != null && plannedCheckIn != null && plannedCheckOut != null) {
            long nights = ChronoUnit.DAYS.between(plannedCheckIn, plannedCheckOut);
            if (nights < 1) nights = 1;
            double base = room.getPricePerNight() * nights;
            double discount = 0;
            if (nights >= 10) discount = base * 0.10;
            else if (nights >= 5) discount = base * 0.05;
            this.totalAmount = Math.round((base - discount) * 100.0) / 100.0;
        }
    }

    public long getPlannedNights() {
        if (plannedCheckIn == null || plannedCheckOut == null) return 0;
        long n = ChronoUnit.DAYS.between(plannedCheckIn, plannedCheckOut);
        return n < 1 ? 1 : n;
    }

    public void updatePaymentStatus() {
        double grandTotal = getGrandTotal();
        if (amountPaid <= 0) {
            this.paymentStatus = "Pending";
        } else if (amountPaid >= grandTotal) {
            this.paymentStatus = "Paid";
        } else {
            this.paymentStatus = "Partial";
        }
    }

    public double getBalanceDue() {
        double due = getGrandTotal() - amountPaid;
        return Math.round(due * 100.0) / 100.0;
    }

    public double getGrandTotal() {
        return Math.round((totalAmount + lateCheckoutCharge) * 100.0) / 100.0;
    }

    // --- Getters & Setters ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Room getRoom() { return room; }
    public void setRoom(Room room) { this.room = room; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getPlannedCheckIn() { return plannedCheckIn; }
    public void setPlannedCheckIn(LocalDate plannedCheckIn) { this.plannedCheckIn = plannedCheckIn; }
    public LocalDate getPlannedCheckOut() { return plannedCheckOut; }
    public void setPlannedCheckOut(LocalDate plannedCheckOut) { this.plannedCheckOut = plannedCheckOut; }
    public LocalDateTime getActualCheckIn() { return actualCheckIn; }
    public void setActualCheckIn(LocalDateTime actualCheckIn) { this.actualCheckIn = actualCheckIn; }
    public LocalDateTime getActualCheckOut() { return actualCheckOut; }
    public void setActualCheckOut(LocalDateTime actualCheckOut) { this.actualCheckOut = actualCheckOut; }
    public int getGuestCount() { return guestCount; }
    public void setGuestCount(int guestCount) { this.guestCount = guestCount; }
    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }
    public double getAmountPaid() { return amountPaid; }
    public void setAmountPaid(double amountPaid) { this.amountPaid = amountPaid; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public LocalDateTime getCancellationDeadline() { return cancellationDeadline; }
    public void setCancellationDeadline(LocalDateTime cancellationDeadline) { this.cancellationDeadline = cancellationDeadline; }
    public double getCancellationFee() { return cancellationFee; }
    public void setCancellationFee(double cancellationFee) { this.cancellationFee = cancellationFee; }
    public double getLateCheckoutCharge() { return lateCheckoutCharge; }
    public void setLateCheckoutCharge(double lateCheckoutCharge) { this.lateCheckoutCharge = lateCheckoutCharge; }
    public String getSpecialRequests() { return specialRequests; }
    public void setSpecialRequests(String specialRequests) { this.specialRequests = specialRequests; }
    public String getBookingGroupId() { return bookingGroupId; }
    public void setBookingGroupId(String bookingGroupId) { this.bookingGroupId = bookingGroupId; }
    public boolean isExtensionRequested() { return extensionRequested; }
    public void setExtensionRequested(boolean extensionRequested) { this.extensionRequested = extensionRequested; }
    public int getExtensionDays() { return extensionDays; }
    public void setExtensionDays(int extensionDays) { this.extensionDays = extensionDays; }
    public boolean isHousekeepingRequested() { return housekeepingRequested; }
    public void setHousekeepingRequested(boolean housekeepingRequested) { this.housekeepingRequested = housekeepingRequested; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
