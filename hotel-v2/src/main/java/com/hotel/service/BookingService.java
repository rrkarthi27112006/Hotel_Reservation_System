package com.hotel.service;

import com.hotel.model.Booking;
import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.repository.BookingRepository;
import com.hotel.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class BookingService {

    @Autowired private BookingRepository bookingRepository;
    @Autowired private RoomRepository roomRepository;

    // Late checkout: 10% of room nightly rate per hour after 11 AM
    private static final double LATE_FEE_RATE_PER_HOUR = 0.10;
    // Cancellation deadline: 24 hours before planned check-in
    private static final long CANCELLATION_DEADLINE_HOURS = 24;
    // Cancellation fee if cancelled after deadline: 20% of total amount
    private static final double CANCELLATION_FEE_RATE = 0.20;

    /**
     * Create a booking (status = Reserved).
     * Validates dates, guest count vs capacity, and date overlaps.
     * Room status: Available → Booked (not Occupied — that happens on check-in).
     */
    public String createBooking(User user, Long roomId, LocalDate checkIn,
                                LocalDate checkOut, int guestCount, String specialRequests) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) return "Room not found.";
        if (!checkOut.isAfter(checkIn)) return "Check-out date must be after check-in date.";
        if (checkIn.isBefore(LocalDate.now())) return "Check-in date cannot be in the past.";
        if (guestCount < 1) return "At least 1 guest is required.";
        if (guestCount > room.getCapacity()) {
            return "Guest count (" + guestCount + ") exceeds room capacity (" + room.getCapacity() + ").";
        }

        // Prevent overlapping active bookings for the same room
        List<Booking> overlapping = bookingRepository.findOverlapping(room, checkIn, checkOut);
        if (!overlapping.isEmpty()) {
            return "Room " + room.getRoomNumber() + " is already booked for those dates.";
        }

        if ("Occupied".equals(room.getStatus()) && checkIn.equals(LocalDate.now())) {
            // Technically a room can be occupied today but check out today, but for simplicity:
            // return "Room is currently " + room.getStatus() + " and cannot be booked for today.";
        }
        if ("Maintenance".equals(room.getStatus())) {
            return "Room is under maintenance.";
        }

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setRoom(room);
        booking.setPlannedCheckIn(checkIn);
        booking.setPlannedCheckOut(checkOut);
        booking.setGuestCount(guestCount);
        booking.setSpecialRequests(specialRequests);
        booking.setStatus("Reserved");
        booking.calculateTotal();
        booking.setCancellationDeadline(checkIn.atStartOfDay().minusHours(CANCELLATION_DEADLINE_HOURS));
        booking.setCancellationFee(Math.round(booking.getTotalAmount() * CANCELLATION_FEE_RATE * 100.0) / 100.0);

        bookingRepository.save(booking);



        return "success:" + booking.getId();
    }

    /**
     * Check-in: Reserved/Overdue → CheckedIn.
     * Room: Booked → Occupied (actual physical occupancy begins).
     */
    public String checkIn(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return "Booking not found.";
        if (!"Reserved".equals(booking.getStatus())) {
            return "Only Reserved bookings can be checked in. Current status: " + booking.getStatus();
        }
        booking.setStatus("CheckedIn");
        booking.setActualCheckIn(LocalDateTime.now());
        bookingRepository.save(booking);

        Room room = booking.getRoom();
        room.setStatus("Occupied");
        roomRepository.save(room);
        return "success";
    }

    /**
     * Check-out: CheckedIn/Overdue → CheckedOut.
     * Room: Occupied → Cleaning (auto-transitions to Available after 30 min).
     * If actual checkout is after 11 AM of planned checkout day, late charges apply.
     */
    public String checkOut(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return "Booking not found.";
        if (!"CheckedIn".equals(booking.getStatus())) {
            return "Only CheckedIn bookings can be checked out.";
        }

        LocalDateTime now = LocalDateTime.now();
        booking.setActualCheckOut(now);

        // Calculate late checkout charge (checkout time = 11 AM on planned checkout day)
        LocalDateTime plannedCheckoutTime = booking.getPlannedCheckOut().atTime(11, 0);
        if (now.isAfter(plannedCheckoutTime)) {
            long lateHours = ChronoUnit.HOURS.between(plannedCheckoutTime, now);
            if (lateHours > 0) {
                double lateCharge = lateHours * booking.getRoom().getPricePerNight() * LATE_FEE_RATE_PER_HOUR;
                booking.setLateCheckoutCharge(Math.round(lateCharge * 100.0) / 100.0);
            }
        }

        booking.setStatus("CheckedOut");
        booking.updatePaymentStatus();
        bookingRepository.save(booking);

        Room room = booking.getRoom();
        room.setStatus("Housekeeping");
        room.setCleaningStartedAt(now);
        roomRepository.save(room);
        return "success";
    }

    /**
     * Cancel a booking.
     * Free: if before cancellation deadline.
     * With fee: if after deadline — fee amount returned in result string.
     */
    public String cancelBooking(Long bookingId, Long requestingUserId, boolean isStaff) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return "Booking not found.";
        if (!isStaff && !booking.getUser().getId().equals(requestingUserId)) {
            return "Not authorized to cancel this booking.";
        }
        if ("CheckedIn".equals(booking.getStatus())) return "Cannot cancel a checked-in booking. Please check out instead.";
        if ("CheckedOut".equals(booking.getStatus())) return "Booking already completed.";
        if ("Cancelled".equals(booking.getStatus())) return "Booking is already cancelled.";

        boolean afterDeadline = LocalDateTime.now().isAfter(booking.getCancellationDeadline());
        double feeApplied = afterDeadline ? booking.getCancellationFee() : 0;

        booking.setStatus("Cancelled");
        booking.setTotalAmount(feeApplied);
        booking.updatePaymentStatus();
        bookingRepository.save(booking);



        return afterDeadline ? "cancelled_with_fee:" + feeApplied : "success";
    }

    /**
     * Record a payment against a booking (supports partial payments).
     * Accepts any amount up to the remaining balance due.
     */
    public String recordPayment(Long bookingId, double amount) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return "Booking not found.";
        if (amount <= 0) return "Payment amount must be positive.";
        double maxPayable = booking.getGrandTotal() - booking.getAmountPaid();
        if (maxPayable <= 0) return "No balance remaining.";
        if (amount > maxPayable) amount = maxPayable;
        booking.setAmountPaid(Math.round((booking.getAmountPaid() + amount) * 100.0) / 100.0);
        booking.updatePaymentStatus();
        bookingRepository.save(booking);
        return "success";
    }

    /**
     * Scan CheckedIn bookings whose planned checkout date has passed — mark as Overdue.
     * Called on every dashboard load (lightweight scan).
     */
    public void markOverdueBookings() {
        // Overdue status removed as per user request
    }

    /**
     * Auto-transition Cleaning rooms to Available after 30 minutes.
     * Called on every dashboard load.
     */
    public void autoTransitionCleaningRooms() {
        List<Room> cleaning = roomRepository.findByStatus("Housekeeping");
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(60);
        for (Room r : cleaning) {
            if (r.getCleaningStartedAt() != null && r.getCleaningStartedAt().isBefore(cutoff)) {
                r.setStatus("Available");
                r.setCleaningStartedAt(null);
                roomRepository.save(r);
            }
        }
    }

    public String requestExtension(Long bookingId, int extraDays) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return "Booking not found.";
        
        LocalDate newCheckOut = booking.getPlannedCheckOut().plusDays(extraDays);
        List<Booking> overlapping = bookingRepository.findOverlapping(booking.getRoom(), booking.getPlannedCheckOut(), newCheckOut);
        
        // Remove self from overlapping if it was counted
        overlapping.removeIf(b -> b.getId().equals(bookingId));
        
        if (!overlapping.isEmpty()) {
            return "Extension denied: Room is booked by someone else for the requested extension period.";
        }
        
        booking.setExtensionRequested(true);
        booking.setExtensionDays(extraDays);
        booking.setPlannedCheckOut(newCheckOut);
        booking.calculateTotal(); // Update total price
        booking.updatePaymentStatus();
        bookingRepository.save(booking);
        return "success";
    }

    public List<Booking> getAllBookings()                      { return bookingRepository.findAll(); }
    public List<Booking> getBookingsByUser(User user)          { return bookingRepository.findByUserOrderByCreatedAtDesc(user); }
    public Booking getBookingById(Long id)                     { return bookingRepository.findById(id).orElse(null); }
    public Booking getById(Long id)                            { return bookingRepository.findById(id).orElse(null); }
    public List<Booking> getTodayCheckIns()                   { return bookingRepository.findTodayCheckIns(LocalDate.now()); }
    public List<Booking> getTodayCheckOuts()                  { return bookingRepository.findTodayCheckOuts(LocalDate.now()); }
    public List<Booking> getOverdueBookings()                 { return bookingRepository.findOverdueBookings(LocalDate.now()); }
    public List<Booking> searchByName(String name)            { return bookingRepository.searchByCustomerName("%" + name.toLowerCase() + "%"); }
    public long countByStatus(String status)                   { return bookingRepository.countByStatus(status); }
    public Double getTotalRevenue() {
        Double r = bookingRepository.getTotalRevenueSumRaw();
        return r == null ? 0.0 : r;
    }
}
