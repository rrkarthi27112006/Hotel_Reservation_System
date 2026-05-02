package com.hotel.controller;

import com.hotel.model.Booking;
import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
@RequestMapping("/guest")
public class GuestController {

    @Autowired private RoomService roomService;
    @Autowired private BookingService bookingService;
    @Autowired private ComplaintService complaintService;
    @Autowired private PdfReportService pdfReportService;
    @Autowired private UserService userService;

    private User getGuest(HttpSession session) {
        User u = (User) session.getAttribute("user");
        if (u == null || !"CUSTOMER".equals(u.getRole())) return null;
        return u;
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        List<Booking> bookings = bookingService.getBookingsByUser(u);
        long active = bookings.stream().filter(b -> "Reserved".equals(b.getStatus()) || "CheckedIn".equals(b.getStatus())).count();
        model.addAttribute("user", u);
        model.addAttribute("recentBookings", bookings.stream().limit(3).toList());
        model.addAttribute("activeCount", active);
        model.addAttribute("totalBookings", bookings.size());
        return "guest/dashboard";
    }

    @GetMapping("/rooms")
    public String searchRooms(HttpSession session, Model model,
                              @RequestParam(required=false) String checkIn,
                              @RequestParam(required=false) String checkOut,
                              @RequestParam(required=false) String type,
                              @RequestParam(required=false, defaultValue="0") double minPrice,
                              @RequestParam(required=false, defaultValue="99999") double maxPrice) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";

        List<Room> rooms;
        if (checkIn != null && !checkIn.isEmpty() && checkOut != null && !checkOut.isEmpty()) {
            try {
                LocalDate ci = LocalDate.parse(checkIn);
                LocalDate co = LocalDate.parse(checkOut);
                rooms = roomService.findAvailableRoomsForDates(ci, co);
                // Further filter by type and price if needed
                if (type != null && !type.isEmpty()) {
                    rooms.removeIf(r -> !r.getType().equals(type));
                }
                if (minPrice > 0 || maxPrice < 99999) {
                    rooms.removeIf(r -> r.getPricePerNight() < minPrice || r.getPricePerNight() > maxPrice);
                }
            } catch (DateTimeParseException e) {
                rooms = List.of();
                model.addAttribute("error", "Invalid date format.");
            }
        } else {
            rooms = List.of(); // Don't show rooms until dates are selected
        }

        model.addAttribute("rooms", rooms);
        model.addAttribute("user", u);
        model.addAttribute("type", type);
        model.addAttribute("checkIn", checkIn);
        model.addAttribute("checkOut", checkOut);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice == 99999 ? 0 : maxPrice);
        return "guest/rooms";
    }

    @GetMapping("/book/{roomId}")
    public String showBooking(HttpSession session, Model model, @PathVariable Long roomId,
                              @RequestParam(required=false) String error) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        Room room = roomService.getRoomById(roomId);
        if (room == null) return "redirect:/guest/rooms";
        model.addAttribute("room", room);
        model.addAttribute("user", u);
        model.addAttribute("today", LocalDate.now().toString());
        if (error != null) model.addAttribute("error", error);
        return "guest/book";
    }

    @PostMapping("/checkout-preview")
    public String checkoutPreview(HttpSession session, Model model,
                                  @RequestParam List<Long> roomIds,
                                  @RequestParam String checkIn,
                                  @RequestParam String checkOut,
                                  @RequestParam int guestCount,
                                  @RequestParam(required=false, defaultValue="") String specialRequests) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";

        LocalDate ci, co;
        try { ci = LocalDate.parse(checkIn); co = LocalDate.parse(checkOut); } 
        catch (DateTimeParseException e) { return "redirect:/guest/rooms?error=Invalid dates."; }
        
        long nights = java.time.temporal.ChronoUnit.DAYS.between(ci, co);
        if (nights <= 0) return "redirect:/guest/rooms?error=Check-out must be after check-in.";

        double totalAmount = 0;
        int totalCapacity = 0;
        List<Room> selectedRooms = new java.util.ArrayList<>();
        for (Long id : roomIds) {
            Room r = roomService.getRoomById(id);
            if (r != null) {
                selectedRooms.add(r);
                totalAmount += r.getPricePerNight() * nights;
                totalCapacity += r.getCapacity();
            }
        }

        // Auto-fill logic checks
        if (guestCount > totalCapacity) {
            return "redirect:/guest/rooms?error=Selected rooms do not have enough capacity for " + guestCount + " guests. Capacity is " + totalCapacity + ".&checkIn=" + checkIn + "&checkOut=" + checkOut;
        }

        model.addAttribute("user", u);
        model.addAttribute("selectedRooms", selectedRooms);
        model.addAttribute("roomIds", roomIds);
        model.addAttribute("checkIn", checkIn);
        model.addAttribute("checkOut", checkOut);
        model.addAttribute("guestCount", guestCount);
        model.addAttribute("specialRequests", specialRequests);
        model.addAttribute("totalAmount", totalAmount);
        model.addAttribute("nights", nights);
        return "guest/checkout";
    }

    @PostMapping("/book")
    public String doBooking(HttpSession session,
                            @RequestParam List<Long> roomIds,
                            @RequestParam String checkIn,
                            @RequestParam String checkOut,
                            @RequestParam int guestCount,
                            @RequestParam(required=false, defaultValue="") String specialRequests,
                            @RequestParam double paymentAmount,
                            Model model) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";

        LocalDate ci, co;
        try {
            ci = LocalDate.parse(checkIn);
            co = LocalDate.parse(checkOut);
        } catch (DateTimeParseException e) {
            return "redirect:/guest/rooms?error=Invalid date format.";
        }

        String groupId = java.util.UUID.randomUUID().toString();
        StringBuilder results = new StringBuilder();
        
        // Split payment evenly across bookings for simplicity, or just pay first ones
        double remainingPayment = paymentAmount;

        Long firstBookingId = null;
        for (Long rId : roomIds) {
            String result = bookingService.createBooking(u, rId, ci, co, guestCount, specialRequests);
            if (result.startsWith("success:")) {
                String bookingId = result.split(":")[1];
                if (firstBookingId == null) firstBookingId = Long.parseLong(bookingId);
                Booking b = bookingService.getBookingById(Long.parseLong(bookingId));
                if (b != null) {
                    b.setBookingGroupId(groupId);
                    
                    double bookingTotal = b.getGrandTotal();
                    double payForThis = Math.min(bookingTotal, remainingPayment);
                    if (payForThis > 0) {
                        bookingService.recordPayment(b.getId(), payForThis);
                        remainingPayment -= payForThis;
                    } else {
                        bookingService.recordPayment(b.getId(), 0); // trigger save
                    }
                }
            } else {
                results.append("Room ").append(rId).append(" failed: ").append(result).append(". ");
            }
        }
        
        if (results.length() > 0) {
            return "redirect:/guest/bookings?error=" + results.toString();
        }
        if (firstBookingId != null) {
            return "redirect:/guest/booking/" + firstBookingId + "?msg=Reservation confirmed! Payment of ₹" + paymentAmount + " received.";
        }
        return "redirect:/guest/bookings?msg=Reservation confirmed!";
    }

    @PostMapping("/extend/{id}")
    public String extendStay(HttpSession session, @PathVariable Long id, @RequestParam int days) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        Booking booking = bookingService.getBookingById(id);
        if (booking == null || !booking.getUser().getId().equals(u.getId())) return "redirect:/guest/bookings";
        
        String result = bookingService.requestExtension(id, days);
        if ("success".equals(result)) {
            return "redirect:/guest/booking/" + id + "?msg=Stay extended by " + days + " days.";
        }
        return "redirect:/guest/booking/" + id + "?error=" + result;
    }

    @GetMapping("/booking/{id}")
    public String viewBooking(HttpSession session, Model model, @PathVariable Long id,
                              @RequestParam(required=false) String msg,
                              @RequestParam(required=false) String error) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        Booking booking = bookingService.getBookingById(id);
        if (booking == null || !booking.getUser().getId().equals(u.getId())) return "redirect:/guest/bookings";
        model.addAttribute("booking", booking);
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "guest/booking-detail";
    }

    @GetMapping("/bookings")
    public String myBookings(HttpSession session, Model model,
                             @RequestParam(required=false) String msg,
                             @RequestParam(required=false) String error) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("bookings", bookingService.getBookingsByUser(u));
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "guest/bookings";
    }

    @PostMapping("/cancel/{id}")
    public String cancelBooking(HttpSession session, @PathVariable Long id) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        String result = bookingService.cancelBooking(id, u.getId(), false);
        if (result.startsWith("cancelled_with_fee:")) {
            double fee = Double.parseDouble(result.split(":")[1]);
            return "redirect:/guest/bookings?msg=Booking cancelled. Cancellation fee applied: ₹" + fee;
        }
        if ("success".equals(result)) return "redirect:/guest/bookings?msg=Booking cancelled successfully.";
        return "redirect:/guest/bookings?error=" + result;
    }

    @PostMapping("/pay/{id}")
    public String makePayment(HttpSession session, @PathVariable Long id,
                              @RequestParam double amount) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        String result = bookingService.recordPayment(id, amount);
        if ("success".equals(result)) return "redirect:/guest/booking/" + id + "?msg=Payment recorded successfully.";
        return "redirect:/guest/booking/" + id + "?error=" + result;
    }

    @GetMapping("/feedback")
    public String feedbackPage(HttpSession session, Model model,
                               @RequestParam(required=false) String msg) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("user", u);
        model.addAttribute("myComplaints", complaintService.getByUser(u));
        if (msg != null) model.addAttribute("msg", msg);
        return "guest/feedback";
    }

    @PostMapping("/feedback")
    public String submitFeedback(HttpSession session,
                                 @RequestParam String type,
                                 @RequestParam String subject,
                                 @RequestParam String message) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        complaintService.submit(u, type, subject, message);
        return "redirect:/guest/feedback?msg=Feedback submitted successfully!";
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model, @RequestParam(required=false) String msg) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        return "guest/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(HttpSession session, @RequestParam String name, @RequestParam(required=false) String password) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        userService.updateProfile(u.getId(), name, password);
        // update session user
        User updated = userService.getById(u.getId());
        session.setAttribute("user", updated);
        return "redirect:/guest/profile?msg=Profile updated successfully";
    }

    @GetMapping("/booking/{id}/bill")
    public org.springframework.http.ResponseEntity<byte[]> downloadBill(HttpSession session, @PathVariable Long id) {
        User u = getGuest(session);
        if (u == null) return org.springframework.http.ResponseEntity.status(401).build();
        Booking booking = bookingService.getBookingById(id);
        if (booking == null || !booking.getUser().getId().equals(u.getId())) {
            return org.springframework.http.ResponseEntity.status(403).build();
        }
        byte[] pdf = pdfReportService.generateBookingBillPdf(booking);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "bill_" + booking.getId() + ".pdf");
        return new org.springframework.http.ResponseEntity<>(pdf, headers, org.springframework.http.HttpStatus.OK);
    }

    @PostMapping("/booking/{id}/housekeeping")
    public String requestHousekeeping(HttpSession session, @PathVariable Long id) {
        User u = getGuest(session);
        if (u == null) return "redirect:/login";
        Booking booking = bookingService.getBookingById(id);
        if (booking == null || !booking.getUser().getId().equals(u.getId())) return "redirect:/guest/bookings";
        booking.setHousekeepingRequested(true);
        bookingService.recordPayment(id, 0); // trigger save
        return "redirect:/guest/booking/" + id + "?msg=Housekeeping requested successfully! Staff will be notified.";
    }
}
