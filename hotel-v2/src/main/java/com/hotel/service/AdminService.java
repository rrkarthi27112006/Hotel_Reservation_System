package com.hotel.service;

import com.hotel.model.Staff;
import com.hotel.repository.StaffRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.Arrays;
import java.util.List;

@Service
public class AdminService {
    @Autowired private StaffRepository staffRepository;

    @Autowired private com.hotel.repository.UserRepository userRepository;
    @Autowired private com.hotel.repository.RoomRepository roomRepository;

    public static final List<String> VALID_DESIGNATIONS =
            Arrays.asList("Manager","Receptionist","Housekeeping","Chef","Security","Maintenance","Bellboy","Driver");

    public String addStaff(String name, String designation, String contact, String email, String password) {
        if (!VALID_DESIGNATIONS.contains(designation)) return "Invalid designation.";
        Staff s = new Staff();
        s.setName(name);
        s.setContact(contact);
        s.setDesignation(designation);

        if ("Receptionist".equalsIgnoreCase(designation) && email != null && password != null && !email.isEmpty() && !password.isEmpty()) {
            if (userRepository.findByEmail(email) != null) return "User email already exists.";
            com.hotel.model.User u = new com.hotel.model.User();
            u.setName(name);
            u.setEmail(email);
            u.setPassword(password);
            u.setRole("RECEPTIONIST");
            u.setPhone(contact);
            s.setUserAccount(u);
        }
        
        staffRepository.save(s);
        return "success";
    }

    public void saveRoom(com.hotel.model.Room room) {
        roomRepository.save(room);
    }

    public List<Staff> getAllStaff() { return staffRepository.findAll(); }

    public String removeStaff(Long id) {
        if (!staffRepository.existsById(id)) return "Not found.";
        staffRepository.deleteById(id);
        return "success";
    }
}
