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
@RequestMapping("/reception")
public class ReceptionController {

    @Autowired private BookingService bookingService;
    @Autowired private RoomService roomService;
    @Autowired private UserService userService;
    @Autowired private PdfReportService pdfReportService;

    private User getStaff(HttpSession session) {
        User u = (User) session.getAttribute("user");
        if (u == null) return null;
        if ("RECEPTIONIST".equals(u.getRole()) || "ADMIN".equals(u.getRole()) || "MANAGER".equals(u.getRole())) return u;
        return null;
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";

        bookingService.markOverdueBookings();
        bookingService.autoTransitionCleaningRooms();

        model.addAttribute("user", u);
        model.addAttribute("todayCheckIns", bookingService.getTodayCheckIns());
        model.addAttribute("todayCheckOuts", bookingService.getTodayCheckOuts());
        model.addAttribute("overdueBookings", bookingService.getOverdueBookings());
        model.addAttribute("occupiedCount", roomService.countByStatus("Occupied"));
        model.addAttribute("availableCount", roomService.countByStatus("Available"));
        model.addAttribute("bookingCount", bookingService.countByStatus("Reserved"));
        model.addAttribute("cleaningCount", roomService.countByStatus("Cleaning"));
        return "reception/dashboard";
    }

    @GetMapping("/bookings")
    public String allBookings(HttpSession session, Model model,
                              @RequestParam(required=false) String search,
                              @RequestParam(required=false) String status,
                              @RequestParam(required=false) String roomType,
                              @RequestParam(required=false) String date,
                              @RequestParam(required=false) String msg,
                              @RequestParam(required=false) String error) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";

        List<Booking> bookings;
        if (search != null && !search.isEmpty()) {
            bookings = bookingService.searchByName(search);
        } else {
            bookings = bookingService.getAllBookings();
        }

        if (status != null && !status.isEmpty()) {
            bookings = bookings.stream().filter(b -> b.getStatus().equals(status)).toList();
        }
        if (roomType != null && !roomType.isEmpty()) {
            bookings = bookings.stream().filter(b -> b.getRoom().getType().equals(roomType)).toList();
        }
        if (date != null && !date.isEmpty()) {
            LocalDate d = LocalDate.parse(date);
            bookings = bookings.stream().filter(b -> 
                !d.isBefore(b.getPlannedCheckIn()) && !d.isAfter(b.getPlannedCheckOut())
            ).toList();
        }

        model.addAttribute("bookings", bookings);
        model.addAttribute("user", u);
        model.addAttribute("search", search);
        model.addAttribute("statusFilter", status);
        model.addAttribute("roomTypeFilter", roomType);
        model.addAttribute("dateFilter", date);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "reception/bookings";
    }

    @GetMapping("/booking/{id}")
    public String bookingDetail(HttpSession session, Model model, @PathVariable Long id,
                                @RequestParam(required=false) String msg,
                                @RequestParam(required=false) String error) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        Booking booking = bookingService.getBookingById(id);
        if (booking == null) return "redirect:/reception/bookings";
        model.addAttribute("booking", booking);
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "reception/booking-detail";
    }

    @PostMapping("/checkin/{id}")
    public String checkIn(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = bookingService.checkIn(id);
        if ("success".equals(result)) return "redirect:/reception/booking/" + id + "?msg=Guest checked in successfully.";
        return "redirect:/reception/booking/" + id + "?error=" + result;
    }

    @PostMapping("/checkout/{id}")
    public String checkOut(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = bookingService.checkOut(id);
        if ("success".equals(result)) return "redirect:/reception/booking/" + id + "?msg=Guest checked out. Room sent to cleaning.";
        return "redirect:/reception/booking/" + id + "?error=" + result;
    }

    @PostMapping("/pay/{id}")
    public String recordPayment(HttpSession session, @PathVariable Long id,
                                @RequestParam double amount) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = bookingService.recordPayment(id, amount);
        if ("success".equals(result)) return "redirect:/reception/booking/" + id + "?msg=Payment of ₹" + amount + " recorded.";
        return "redirect:/reception/booking/" + id + "?error=" + result;
    }

    @PostMapping("/cancel/{id}")
    public String cancelBooking(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = bookingService.cancelBooking(id, null, true);
        if (result.startsWith("success") || result.startsWith("cancelled")) {
            return "redirect:/reception/bookings?msg=Booking cancelled.";
        }
        return "redirect:/reception/bookings?error=" + result;
    }

    @PostMapping("/extend/{id}")
    public String extendStay(HttpSession session, @PathVariable Long id, @RequestParam int days) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = bookingService.requestExtension(id, days);
        if ("success".equals(result)) {
            return "redirect:/reception/booking/" + id + "?msg=Stay extended by " + days + " days.";
        }
        return "redirect:/reception/booking/" + id + "?error=" + result;
    }

    @GetMapping("/new-booking")
    public String newBookingForm(HttpSession session, Model model,
                                 @RequestParam(required=false) String error) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("rooms", roomService.getRoomsByStatus("Available"));
        model.addAttribute("user", u);
        model.addAttribute("today", LocalDate.now().toString());
        if (error != null) model.addAttribute("error", error);
        return "reception/new-booking";
    }

    @PostMapping("/new-booking")
    public String createBooking(HttpSession session,
                                @RequestParam String guestEmail,
                                @RequestParam Long roomId,
                                @RequestParam String checkIn,
                                @RequestParam String checkOut,
                                @RequestParam int guestCount,
                                @RequestParam(required=false, defaultValue="") String specialRequests) {
        if (getStaff(session) == null) return "redirect:/login";

        User guest = userService.getByEmail(guestEmail);
        if (guest == null) return "redirect:/reception/new-booking?error=No user found with email: " + guestEmail;

        LocalDate ci, co;
        try { ci = LocalDate.parse(checkIn); co = LocalDate.parse(checkOut); }
        catch (DateTimeParseException e) { return "redirect:/reception/new-booking?error=Invalid date format."; }

        String result = bookingService.createBooking(guest, roomId, ci, co, guestCount, specialRequests);
        if (result.startsWith("success:")) {
            return "redirect:/reception/booking/" + result.split(":")[1] + "?msg=Booking created for " + guest.getName();
        }
        return "redirect:/reception/new-booking?error=" + result;
    }

    @GetMapping("/rooms")
    public String rooms(HttpSession session, Model model,
                        @RequestParam(required=false) String msg,
                        @RequestParam(required=false) String error) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("rooms", roomService.getAllRooms());
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "reception/rooms";
    }

    @PostMapping("/room/available/{id}")
    public String markAvailable(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return "redirect:/login";
        roomService.markAvailable(id);
        return "redirect:/reception/rooms?msg=Room marked as Available.";
    }

    @PostMapping("/room/maintenance/{id}")
    public String setMaintenance(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = roomService.setMaintenance(id);
        if ("success".equals(result)) return "redirect:/reception/rooms?msg=Room set to Maintenance.";
        return "redirect:/reception/rooms?error=" + result;
    }

    @GetMapping("/register-guest")
    public String registerGuestForm(HttpSession session, Model model,
                                    @RequestParam(required=false) String msg,
                                    @RequestParam(required=false) String error) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "reception/register-guest";
    }

    @PostMapping("/register-guest")
    public String registerGuest(HttpSession session,
                                @RequestParam String name,
                                @RequestParam String email,
                                @RequestParam String password,
                                @RequestParam(required=false, defaultValue="") String phone) {
        if (getStaff(session) == null) return "redirect:/login";
        String result = userService.register(name, email, password, phone);
        if ("success".equals(result)) return "redirect:/reception/register-guest?msg=Guest " + name + " registered.";
        return "redirect:/reception/register-guest?error=" + result;
    }

    @GetMapping("/booking/{id}/bill")
    public org.springframework.http.ResponseEntity<byte[]> downloadBill(HttpSession session, @PathVariable Long id) {
        if (getStaff(session) == null) return org.springframework.http.ResponseEntity.status(401).build();
        Booking booking = bookingService.getBookingById(id);
        if (booking == null) return org.springframework.http.ResponseEntity.notFound().build();
        byte[] pdf = pdfReportService.generateBookingBillPdf(booking);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "bill_" + booking.getId() + ".pdf");
        return new org.springframework.http.ResponseEntity<>(pdf, headers, org.springframework.http.HttpStatus.OK);
    }

    @GetMapping("/reports/bookings")
    public org.springframework.http.ResponseEntity<byte[]> downloadBookingsReport(HttpSession session) {
        if (getStaff(session) == null) return org.springframework.http.ResponseEntity.status(401).build();
        List<Booking> bookings = bookingService.getAllBookings();
        byte[] pdf = pdfReportService.generateAllBookingsReportPdf(bookings);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "bookings_report.pdf");
        return new org.springframework.http.ResponseEntity<>(pdf, headers, org.springframework.http.HttpStatus.OK);
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model, @RequestParam(required=false) String msg) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        return "guest/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(HttpSession session, @RequestParam String name, @RequestParam(required=false) String password) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        userService.updateProfile(u.getId(), name, password);
        u.setName(name);
        session.setAttribute("user", u);
        return "redirect:/reception/profile?msg=Profile updated successfully";
    }

    @GetMapping("/users")
    public String viewUsers(HttpSession session, Model model, @RequestParam(required=false) String search) {
        User u = getStaff(session);
        if (u == null) return "redirect:/login";
        
        List<User> users = userService.getAllUsers();
        if (search != null && !search.isEmpty()) {
            String s = search.toLowerCase();
            users = users.stream().filter(user -> 
                user.getName().toLowerCase().contains(s) || 
                user.getEmail().toLowerCase().contains(s)
            ).toList();
        }
        
        model.addAttribute("users", users);
        model.addAttribute("user", u);
        model.addAttribute("search", search);
        return "reception/users";
    }
}
