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

import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired private AdminService adminService;
    @Autowired private UserService userService;
    @Autowired private RoomService roomService;
    @Autowired private BookingService bookingService;
    @Autowired private ComplaintService complaintService;
    @Autowired private PdfReportService pdfReportService;

    private User getAdmin(HttpSession session) {
        User u = (User) session.getAttribute("user");
        if (u == null) return null;
        if ("ADMIN".equals(u.getRole()) || "MANAGER".equals(u.getRole())) return u;
        return null;
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";

        bookingService.markOverdueBookings();
        bookingService.autoTransitionCleaningRooms();

        model.addAttribute("user", u);
        model.addAttribute("totalRooms", roomService.getAllRooms().size());
        model.addAttribute("availableRooms", roomService.countByStatus("Available"));
        model.addAttribute("occupiedRooms", roomService.countByStatus("Occupied"));
        model.addAttribute("cleaningRooms", roomService.countByStatus("Housekeeping"));
        model.addAttribute("maintenanceRooms", roomService.countByStatus("Maintenance"));
        model.addAttribute("reservedBookings", bookingService.countByStatus("Reserved"));
        model.addAttribute("checkedInBookings", bookingService.countByStatus("CheckedIn"));
        model.addAttribute("totalRevenue", bookingService.getTotalRevenue());
        model.addAttribute("totalStaff", adminService.getAllStaff().size());
        model.addAttribute("todayCheckIns", bookingService.getTodayCheckIns());
        model.addAttribute("todayCheckOuts", bookingService.getTodayCheckOuts());
        model.addAttribute("overdueBookings", bookingService.getOverdueBookings());
        return "admin/dashboard";
    }

    @GetMapping("/staff")
    public String staff(HttpSession session, Model model,
                        @RequestParam(required=false) String msg,
                        @RequestParam(required=false) String error) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("staffList", adminService.getAllStaff());
        model.addAttribute("designations", AdminService.VALID_DESIGNATIONS);
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "admin/staff";
    }

    @PostMapping("/staff/add")
    public String addStaff(HttpSession session,
                           @RequestParam String name, @RequestParam String email,
                           @RequestParam String designation, @RequestParam String contact,
                           @RequestParam(required=false) String password) {
        if (getAdmin(session) == null) return "redirect:/login";
        String result = adminService.addStaff(name, designation, contact, email, password);
        if ("success".equals(result)) return "redirect:/admin/staff?msg=Staff added.";
        return "redirect:/admin/staff?error=" + result;
    }

    @PostMapping("/staff/remove/{id}")
    public String removeStaff(HttpSession session, @PathVariable Long id) {
        if (getAdmin(session) == null) return "redirect:/login";
        adminService.removeStaff(id);
        return "redirect:/admin/staff?msg=Staff removed.";
    }

    @GetMapping("/rooms")
    public String rooms(HttpSession session, Model model,
                        @RequestParam(required=false) String type,
                        @RequestParam(required=false) String status,
                        @RequestParam(required=false, defaultValue="0") double minPrice,
                        @RequestParam(required=false, defaultValue="100000") double maxPrice,
                        @RequestParam(required=false) String checkIn,
                        @RequestParam(required=false) String checkOut,
                        @RequestParam(required=false) String msg,
                        @RequestParam(required=false) String error) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        
        List<Room> rooms;
        if (checkIn != null && !checkIn.isEmpty() && checkOut != null && !checkOut.isEmpty()) {
            rooms = roomService.findAvailableRoomsForDates(java.time.LocalDate.parse(checkIn), java.time.LocalDate.parse(checkOut));
            // Apply other filters locally
            if (type != null && !type.isEmpty()) rooms = rooms.stream().filter(r -> r.getType().equals(type)).toList();
            if (status != null && !status.isEmpty()) rooms = rooms.stream().filter(r -> r.getStatus().equals(status)).toList();
            rooms = rooms.stream().filter(r -> r.getPricePerNight() >= minPrice && r.getPricePerNight() <= maxPrice).toList();
        } else {
            rooms = roomService.searchRooms(type, status, minPrice, maxPrice);
        }
        
        model.addAttribute("rooms", rooms);
        model.addAttribute("user", u);
        model.addAttribute("typeFilter", type);
        model.addAttribute("statusFilter", status);
        model.addAttribute("minPrice", minPrice > 0 ? minPrice : null);
        model.addAttribute("maxPrice", maxPrice < 100000 ? maxPrice : null);
        model.addAttribute("checkInFilter", checkIn);
        model.addAttribute("checkOutFilter", checkOut);
        if (msg != null) model.addAttribute("msg", msg);
        if (error != null) model.addAttribute("error", error);
        return "admin/rooms";
    }

    @PostMapping("/room/available/{id}")
    public String markAvailable(HttpSession session, @PathVariable Long id) {
        if (getAdmin(session) == null) return "redirect:/login";
        roomService.markAvailable(id);
        return "redirect:/admin/rooms?msg=Room marked Available.";
    }

    @PostMapping("/room/add")
    public String addRoom(HttpSession session, @ModelAttribute Room room) {
        if (getAdmin(session) == null) return "redirect:/login";
        room.setStatus("Available");
        adminService.saveRoom(room);
        return "redirect:/admin/rooms?msg=Room added.";
    }

    @PostMapping("/room/edit")
    public String editRoom(HttpSession session, @ModelAttribute Room room) {
        if (getAdmin(session) == null) return "redirect:/login";
        adminService.saveRoom(room);
        return "redirect:/admin/rooms?msg=Room updated.";
    }

    @PostMapping("/room/delete/{id}")
    public String deleteRoom(HttpSession session, @PathVariable Long id) {
        if (getAdmin(session) == null) return "redirect:/login";
        try {
            roomService.deleteRoom(id);
            return "redirect:/admin/rooms?msg=Room deleted successfully.";
        } catch (Exception e) {
            return "redirect:/admin/rooms?error=Cannot delete room. It might have active bookings.";
        }
    }

    @GetMapping("/bookings")
    public String bookings(HttpSession session, Model model,
                           @RequestParam(required=false) String search,
                           @RequestParam(required=false) String status,
                           @RequestParam(required=false) String roomType,
                           @RequestParam(required=false) String date,
                           @RequestParam(required=false) String msg) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";

        List<Booking> bookings;
        if (search != null && !search.isEmpty()) {
            try {
                Long bid = Long.parseLong(search);
                Booking b = bookingService.getById(bid);
                bookings = b != null ? List.of(b) : List.of();
            } catch (NumberFormatException e) {
                bookings = bookingService.searchByName(search);
            }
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
            java.time.LocalDate d = java.time.LocalDate.parse(date);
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
        return "admin/bookings";
    }

    @GetMapping("/booking/{id}")
    public String viewBooking(HttpSession session, Model model, @PathVariable Long id) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        Booking booking = bookingService.getById(id);
        if (booking == null) return "redirect:/admin/bookings";
        model.addAttribute("booking", booking);
        model.addAttribute("user", u);
        return "admin/booking-detail";
    }

    @GetMapping("/complaints")
    public String complaints(HttpSession session, Model model,
                             @RequestParam(required=false) String msg) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("complaints", complaintService.getAll());
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        return "admin/complaints";
    }

    @PostMapping("/complaints/resolve/{id}")
    public String resolve(HttpSession session, @PathVariable Long id) {
        if (getAdmin(session) == null) return "redirect:/login";
        complaintService.resolve(id);
        return "redirect:/admin/complaints?msg=Marked as resolved.";
    }

    @GetMapping("/users")
    public String users(HttpSession session, Model model) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("users", userService.getAllUsers());
        model.addAttribute("user", u);
        return "admin/users";
    }

    @GetMapping("/reports")
    public String reports(HttpSession session, Model model) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";

        long total = roomService.getAllRooms().size();
        long occupied = roomService.countByStatus("Occupied");
        long available = roomService.countByStatus("Available");
        double occupancyRate = total > 0 ? (occupied * 100.0 / total) : 0;

        model.addAttribute("user", u);
        model.addAttribute("totalRooms", total);
        model.addAttribute("occupiedRooms", occupied);
        model.addAttribute("availableRooms", available);
        model.addAttribute("cleaningRooms", roomService.countByStatus("Housekeeping"));
        model.addAttribute("maintenanceRooms", roomService.countByStatus("Maintenance"));
        model.addAttribute("occupancyRate", String.format("%.1f", occupancyRate));
        model.addAttribute("totalRevenue", bookingService.getTotalRevenue());
        model.addAttribute("reservedCount", bookingService.countByStatus("Reserved"));
        model.addAttribute("checkedInCount", bookingService.countByStatus("CheckedIn"));
        model.addAttribute("checkedOutCount", bookingService.countByStatus("CheckedOut"));
        model.addAttribute("cancelledCount", bookingService.countByStatus("Cancelled"));
        model.addAttribute("allBookings", bookingService.getAllBookings());
        return "admin/reports";
    }

    @GetMapping("/reports/download")
    public org.springframework.http.ResponseEntity<byte[]> downloadReportsPdf(HttpSession session) {
        if (getAdmin(session) == null) return org.springframework.http.ResponseEntity.status(401).build();
        byte[] pdf = pdfReportService.generateAllBookingsReportPdf(bookingService.getAllBookings());
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "admin_report.pdf");
        return new org.springframework.http.ResponseEntity<>(pdf, headers, org.springframework.http.HttpStatus.OK);
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model, @RequestParam(required=false) String msg) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        model.addAttribute("user", u);
        if (msg != null) model.addAttribute("msg", msg);
        return "guest/profile"; // Reuse the same profile view
    }

    @PostMapping("/profile/update")
    public String updateProfile(HttpSession session, @RequestParam String name, @RequestParam(required=false) String password) {
        User u = getAdmin(session);
        if (u == null) return "redirect:/login";
        userService.updateProfile(u.getId(), name, password);
        u.setName(name);
        session.setAttribute("user", u);
        return "redirect:/admin/profile?msg=Profile updated successfully";
    }
}
