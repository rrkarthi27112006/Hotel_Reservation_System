package com.hotel.service;

import com.hotel.model.User;
import com.hotel.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {

    @Autowired private UserRepository userRepository;

    public String register(String name, String email, String password, String phone) {
        if (userRepository.findByEmail(email) != null) return "Email already registered.";
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(password);
        user.setPhone(phone);
        user.setRole("CUSTOMER");
        userRepository.save(user);
        return "success";
    }

    public User login(String email, String password) {
        return userRepository.findByEmailAndPassword(email, password);
    }

    public User getById(Long id) { return userRepository.findById(id).orElse(null); }
    public User getByEmail(String email) { return userRepository.findByEmail(email); }
    public List<User> getAllUsers() { return userRepository.findAll(); }
    public void save(User user) { userRepository.save(user); }

    public String updateProfile(Long userId, String name, String password) {
        User user = getById(userId);
        if (user == null) return "User not found";
        if (name != null && !name.isEmpty()) user.setName(name);
        if (password != null && !password.isEmpty()) user.setPassword(password);
        userRepository.save(user);
        return "success";
    }

    public String registerStaff(String name, String email, String password, String role) {
        if (userRepository.findByEmail(email) != null) return "Email already registered.";
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(password);
        user.setRole(role);
        userRepository.save(user);
        return "success";
    }
}
